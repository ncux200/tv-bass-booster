# Keep AudioEffect / ServiceManager reflection hooks intact if used for enhanced session detection
-keepclassmembers class android.os.ServiceManager {
    public static android.os.IBinder getService(java.lang.String);
}
-keepclassmembers class android.media.AudioPlaybackConfiguration {
    public int getSessionId();
}
-dontwarn android.os.ServiceManager
-dontwarn android.media.AudioPlaybackConfiguration
