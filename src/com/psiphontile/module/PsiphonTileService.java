package com.psiphontile.module;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;
import java.util.List;

public class PsiphonTileService extends TileService implements Runnable {
    private static final long POLL_MS = 1500L;
    private static final long QUERY_TIMEOUT_MS = 700L;
    private static final long START_TIMEOUT_MS = 600L;
    private static final long HOLD_MS = 3000L;
    private static final long VERIFY_MS = 6000L;
    private static final String NOT_ACTIVE =
            "Psiphon не запустился. Проверь, что модуль включён в LSPosed для Psiphon, и перезапусти Psiphon.";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean listening;
    private boolean active;
    private long holdUntil;
    private int querySeq;
    private int commandSeq;

    @Override
    public void onTileAdded() {
        query();
    }

    @Override
    public void onStartListening() {
        listening = true;
        handler.removeCallbacks(this);
        handler.post(this);
    }

    @Override
    public void onStopListening() {
        listening = false;
        handler.removeCallbacks(this);
    }

    @Override
    public void run() {
        query();
        if (listening) {
            handler.postDelayed(this, POLL_MS);
        }
    }

    @Override
    public void onClick() {
        final String pkg = psiphonPackage();
        if (pkg == null) {
            setTile(Tile.STATE_UNAVAILABLE);
            return;
        }
        if (active) {
            hold(false);
            send(pkg, Shared.ACTION_STOP, null);
            return;
        }
        hold(true);
        final int id = ++commandSeq;
        final boolean[] done = new boolean[1];
        send(pkg, Shared.ACTION_START, new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (id != commandSeq || done[0]) {
                    return;
                }
                done[0] = true;
                if (getResultCode() != Shared.RESULT_HANDLED) {
                    launchThroughPsiphon(pkg);
                }
            }
        });
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (id != commandSeq || done[0]) {
                    return;
                }
                done[0] = true;
                launchThroughPsiphon(pkg);
            }
        }, START_TIMEOUT_MS);
    }

    private void launchThroughPsiphon(String pkg) {
        Intent intent = new Intent(Shared.ACTION_START);
        intent.setClassName(pkg, Shared.LAUNCHER_ACTIVITY);
        intent.putExtra(Shared.EXTRA_TIME, SystemClock.elapsedRealtime());
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startActivityAndCollapse(PendingIntent.getActivity(this, 1, intent,
                        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
            } else {
                startActivityAndCollapse(intent);
            }
        } catch (RuntimeException e) {
            return;
        }
        final Context app = getApplicationContext();
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                verifyStarted(app);
            }
        }, VERIFY_MS);
    }

    private void verifyStarted(final Context app) {
        String pkg = psiphonPackage();
        if (pkg == null) {
            return;
        }
        Intent intent = queryIntent(pkg);
        app.sendOrderedBroadcast(intent, null, new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent i) {
                if (getResultCode() == Shared.RESULT_NONE) {
                    Toast.makeText(app, NOT_ACTIVE, Toast.LENGTH_LONG).show();
                }
            }
        }, handler, Shared.RESULT_NONE, null, null);
    }

    private void send(String pkg, String action, BroadcastReceiver result) {
        Intent intent = new Intent(action);
        intent.setPackage(pkg);
        intent.putExtra(Shared.EXTRA_TIME, SystemClock.elapsedRealtime());
        sendOrderedBroadcast(intent, null, result, handler, Shared.RESULT_NONE, null, null);
    }

    private Intent queryIntent(String pkg) {
        Intent intent = new Intent(Shared.ACTION_QUERY);
        intent.setPackage(pkg);
        return intent;
    }

    private void query() {
        String pkg = psiphonPackage();
        if (pkg == null) {
            setTile(Tile.STATE_UNAVAILABLE);
            return;
        }
        final int id = ++querySeq;
        final boolean[] done = new boolean[1];
        sendOrderedBroadcast(queryIntent(pkg), null, new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (id != querySeq || done[0]) {
                    return;
                }
                done[0] = true;
                apply(getResultCode() == Shared.RESULT_ON);
            }
        }, handler, Shared.RESULT_NONE, null, null);
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (id != querySeq || done[0]) {
                    return;
                }
                done[0] = true;
                apply(false);
            }
        }, QUERY_TIMEOUT_MS);
    }

    private void apply(boolean running) {
        if (SystemClock.elapsedRealtime() < holdUntil) {
            return;
        }
        active = running;
        setTile(running ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
    }

    private void hold(boolean running) {
        holdUntil = SystemClock.elapsedRealtime() + HOLD_MS;
        active = running;
        setTile(running ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
    }

    private void setTile(int state) {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        if (tile.getState() != state) {
            tile.setState(state);
            tile.updateTile();
        }
    }

    private String psiphonPackage() {
        PackageManager pm = getPackageManager();
        try {
            List<ResolveInfo> services = pm.queryIntentServices(new Intent(Shared.ACTION_VPN_START), 0);
            if (services != null) {
                for (ResolveInfo info : services) {
                    ServiceInfo si = info.serviceInfo;
                    if (si != null && Shared.VPN_SERVICE.equals(si.name)) {
                        return si.packageName;
                    }
                }
            }
        } catch (RuntimeException ignored) {
        }
        for (String p : Shared.PSIPHON_PACKAGES) {
            try {
                pm.getPackageInfo(p, 0);
                return p;
            } catch (PackageManager.NameNotFoundException ignored) {
            }
        }
        return null;
    }
}
