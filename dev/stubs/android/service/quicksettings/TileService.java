package android.service.quicksettings;
public class TileService extends android.app.Service {
    public void onTileAdded() { }
    public void onStartListening() { }
    public void onStopListening() { }
    public void onClick() { }
    public final Tile getQsTile() { throw new RuntimeException(); }
    public final void startActivityAndCollapse(android.content.Intent intent) { throw new RuntimeException(); }
    public final void startActivityAndCollapse(android.app.PendingIntent pendingIntent) { throw new RuntimeException(); }
    public static final void requestListeningState(android.content.Context context, android.content.ComponentName component) { throw new RuntimeException(); }
}
