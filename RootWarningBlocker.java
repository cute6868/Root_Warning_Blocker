
package com.example.rootwarningblocker;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.Intent;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class RootWarningBlocker implements IXposedHookLoadPackage {

    private static final String TAG = "RootWarningBlocker";

    private static final String MARKET_PACKAGE = "com.oppo.market";

    private static final String TARGET_ACTIVITY =
            "com.nearme.instant.router.ui.UpdateActivity";

    @Override
    public void handleLoadPackage(
            final XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {

        // ==========================================
        // 功能一、三：SystemUI 相关功能
        // ==========================================
        if ("com.android.systemui".equals(lpparam.packageName)) {

            XposedBridge.log(TAG + ": SystemUI loaded");

            // 功能一：屏蔽 ColorOS Root 红色警告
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

                XposedBridge.log(TAG + ": Root warning hooks installed");

            } catch (Throwable t) {
                XposedBridge.log(TAG + ": Root warning hook FAILED");
                XposedBridge.log(t);
            }

            // 功能三：只屏蔽指定的开发者选项通知
            try {
                XposedHelpers.findAndHookMethod(
                        NotificationManager.class,
                        "notify",
                        String.class,
                        int.class,
                        Notification.class,
                        new XC_MethodHook() {

                            @Override
                            protected void beforeHookedMethod(MethodHookParam param) {
                                try {
                                    String tag = (String) param.args[0];
                                    int id = (Integer) param.args[1];
                                    Notification notification =
                                            (Notification) param.args[2];

                                    // 必须是 tag=null、通知 ID=1
                                    if (tag != null || id != 1 || notification == null) {
                                        return;
                                    }

                                    // 必须是 GEN 通知渠道
                                    String channelId = notification.getChannelId();

                                    if (!"GEN".equals(channelId)) {
                                        return;
                                    }

                                    // 检查通知正文
                                    if (notification.extras == null) {
                                        return;
                                    }

                                    CharSequence title =
                                            notification.extras.getCharSequence(
                                                    Notification.EXTRA_TITLE
                                            );

                                    CharSequence content =
                                            notification.extras.getCharSequence(
                                                    Notification.EXTRA_TEXT
                                            );

                                    // 标题包含开发者选项和已开启
                                    boolean titleMatches =
                                            title != null
                                                    && title.toString().contains("开发者选项")
                                                    && title.toString().contains("已开启");

                                    // 正文必须完全匹配
                                    boolean contentMatches =
                                            content != null
                                                    && "存在系统异常、崩溃等风险，点击关闭"
                                                    .contentEquals(content);

                                    if (titleMatches && contentMatches) {
                                        XposedBridge.log(
                                                TAG + ": BLOCKED developer options notification"
                                        );

                                        // 阻止这条通知发送
                                        param.setResult(null);
                                    }

                                } catch (Throwable t) {
                                    XposedBridge.log(
                                            TAG + ": Developer notification hook error"
                                    );
                                    XposedBridge.log(t);
                                }
                            }
                        }
                );

                XposedBridge.log(
                        TAG + ": Developer notification blocker installed"
                );

            } catch (Throwable t) {
                XposedBridge.log(
                        TAG + ": Developer notification hook FAILED"
                );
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
