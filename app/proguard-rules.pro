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

# --- v3.0.0: widget, MediaLibraryService / Android Auto, offline AI pipeline ---
-keep class com.tahadeab.noorplayer.widget.** { *; }
-keep class com.tahadeab.noorplayer.playback.PlaybackService { *; }
-keep class com.tahadeab.noorplayer.playback.MediaTreeBuilder { *; }
-keep class com.tahadeab.noorplayer.ai.** { *; }
-keep class com.tahadeab.noorplayer.study.** { *; }
-keep class com.tahadeab.noorplayer.security.MediaTagSync { *; }
-keep class androidx.media3.session.MediaLibraryService { *; }
-keep class androidx.media3.session.MediaButtonReceiver { *; }
-keep class androidx.media3.session.MediaSessionService { *; }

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

# --- Media3 FFmpeg extension (Jellyfin prebuilt) & JNI ---
-keep class androidx.media3.decoder.ffmpeg.** { *; }
-keepclasseswithmembernames class * { native <methods>; }

# --- Jellyfin Media3 FFmpeg / SMBJ (SMB2/3) ---
-dontwarn org.slf4j.**
-dontwarn org.bouncycastle.**
-dontwarn net.engio.mbassy.**
-dontwarn javax.naming.**
-dontwarn javax.security.**
-dontwarn com.hierynomus.**
-keep class com.hierynomus.** { *; }
-keep class net.engio.mbassy.** { *; }
-keep class org.slf4j.** { *; }
-keep class org.bouncycastle.jce.provider.BouncyCastleProvider { *; }
