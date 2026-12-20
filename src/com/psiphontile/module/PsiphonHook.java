package com.psiphontile.module;

import android.app.Activity;
import android.app.Instrumentation;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.VpnService;
import android.os.Build;
import android.os.SystemClock;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class PsiphonHook implements IXposedHookLoadPackage {
    private static final String TAG = "PsiphonTile: ";
    private static volatile boolean running;
    private static boolean registered;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        if (Shared.MODULE_PACKAGE.equals(lpparam.packageName)) {
            return;
        }
        ClassLoader cl = lpparam.classLoader;
        if (XposedHelpers.findClassIfExists(Shared.VPN_SERVICE, cl) == null) {
            if (Shared.isPsiphon(lpparam.packageName)) {
                XposedBridge.log(TAG + "unsupported Psiphon build in " + lpparam.packageName);
            }
            return;
        }
        XposedBridge.hookAllMethods(Instrumentation.class, "callApplicationOnCreate", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    register((Context) param.args[0]);
                } catch (Throwable t) {
                    XposedBridge.log(TAG + "register failed: " + t);
                }
            }
        });
        XposedBridge.hookAllMethods(Service.class, "startForeground", new StateHook(true));
        XposedBridge.hookAllMethods(Service.class, "stopForeground", new StateHook(false));
        XposedBridge.hookAllMethods(Service.class, "onDestroy", new StateHook(false));

        Class<?> launcher = XposedHelpers.findClassIfExists(Shared.LAUNCHER_ACTIVITY, cl);
        if (launcher != null) {
            XposedBridge.hookAllMethods(launcher, "onCreate", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        Activity activity = (Activity) param.thisObject;
                        Intent intent = activity.getIntent();
                        if (intent == null || !Shared.ACTION_START.equals(intent.getAction()) || isStale(intent)) {
                            return;
                        }
                        intent.putExtra(Shared.EXTRA_TIME, 0L);
                        if (VpnService.prepare(activity) != null) {
                            Intent ui = activity.getPackageManager().getLaunchIntentForPackage(activity.getPackageName());
                            if (ui != null) {
                                activity.startActivity(ui);
                            }
                        } else {
                            startVpn(activity);
                        }
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + "launcher hook failed: " + t);
                    }
                }
            });
        }
    }

    private static boolean isStale(Intent intent) {
        long time = intent.getLongExtra(Shared.EXTRA_TIME, 0L);
        long age = SystemClock.elapsedRealtime() - time;
        return time <= 0L || age < 0L || age > Shared.COMMAND_TTL_MS;
    }

    private static Intent vpnIntent(Context context, String action) {
        Intent intent = new Intent();
        intent.setClassName(context.getPackageName(), Shared.VPN_SERVICE);
        intent.setAction(action);
        return intent;
    }

    private static void startVpn(Context context) {
        Intent intent = vpnIntent(context, Shared.ACTION_VPN_START);
        if (Build.VERSION.SDK_INT >= 26) {
            context.startForegroundService(intent);
        } else {
            context.startService(intent);
        }
    }

    private static void stopVpn(Context context) {
        context.startService(vpnIntent(context, Shared.ACTION_VPN_STOP));
    }

    private static synchronized void register(Context app) {
        if (registered) {
            return;
        }
        IntentFilter filter = new IntentFilter(Shared.ACTION_QUERY);
        filter.addAction(Shared.ACTION_START);
        filter.addAction(Shared.ACTION_STOP);
        BroadcastReceiver receiver = new CommandReceiver();
        if (Build.VERSION.SDK_INT >= 33) {
            app.registerReceiver(receiver, filter, Shared.PERMISSION, null, 2);
        } else {
            app.registerReceiver(receiver, filter, Shared.PERMISSION, null);
        }
        registered = true;
    }

    private static final class CommandReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            try {
                String action = intent.getAction();
                int result = getResultCode();
                if (Shared.ACTION_QUERY.equals(action)) {
                    int mine = running ? Shared.RESULT_ON : Shared.RESULT_OFF;
                    if (mine > result) {
                        setResultCode(mine);
                    }
                    return;
                }
                if (result == Shared.RESULT_HANDLED || result == Shared.RESULT_NEED_UI || isStale(intent)) {
                    return;
                }
                if (Shared.ACTION_START.equals(action)) {
                    if (VpnService.prepare(context) != null) {
                        setResultCode(Shared.RESULT_NEED_UI);
                        return;
                    }
                    startVpn(context);
                    setResultCode(Shared.RESULT_HANDLED);
                } else if (Shared.ACTION_STOP.equals(action)) {
                    stopVpn(context);
                    setResultCode(Shared.RESULT_HANDLED);
                }
            } catch (Throwable t) {
                XposedBridge.log(TAG + "command failed: " + t);
            }
        }
    }

    private static final class StateHook extends XC_MethodHook {
        private final boolean value;

        StateHook(boolean value) {
            this.value = value;
        }

        @Override
        protected void afterHookedMethod(MethodHookParam param) {
            try {
                Object service = param.thisObject;
                if (service == null || !Shared.VPN_SERVICE.equals(service.getClass().getName())) {
                    return;
                }
                boolean changed = running != value;
                running = value;
                if (changed) {
                    Intent intent = new Intent(Shared.ACTION_STATE);
                    intent.setClassName(Shared.MODULE_PACKAGE, Shared.MODULE_PACKAGE + ".StateReceiver");
                    intent.putExtra(Shared.EXTRA_RUNNING, value);
                    ((Context) service).sendBroadcast(intent);
                }
            } catch (Throwable t) {
                XposedBridge.log(TAG + "state hook failed: " + t);
            }
        }
    }
}
