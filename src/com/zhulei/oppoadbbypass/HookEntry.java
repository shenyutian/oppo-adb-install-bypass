package com.zhulei.oppoadbbypass;

import android.view.View;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public final class HookEntry implements IXposedHookLoadPackage {
    private static final String PACKAGE_INSTALLER = "com.android.packageinstaller";
    private static final String APP_DETAIL = "com.oplus.appdetail";
    private static final String RECEIVER_CLASS =
            "com.android.packageinstaller.oplus.receiver.OppoPackageInstallerReceiver";
    private static final String APP_DETAIL_REDIRECTION_CLASS = "e1.c";
    private static final int SKIP_APP_DETAIL_REASON = 9;
    private static final int SAFE_SCAN_ORDINAL = 0;
    private static final int DISABLED_SWITCH_VALUE = 0;

    static boolean shouldHook(String packageName) {
        return PACKAGE_INSTALLER.equals(packageName) || APP_DETAIL.equals(packageName);
    }

    static int skipAppDetailReason() {
        return SKIP_APP_DETAIL_REASON;
    }

    static int safeScanOrdinal() {
        return SAFE_SCAN_ORDINAL;
    }

    static int disabledSwitchValue() {
        return DISABLED_SWITCH_VALUE;
    }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (PACKAGE_INSTALLER.equals(lpparam.packageName)) {
            hookPackageInstaller(lpparam);
            return;
        }
        if (APP_DETAIL.equals(lpparam.packageName)) {
            hookAppDetail(lpparam);
        }
    }

    private void hookPackageInstaller(XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            Class<?> receiverClass = XposedHelpers.findClass(RECEIVER_CLASS, lpparam.classLoader);
            XposedHelpers.findAndHookMethod(receiverClass, "c", String.class,
                    XC_MethodReplacement.returnConstant(false));
            Class<?> appDetailClass = XposedHelpers.findClass(APP_DETAIL_REDIRECTION_CLASS,
                    lpparam.classLoader);
            XposedHelpers.findAndHookMethod(appDetailClass, "j",
                    android.content.Context.class, String.class, String.class,
                    XC_MethodReplacement.returnConstant(skipAppDetailReason()));
            XposedHelpers.findAndHookMethod(appDetailClass, "l",
                    android.content.Context.class, Boolean.class,
                    XC_MethodReplacement.returnConstant(false));
            XposedHelpers.findAndHookMethod(appDetailClass, "m",
                    android.content.Context.class, String.class, String.class,
                    XC_MethodReplacement.returnConstant(false));
            hookAdSwitches(lpparam);
            hookSafeScanResult(lpparam);
            XposedBridge.log("OppoAdbInstallBypass: disabled OPPO adb install interception");
        } catch (Throwable t) {
            XposedBridge.log("OppoAdbInstallBypass: hook failed");
            XposedBridge.log(t);
        }
    }

    private void hookAdSwitches(XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            Class<?> configClass = XposedHelpers.findClass("c1.e", lpparam.classLoader);
            hookIfExists(configClass, "G", android.content.Context.class,
                    XC_MethodReplacement.returnConstant(false));
            hookIfExists(configClass, "H", android.content.Context.class,
                    XC_MethodReplacement.returnConstant(false));
            hookIfExists(configClass, "l", android.content.Context.class,
                    XC_MethodReplacement.returnConstant(false));
            hookIfExists(configClass, "i", android.content.Context.class,
                    XC_MethodReplacement.returnConstant(disabledSwitchValue()));
            hookIfExists(configClass, "r", android.content.Context.class,
                    XC_MethodReplacement.returnConstant(disabledSwitchValue()));
            XposedBridge.log("OppoAdbInstallBypass: disabled OPPO installer ad switches");
        } catch (Throwable t) {
            XposedBridge.log("OppoAdbInstallBypass: ad switch hooks failed");
            XposedBridge.log(t);
        }
    }

    private void hookSafeScanResult(XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            Class<?> activityClass = XposedHelpers.findClass(
                    "com.android.packageinstaller.oplus.OPlusPackageInstallerActivity",
                    lpparam.classLoader);
            XposedHelpers.findAndHookMethod(activityClass, "A2",
                    "com.android.packageinstaller.oplus.OPlusPackageInstallerActivity$h1",
                    Object.class, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            Object[] enumConstants = param.args[0].getClass().getEnumConstants();
                            param.args[0] = enumConstants[safeScanOrdinal()];
                            param.args[1] = new java.util.ArrayList();
                            XposedBridge.log("OppoAdbInstallBypass: forced installer scan SAFE");
                        }

                        @Override
                        protected void afterHookedMethod(final MethodHookParam param) {
                            autoStartInstall(param.thisObject, 800);
                        }
                    });
            XposedBridge.log("OppoAdbInstallBypass: enabled installer scan bypass");
        } catch (Throwable t) {
            XposedBridge.log("OppoAdbInstallBypass: installer scan bypass hook failed");
            XposedBridge.log(t);
        }
    }

    private static void hookIfExists(Class<?> targetClass, String methodName, Object... args) {
        try {
            XposedHelpers.findAndHookMethod(targetClass, methodName, args);
        } catch (Throwable t) {
            XposedBridge.log("OppoAdbInstallBypass: optional hook failed " + methodName);
            XposedBridge.log(t);
        }
    }

    private static void autoStartInstall(final Object activity, long delayMs) {
        View root = (View) XposedHelpers.callMethod(activity, "findViewById", android.R.id.content);
        if (root == null) {
            XposedBridge.log("OppoAdbInstallBypass: PackageInstaller root is null");
            return;
        }
        root.postDelayed(new Runnable() {
            @Override
            public void run() {
                try {
                    XposedHelpers.callMethod(activity, "V2");
                    XposedBridge.log("OppoAdbInstallBypass: auto started install");
                } catch (Throwable t) {
                    XposedBridge.log("OppoAdbInstallBypass: auto start install failed");
                    XposedBridge.log(t);
                }
            }
        }, delayMs);
    }

    private void hookAppDetail(XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            Class<?> activityClass = XposedHelpers.findClass(
                    "com.oplus.appdetail.model.guide.ui.InstallGuideActivity",
                    lpparam.classLoader);
            XposedHelpers.findAndHookMethod(activityClass, "onResume", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    final android.app.Activity activity = (android.app.Activity) param.thisObject;
                    final int buttonId = activity.getResources()
                            .getIdentifier("btn_left", "id", activity.getPackageName());
                    if (buttonId == 0) {
                        XposedBridge.log("OppoAdbInstallBypass: btn_left id not found");
                        return;
                    }
                    View root = activity.getWindow().getDecorView();
                    postClick(root, activity, buttonId, 1000);
                    postClick(root, activity, buttonId, 2000);
                    postClick(root, activity, buttonId, 3500);
                }
            });
            XposedBridge.log("OppoAdbInstallBypass: enabled AppDetail auto continue");
        } catch (Throwable t) {
            XposedBridge.log("OppoAdbInstallBypass: AppDetail hook failed");
            XposedBridge.log(t);
        }
    }

    private static void postClick(View root, final android.app.Activity activity,
            final int buttonId, long delayMs) {
        root.postDelayed(new Runnable() {
            @Override
            public void run() {
                View button = activity.findViewById(buttonId);
                if (button == null) {
                    XposedBridge.log("OppoAdbInstallBypass: continue button is null");
                    return;
                }
                XposedBridge.log("OppoAdbInstallBypass: continue button state shown="
                        + button.isShown() + " enabled=" + button.isEnabled()
                        + " clickable=" + button.isClickable());
                if (button.isShown() && button.isEnabled()) {
                    button.performClick();
                    XposedBridge.log("OppoAdbInstallBypass: clicked AppDetail continue install");
                }
            }
        }, delayMs);
    }
}
