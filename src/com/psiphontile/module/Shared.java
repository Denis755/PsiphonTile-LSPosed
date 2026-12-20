package com.psiphontile.module;

final class Shared {
    static final String MODULE_PACKAGE = "com.psiphontile.module";
    static final String PERMISSION = MODULE_PACKAGE + ".permission.CONTROL";
    static final String ACTION_QUERY = MODULE_PACKAGE + ".QUERY";
    static final String ACTION_START = MODULE_PACKAGE + ".START";
    static final String ACTION_STOP = MODULE_PACKAGE + ".STOP";
    static final String ACTION_STATE = MODULE_PACKAGE + ".STATE";
    static final String EXTRA_TIME = "time";
    static final String EXTRA_RUNNING = "running";

    static final String[] PSIPHON_PACKAGES = {"com.psiphon3.subscription", "com.psiphon3"};
    static final String VPN_SERVICE = "ca.psiphon.library.PsiphonVpnService";
    static final String LAUNCHER_ACTIVITY = "ca.psiphon.psiphon4.MainActivity";
    static final String ACTION_VPN_START = "android.net.VpnService";
    static final String ACTION_VPN_STOP = "ca.psiphon.library.StopPsiphon";

    static final int RESULT_NONE = -1;
    static final int RESULT_OFF = 0;
    static final int RESULT_ON = 1;
    static final int RESULT_HANDLED = 2;
    static final int RESULT_NEED_UI = 3;

    static final long COMMAND_TTL_MS = 10000L;

    private Shared() {
    }

    static boolean isPsiphon(String packageName) {
        for (String p : PSIPHON_PACKAGES) {
            if (p.equals(packageName)) {
                return true;
            }
        }
        return false;
    }
}
