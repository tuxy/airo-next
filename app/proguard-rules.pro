# Keep Moshi's reflective adapters usable after R8.
-keepclassmembers class com.tuxy.airo.** {
    @com.squareup.moshi.Json <fields>;
}
-keep @com.squareup.moshi.JsonQualifier @interface *
-keepclasseswithmembers class * {
    @com.squareup.moshi.* <methods>;
}
-keep class com.squareup.moshi.kotlin.reflect.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Room generates implementations at compile time; keep the database classes.
-keep class com.tuxy.airo.data.local.** { *; }
-dontwarn androidx.room.paging.**

# MapLibre uses JNI and reflection.
-keep class org.maplibre.android.** { *; }
-dontwarn org.maplibre.android.**

# ZXing barcode writer / scanner.
-keep class com.google.zxing.** { *; }
-keep class com.journeyapps.barcodescanner.** { *; }

# WorkManager instantiates workers by name.
-keep class com.tuxy.airo.background.** extends androidx.work.ListenableWorker { *; }

# Moshi uses reflection + Kotlin metadata to build adapters. R8 must keep the
# DTOs, the backup entity and the metadata it reads; otherwise release builds
# crash while constructing the first adapter.
-keepattributes RuntimeVisibleAnnotations,RuntimeInvisibleAnnotations,AnnotationDefault,Signature,InnerClasses,EnclosingMethod
-keep class kotlin.Metadata { *; }
-keep class com.tuxy.airo.data.remote.** { *; }
-keep class com.tuxy.airo.data.local.FlightEntity { *; }
-keep class com.tuxy.airo.data.local.WeatherEntity { *; }
-keep class com.tuxy.airo.data.backup.BackupFile { *; }
