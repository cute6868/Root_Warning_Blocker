
package com.example.rootwarningblocker;

import android.content.Intent;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

import java.lang.reflect.Method;

public class RootWarningBlocker implements IXposedHookLoadPackage {

    private static final String TAG = "RootWarningBlocker";

    private static final String MARKET_PACKAGE = "com.oppo.market";

    private static final String TARGET_ACTIVITY =
            "com.nearme.instant.router.ui.UpdateActivity";

    @Override
    public void handleLoadPackage(
            final XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {

        // ==========================================
        // 功能一：屏蔽 ColorOS Root 红色警告
        // ==========================================
        if ("com.android.systemui".equals(lpparam.packageName)) {

            XposedBridge.log(TAG + ": SystemUI loaded");

            try {
                final String className =
                        "com.coloros.systemui.policy.highlight.HighlightController";

                // 屏蔽 ROOT 状态位 64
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
                                    param.args[0] = mode & ~64;
                                    XposedBridge.log(TAG + ": ROOT bit 64 blocked");
                                }
                            }
                        }
                );

                // 查询 Root 模式时返回 false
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

                XposedBridge.log(TAG + ": SystemUI hooks installed");

            } catch (Throwable t) {
                XposedBridge.log(TAG + ": SystemUI hook FAILED");
                XposedBridge.log(t);
            }

            return;
        }

        // ==========================================
        // 功能二：永久拦截软件商店更新失败页面
        // ==========================================
        if (MARKET_PACKAGE.equals(lpparam.packageName)) {

            XposedBridge.log(TAG + ": OPPO Market loaded");

            // 入口一：Activity 启动入口
            try {
                Class<?> instrumentationClass =
                        XposedHelpers.findClass(
                                "android.app.Instrumentation",
                                null
                        );

                hookIntentMethods(
                        instrumentationClass,
                        "execStartActivity"
                );

                XposedBridge.log(
                        TAG + ": Instrumentation blocker installed"
                );

            } catch (Throwable t) {
                XposedBridge.log(
                        TAG + ": Instrumentation hook FAILED"
                );
                XposedBridge.log(t);
            }

            // 入口二：Context 启动入口
            try {
                Class<?> contextImplClass =
                        XposedHelpers.findClass(
                                "android.app.ContextImpl",
                                null
                        );

                hookIntentMethods(
                        contextImplClass,
                        "startActivity"
                );

                XposedBridge.log(
                        TAG + ": ContextImpl blocker installed"
                );

            } catch (Throwable t) {
                XposedBridge.log(
                        TAG + ": ContextImpl hook FAILED"
                );
                XposedBridge.log(t);
            }

            return;
        }
    }

    // ==========================================
    // 对指定类中的启动方法进行拦截
    // ==========================================
    private static void hookIntentMethods(
            Class<?> targetClass,
            String methodName) {

        XposedBridge.hookAllMethods(
                targetClass,
                methodName,
                new XC_MethodHook() {

                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {

                        for (Object arg : param.args) {

                            if (!(arg instanceof Intent)) {
                                continue;
                            }

                            Intent intent = (Intent) arg;

                            if (intent.getComponent() == null) {
                                continue;
                            }

                            String packageName =
                                    intent.getComponent().getPackageName();

                            String className =
                                    intent.getComponent().getClassName();

                            if (MARKET_PACKAGE.equals(packageName)
                                    && TARGET_ACTIVITY.equals(className)) {

                                XposedBridge.log(
                                        TAG + ": BLOCKED target launch: "
                                                + packageName + "/"
                                                + className
                                );

                                // 取消原始启动调用
                                param.setResult(null);

                                return;
                            }
                        }
                    }
                }
        );
    }
}
