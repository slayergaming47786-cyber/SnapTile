# Keep AndroidManifest-referenced components intact
-keep class com.snaptile.app.MainActivity { *; }
-keep class com.snaptile.app.CaptureProxyActivity { *; }
-keep class com.snaptile.app.ShortcutCaptureActivity { *; }
-keep class com.snaptile.app.SnapTileService { *; }
-keep class com.snaptile.app.SnapAccessibilityService { *; }
-keep class com.snaptile.app.MediaProjectionService { *; }
-keep class com.snaptile.app.SnapWidgetProvider { *; }
-keep class com.snaptile.app.BootReceiver { *; }
-keep class com.snaptile.app.ScreenshotActionReceiver { *; }
