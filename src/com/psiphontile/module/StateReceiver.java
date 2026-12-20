package com.psiphontile.module;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.service.quicksettings.TileService;

public class StateReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        try {
            TileService.requestListeningState(context, new ComponentName(context, PsiphonTileService.class));
        } catch (RuntimeException ignored) {
        }
    }
}
