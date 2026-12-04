# Preserve line number information for crash diagnostics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve annotations
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# FaizoWorld Firestore POJOs & data models (all annotated @Keep classes/fields)
-keep class com.example.data.model.** { *; }
-keepclassmembers class com.example.data.model.** { *; }
-keep class androidx.annotation.Keep
-keep @androidx.annotation.Keep class * { *; }
-keepclasseswithmembers class * {
    @androidx.annotation.Keep <fields>;
    @androidx.annotation.Keep <methods>;
}

# Firebase Firestore / Auth / Storage / Messaging / App Check / AI Logic
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
    @com.google.firebase.firestore.Exclude <fields>;
    @com.google.firebase.firestore.Exclude <methods>;
    @com.google.firebase.firestore.ServerTimestamp <fields>;
    @com.google.firebase.firestore.DocumentId <fields>;
}
-keepnames class com.google.firebase.** { *; }

# WebRTC native peer/ICE/SDP JNI callbacks
-keep class org.webrtc.** { *; }
-keepclassmembers class org.webrtc.** { *; }
-dontwarn org.webrtc.**

# Jetpack Credential Manager & Google Identity Services
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn androidx.credentials.**

# AndroidX Media3 ExoPlayer & UI
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# App entry points, Services & BroadcastReceivers
-keep class com.example.MainActivity { *; }
-keep class com.example.data.notifications.FaizoMessagingService { *; }
-keep class com.example.data.notifications.FaizoBackgroundAlertService { *; }
-keep class com.example.data.notifications.FaizoBackgroundSyncJobService { *; }
-keep class com.example.data.notifications.CallNotificationActionReceiver { *; }
-keep class com.example.data.notifications.ScheduledMessageAlarmReceiver { *; }
-keep class com.example.data.media.FaizoCallForegroundService { *; }
-keep class com.example.widget.FaizoHomeWidgetProvider { *; }

# Firebase App Check (Play Integrity) & Firebase AI Logic
-keep class com.google.firebase.appcheck.** { *; }
-keep class com.google.android.play.core.integrity.** { *; }
-dontwarn com.google.android.play.core.**
-keep class com.google.firebase.ai.** { *; }
-dontwarn com.google.firebase.ai.**

# Coil image loader & DataStore Preferences
-keep class coil.** { *; }
-dontwarn coil.**
-keep class androidx.datastore.** { *; }

# Kotlin Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**
