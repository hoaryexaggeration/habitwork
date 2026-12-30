# HabitWork release R8/ProGuard rules.

# Keep source line numbers for readable crash reports.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Kotlin serialization: keep generated serializers and companion objects.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.habitwork.app.**$$serializer { *; }
-keepclassmembers class com.habitwork.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.habitwork.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room: generated database and DAO implementation classes.
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-dontwarn androidx.room.paging.**

# OkHttp / Okio platform warnings.
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# WorkManager receivers and workers are referenced from the manifest.
-keep class com.habitwork.app.work.** { *; }
-keep class com.habitwork.app.alarm.** { *; }
