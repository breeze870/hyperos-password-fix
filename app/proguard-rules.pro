# Shizuku loads this Binder service by class name in its separate process.
-keep,allowoptimization class com.micro.key.platform.ShizukuAccess$SettingsService {
    public <init>(android.content.Context);
}
