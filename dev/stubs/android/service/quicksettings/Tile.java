package android.service.quicksettings;
public final class Tile {
    public static final int STATE_UNAVAILABLE = 0;
    public static final int STATE_INACTIVE = 1;
    public static final int STATE_ACTIVE = 2;
    public int getState() { throw new RuntimeException(); }
    public void setState(int state) { throw new RuntimeException(); }
    public void updateTile() { throw new RuntimeException(); }
}
