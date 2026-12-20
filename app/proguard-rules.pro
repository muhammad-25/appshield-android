# Add project specific ProGuard rules here.
# Keep core service/receiver entry points intact if minification is enabled later.
-keep public class com.appblocker.shield.service.BlockerDeviceAdminReceiver
-keep public class com.appblocker.shield.service.ProtectionForegroundService
-keep public class com.appblocker.shield.service.ServiceRestartReceiver
-keep public class com.appblocker.shield.service.BootReceiver
