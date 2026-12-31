# Noor Player R8 rules

# Keep line numbers for readable crash reports.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# --- Room ---
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.tahadeab.noorplayer.data.db.** { *; }
-dontwarn androidx.room.paging.**

# --- Media3 / ExoPlayer / PlaybackService / MediaSession ---
-keep class androidx.media3.** { *; }
-keep interface androidx.media3.** { *; }
-dontwarn androidx.media3.**
-keep class com.tahadeab.noorplayer.playback.** { *; }
-keep class * extends androidx.media3.session.MediaSessionService { *; }
-keep class * extends androidx.media3.session.MediaLibraryService { *; }

# --- AndroidX Biometric ---
-keep class androidx.biometric.** { *; }
-keep class * extends androidx.biometric.BiometricPrompt { *; }

# --- Backup JSON models & BackupCodec ---
-keep class com.tahadeab.noorplayer.data.backup.** { *; }
-keepclassmembers class com.tahadeab.noorplayer.data.backup.** {
    <fields>;
    <init>(...);
}

# --- Vault content provider & security helpers ---
-keep class com.tahadeab.noorplayer.security.VaultContentProvider { *; }
-keep class com.tahadeab.noorplayer.security.** { *; }

# --- Kotlin coroutines ---
-keepnames class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.coroutines.**
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

# --- BuildConfig & app entry points ---
-keep class com.tahadeab.noorplayer.BuildConfig { *; }
-keep class com.tahadeab.noorplayer.NoorApplication { *; }
-keep class com.tahadeab.noorplayer.MainActivity { *; }

# --- Kotlin metadata (needed by reflection/serialization) ---
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,AnnotationDefault,Signature,InnerClasses,EnclosingMethod

# --- Coil (image loading; reflection-free but keep the custom fetcher & decoders) ---
-keep class com.tahadeab.noorplayer.ui.components.AudioArtworkFetcher { *; }
-keep class coil.** { *; }
-dontwarn coil.**

# --- OkHttp (used by UpdateManager / DLNA) ---
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-keep class okhttp3.** { *; }
