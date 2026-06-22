# 实现说明

这个模块基于反编译 OPPO 安装器实现，相关 APK 来源：

- 设备路径：`/system_ext/priv-app/OppoPackageInstaller/OppoPackageInstaller.apk`
- 本地路径：`/private/tmp/oppo-install-apks/OppoPackageInstaller.apk`

反编译源码目录：

- `/private/tmp/oppo-install-apks/pkginstaller-src`

## 主流程

在这台 OPPO/realme 设备上，`adb install` 不会直接在 `system_server` 中完成安装。
ROM 会向下面这个 receiver 发送 `oplus.intent.action.OPLUS_INSTALL_FROM_ADB`：

```text
com.android.packageinstaller.oplus.receiver.OppoPackageInstallerReceiver
```

该 receiver 会启动 OPPO 自己的安装界面。如果它的私有方法 `c(String packageName)` 判断命中了“PC install attack”策略，就会发送：

```text
oplus.intent.action.OPLUS_ADB_INSTALL_CANCEL
```

随后系统会把安装 session 标记为失败：

```text
Failure [-99]
```

模块 hook 了 `OppoPackageInstallerReceiver.c(String)` 并固定返回 `false`，让 ROM 不再进入 `-99` 取消分支。

## 绕过 AppDetail

OPPO 安装器会把一部分安装确认逻辑交给 `com.oplus.appdetail`。
PackageInstaller 里负责 AppDetail 跳转的是 `e1.c`。

模块 hook 了：

- `e1.c.j(Context, String, String)`，返回 `9`
- `e1.c.l(Context, Boolean)`，返回 `false`
- `e1.c.m(Context, String, String)`，返回 `false`

这样在 PackageInstaller 进程内能避免 AppDetail 跳转时，会直接跳过。

另外模块还保留了一个兜底 hook：

```text
com.oplus.appdetail.model.guide.ui.InstallGuideActivity.onResume()
```

它会查找 `com.oplus.appdetail:id/btn_left`，并延迟多次调用 `performClick()`。在当前测试 ROM 上，这个按钮就是 `继续安装`。

## 跳过安全扫描和广告推荐

OPPO 安装器的扫描结果入口是：

```text
com.android.packageinstaller.oplus.OPlusPackageInstallerActivity.A2(h1 result, Object details)
```

其中嵌套枚举为：

```text
OPlusPackageInstallerActivity.h1.SAFE
OPlusPackageInstallerActivity.h1.RISK
```

`SAFE` 的 ordinal 是 `0`。模块在 `A2(...)` 执行前把所有扫描结果替换成：

```java
result = h1.SAFE;
details = new ArrayList();
```

这样会清空病毒、广告、32 位、无启动入口、应用商店风险等 detail 列表，让 UI 走安全分支。

模块还 hook 了 OPPO 配置类 `c1.e` 中与广告、推荐和扫描等待相关的方法：

- `G(Context)` -> `false`
- `H(Context)` -> `false`
- `l(Context)` -> `false`
- `i(Context)` -> `0`
- `r(Context)` -> `0`

这些 hook 是可选 hook。不同 ROM 如果方法名变化，模块只记录日志，不会影响核心安装绕过逻辑继续执行。

## 自动开始安装

最初尝试过调用 `OPlusPackageInstallerActivity.V1()`，但这个方法在当前 ROM 上并不是最终安装入口。
在某些分支中，`V1()` 会结束 Activity，随后触发 `K1()` 发送：

```text
OPLUS_ADB_INSTALL_CANCEL
```

真正的安装按钮路径调用的是：

```text
OPlusPackageInstallerActivity.V2()
```

因此当前实现是在 `A2(...)` 被强制改成 `SAFE` 后，等待原始 `A2(...)` 完成 UI 状态初始化，再延迟调用 `V2()`。

这相当于走真实“安装”按钮路径，不会触发取消广播。

## LSPosed 配置

需要勾选的作用域：

- `com.android.packageinstaller`
- `com.oplus.appdetail`

重新安装模块 APK 后，LSPosed 有时仍会在下面的数据库中保存旧 APK 路径：

```text
/data/adb/lspd/config/modules_config.db
```

如果更新后模块没有加载，需要更新 `modules.apk_path` 中 `com.zhulei.oppoadbbypass` 对应的路径，停止 `lspd`，删除 SQLite 的 WAL/SHM 文件，然后重启。

## 已验证结果

最终验证命令：

```sh
adb -s 956d0317 install /private/tmp/adb-confirm-test/adb-confirm-test.apk
```

返回：

```text
Success
```

测试包安装成功：

```text
package:com.codex.adbconfirmtest
```

LSPosed 日志中能看到：

```text
OppoAdbInstallBypass: disabled OPPO installer ad switches
OppoAdbInstallBypass: enabled installer scan bypass
OppoAdbInstallBypass: forced installer scan SAFE
OppoAdbInstallBypass: auto started install
```

## 注意事项

如果设备刚重启、用户 0 还没有完成解锁，OPPO PackageInstaller 可能因为读取 credential-encrypted SharedPreferences 崩溃。
这是 ROM 原生行为，不是模块 hook 导致的。安装测试应在设备完成解锁后执行。
