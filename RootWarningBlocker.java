
package com.example.rootwarningblocker;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class RootWarningBlocker implements IXposedHookLoadPackage {

    private static final String TAG = "RootWarningBlocker";

    @Override
    public void handleLoadPackage(
            final XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {

        if (!"com.android.systemui".equals(lpparam.packageName)) {
            return;
        }

        XposedBridge.log(TAG + ": Loaded " + lpparam.processName);

        try {
            final String className =
                    "com.coloros.systemui.policy.highlight.HighlightController";

            // 第一层：阻止 ROOT 状态位 64 被写入 sMode。
            XposedHelpers.findAndHookMethod(
                    className,
                    lpparam.classLoader,
                    "addHighlightMode",
                    int.class,
                    new XC_MethodHook() {

                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {

                            int mode = (Integer) param.args[0];

                            if ((mode & 64) != 0) {

                                // 只屏蔽 ROOT 状态位，保留其他所有状态位。
                                param.args[0] = mode & ~64;

                                XposedBridge.log(
                                        TAG + ": ROOT bit 64 blocked, original="
                                                + mode + ", new=" + param.args[0]);
                            }
                        }
                    }
            );

            XposedBridge.log(TAG + ": addHighlightMode hook installed");

            // 第二层：即使其他代码路径设置了 ROOT 状态位，
            // 查询 ROOT 模式时仍返回 false。
            XposedHelpers.findAndHookMethod(
                    className,
                    lpparam.classLoader,
                    "isRootMode",
                    new XC_MethodHook() {

                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            param.setResult(false);
                        }
                    }
            );

            XposedBridge.log(TAG + ": isRootMode hook installed");

        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Hook FAILED: " + t);
            XposedBridge.log(t);
        }
    }
}
