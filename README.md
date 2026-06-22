# OPPO ADB Install Bypass

这是一个 LSPosed 模块，用来处理 OPPO/realme 设备在 `adb install` 时强制弹出确认、安全扫描和广告推荐的问题。

已测试环境：

- 设备：realme RMX3888
- Android：16 / API 36
- ROM：ColorOS/realme UI 16
- LSPosed：2.0.3 / API 101

## 功能

模块作用域：

- `com.android.packageinstaller`
- `com.oplus.appdetail`

已实现：

- 绕过 OPPO adb 安装拦截导致的 `Failure [-99]`
- 自动处理 AppDetail 的继续安装确认页
- 关闭安装器广告/推荐开关
- 将安装安全扫描结果强制改为 `SAFE`
- 扫描安全后自动走真实安装入口

## 构建

这个项目是一个极简 LSPosed 模块。构建依赖 Android SDK 命令行工具和 classic Xposed API jar。

```sh
XPOSED=/Users/zhulei/.gradle/caches/modules-2/files-2.1/de.robv.android.xposed/api/82/35866b507b360d4789ff389ad7386b6e8bbf6cc4/api-82.jar
ANDROID=/Users/zhulei/Library/Android/sdk/platforms/android-35/android.jar
[ -f "$ANDROID" ] || ANDROID=/Users/zhulei/Library/Android/sdk/platforms/android-36/android.jar
BT=/Users/zhulei/Library/Android/sdk/build-tools/37.0.0

rm -rf build/classes build/apkroot build/module.apk build/aligned.apk build/signed.apk
mkdir -p build/classes build/apkroot/assets build/apkroot/dex

javac -source 8 -target 8 -cp "$XPOSED:$ANDROID" \
  -d build/classes \
  src/com/zhulei/oppoadbbypass/HookEntry.java \
  src/com/zhulei/oppoadbbypass/HookEntryTest.java

java -cp "$XPOSED:$ANDROID:build/classes" \
  com.zhulei.oppoadbbypass.HookEntryTest

"$BT/d8" --min-api 23 --classpath "$XPOSED" --classpath "$ANDROID" \
  --output build/apkroot/dex \
  build/classes/com/zhulei/oppoadbbypass/HookEntry.class \
  build/classes/com/zhulei/oppoadbbypass/HookEntry\$*.class

cp build/apkroot/dex/classes.dex build/apkroot/classes.dex
cp assets/xposed_init build/apkroot/assets/xposed_init
"$BT/aapt2" compile --dir res -o build/resources.zip
"$BT/aapt2" link --manifest AndroidManifest.xml -I "$ANDROID" build/resources.zip -o build/module.apk
(cd build/apkroot && zip -q ../module.apk classes.dex assets/xposed_init)
"$BT/zipalign" -f 4 build/module.apk build/aligned.apk
"$BT/apksigner" sign --ks /private/tmp/adb-confirm-test/debug.keystore \
  --ks-pass pass:android --key-pass pass:android \
  --out build/signed.apk build/aligned.apk
"$BT/apksigner" verify --verbose build/signed.apk
```

## 安装

```sh
adb -s 956d0317 push build/signed.apk /data/local/tmp/oppo-adb-install-bypass.apk
adb -s 956d0317 shell su -c 'pm install -r /data/local/tmp/oppo-adb-install-bypass.apk'
```

在 LSPosed 中启用模块，并勾选作用域：

- `com.android.packageinstaller`
- `com.oplus.appdetail`

修改模块代码或 LSPosed 作用域后需要重启。

## 验证

```sh
adb -s 956d0317 shell pm uninstall com.codex.adbconfirmtest >/dev/null 2>&1 || true
adb -s 956d0317 shell settings put secure install_non_market_apps 1
adb -s 956d0317 logcat -c
adb -s 956d0317 install /private/tmp/adb-confirm-test/adb-confirm-test.apk
adb -s 956d0317 shell pm list packages com.codex.adbconfirmtest
```

预期安装输出：

```text
Success
```

预期 LSPosed 模块日志片段：

```text
OppoAdbInstallBypass: disabled OPPO installer ad switches
OppoAdbInstallBypass: enabled installer scan bypass
OppoAdbInstallBypass: forced installer scan SAFE
OppoAdbInstallBypass: auto started install
```
