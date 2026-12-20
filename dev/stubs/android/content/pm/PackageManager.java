package android.content.pm;
public abstract class PackageManager {
    public static class NameNotFoundException extends Exception { }
    public abstract PackageInfo getPackageInfo(String packageName, int flags) throws NameNotFoundException;
    public abstract android.content.Intent getLaunchIntentForPackage(String packageName);
    public abstract java.util.List<ResolveInfo> queryIntentServices(android.content.Intent intent, int flags);
}
