# Preserve line numbers, signatures, and annotations for clean crash traces and reflection safety
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable

# Media3 / ExoPlayer core, UI, extractors, session, and decoders
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Custom Renderers, Audio Listeners, Extractors, and FFmpeg / Software decoder extensions
-keep class * extends androidx.media3.exoplayer.BaseRenderer { *; }
-keep class * extends androidx.media3.exoplayer.audio.AudioRendererEventListener { *; }
-keep class * extends androidx.media3.extractor.Extractor { *; }
-keep class androidx.media3.decoder.ffmpeg.** { *; }
-dontwarn androidx.media3.decoder.ffmpeg.**
-keep class org.jellyfin.media3.** { *; }
-dontwarn org.jellyfin.media3.**

# Legacy ExoPlayer & Peerless FFmpeg package guards
-keep class com.google.android.exoplayer2.** { *; }
-dontwarn com.google.android.exoplayer2.**
-keep class io.github.peerless2012.** { *; }
-dontwarn io.github.peerless2012.**

# Native JNI callbacks and native methods
-keepclasseswithmembernames class * {
    native <methods>;
}

# Aura Player playback service, custom renderer factory, and seek/thumbnail extractors
-keep class com.istiak.auraplayer.PlaybackService { *; }
-keep class com.istiak.auraplayer.SyncOffsetRenderersFactory { *; }
-keep class com.istiak.auraplayer.SyncOffsetTextRenderer { *; }
-keep class com.istiak.auraplayer.DecoderPriority { *; }
-keep class com.istiak.auraplayer.SeekThumbnailProvider { *; }
-keep class com.istiak.auraplayer.ThumbnailCacheManager { *; }
-keep class com.istiak.auraplayer.VideoThumbnailFetcher { *; }
-keep class com.istiak.auraplayer.SeekableMatroskaExtractor { *; }
-keep class com.istiak.auraplayer.ClusterAlignedMkvSeekMap { *; }
