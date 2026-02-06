# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.kts.

# Keep Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.gomoku.client.**$$serializer { *; }
-keepclassmembers class com.gomoku.client.** {
    *** Companion;
}
-keepclasseswithmembers class com.gomoku.client.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase

# Keep Hilt
-keepclasseswithmembers class * {
    @dagger.hilt.* <methods>;
}

# Keep data classes for serialization
-keepclassmembers class com.gomoku.client.data.dto.** { *; }
-keepclassmembers class com.gomoku.client.domain.model.** { *; }

# Keep BouncyCastle full algorithms
-dontwarn org.bouncycastle.**
-keep class org.bouncycastle.** { *; }
-keep class org.bouncycastle.jce.** { *; }
-keep class org.bouncycastle.math.** { *; }
-keep class org.bouncycastle.util.** { *; }
-keep class org.bouncycastle.asn1.** { *; }

# Ensure Ed25519 algorithm is preserved
-keep class org.bouncycastle.crypto.** { *; }
-keep class org.bouncycastle.crypto.signers.** { *; }
-keep class org.bouncycastle.crypto.general.** { *; }
