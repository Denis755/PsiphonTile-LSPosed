package android.content;
public class ContextWrapper extends Context {
    public ComponentName startService(Intent service) { throw new RuntimeException(); }
    public ComponentName startForegroundService(Intent service) { throw new RuntimeException(); }
    public void startActivity(Intent intent) { throw new RuntimeException(); }
    public String getPackageName() { throw new RuntimeException(); }
    public Context getApplicationContext() { throw new RuntimeException(); }
    public android.content.pm.PackageManager getPackageManager() { throw new RuntimeException(); }
    public void sendBroadcast(Intent intent) { throw new RuntimeException(); }
    public void sendOrderedBroadcast(Intent intent, String receiverPermission, BroadcastReceiver resultReceiver, android.os.Handler scheduler, int initialCode, String initialData, android.os.Bundle initialExtras) { throw new RuntimeException(); }
    public Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter, String broadcastPermission, android.os.Handler scheduler) { throw new RuntimeException(); }
    public Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter, String broadcastPermission, android.os.Handler scheduler, int flags) { throw new RuntimeException(); }
}
