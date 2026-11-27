# Hyoo Assistant release rules.
-keep class com.hyoo.assistant.service.** { *; }
-keep class com.hyoo.assistant.widget.** { *; }
-keepclassmembers class * extends android.service.voice.VoiceInteractionService { *; }
-keepclassmembers class * extends android.service.voice.VoiceInteractionSessionService { *; }
-keepclassmembers class * extends android.accessibilityservice.AccessibilityService { *; }
-keepclassmembers class * extends android.service.notification.NotificationListenerService { *; }
-keepclassmembers class * extends android.service.quicksettings.TileService { *; }

# Room generated code
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-dontwarn androidx.room.paging.**
