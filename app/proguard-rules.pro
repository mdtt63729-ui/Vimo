# SPDX-FileCopyrightText: 2025 Vimo
# SPDX-License-Identifier: GPL-3.0-or-later
# Based on NewPipe's ProGuard configuration

# https://developer.android.com/build/shrink-code

## Open-source readable stack traces (no de-obfuscation pipeline required)
-dontobfuscate
-keepattributes SourceFile,LineNumberTable

## Strip debug and verbose logging from release binaries
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}

-keepattributes Exceptions, InnerClasses

## Rules for Gson serialization
-keepattributes Signature
-keepattributes *Annotation*
-keep class * implements com.google.gson.TypeAdapter
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

## Keep data models and serialization structures
-keep class aos.vimo.data.model.** { *; }
-keep class aos.vimo.data.local.** { *; }
-keep class aos.vimo.data.lyrics.** { *; }

## Gson-persisted models that live OUTSIDE the packages above (issue #996): without an
## explicit keep, R8 may strip the generic Signature of MusicTrack.artists, and cached
## history/queues then deserialize artist entries as LinkedTreeMaps that crash the music
## feed with a ClassCastException on first access. Any new Gson-persisted model must be
## added here (or live in a kept package), whatever package it renders from.
-keep class aos.vimo.data.music.model.MusicTrack { *; }
-keep class aos.vimo.data.music.model.MusicArtist { *; }
-keep class aos.vimo.data.music.model.MusicItemType { *; }
-keep class aos.vimo.data.music.Playlist { *; }
-keep class aos.vimo.data.music.DownloadedTrack { *; }

## Shazam recognition models + kotlinx serializers
-keepclasseswithmembers class aos.vimo.data.recognition.shazam.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class aos.vimo.data.recognition.shazam.** {
    *** Companion;
}

## Rules for Ktor
-dontwarn io.ktor.**

## Rules for Brotli
-dontwarn org.brotli.**
-dontwarn org.conscrypt.**

## Third-party / Platform warning suppressions
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.slf4j.**
-dontwarn java.beans.**

## DedupingAnalyticsCollector proxies this interface, so it must stay a real interface (#2591)
-keep interface androidx.media3.exoplayer.analytics.AnalyticsCollector

# yt-dlp wrapper (youtubedl-android)
-keep class com.yausername.** { *; }
-keep class org.apache.commons.compress.archivers.zip.** { *; }
-keep class aos.vimo.engine.maglev.** { *; }
