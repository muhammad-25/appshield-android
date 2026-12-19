# Add project specific ProGuard rules here.
# Keep DeviceAdminReceiver and AccessibilityService intact if minification is enabled later.
-keep public class com.appblocker.shield.service.BlockerDeviceAdminReceiver
-keep public class com.appblocker.shield.service.AppBlockerAccessibilityService
-keep public class com.appblocker.shield.service.BootReceiver
