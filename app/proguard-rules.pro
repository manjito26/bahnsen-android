-keepattributes *Annotation*, InnerClasses, Signature, Exception
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-dontwarn kotlinx.serialization.**
-keep,includedescriptorclasses class com.bahnseninstitute.android.**$$serializer { *; }
-keepclassmembers class com.bahnseninstitute.android.** {
    *** Companion;
}
-keepclasseswithmembers class com.bahnseninstitute.android.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

-keep class androidx.room.** { *; }
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

-keep class okhttp3.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
