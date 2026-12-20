package android.content;
public abstract class BroadcastReceiver {
    public BroadcastReceiver() { }
    public abstract void onReceive(Context context, Intent intent);
    public final int getResultCode() { throw new RuntimeException(); }
    public final void setResultCode(int code) { throw new RuntimeException(); }
}
