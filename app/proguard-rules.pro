-keep class androidx.sqlite.driver.bundled.** { *; }
-keep class com.google.crypto.tink.** { *; }
-keep class org.bouncycastle.** { *; }
-keep class androidx.media3.** { *; }
-keep class androidx.work.** { *; }
-keep class com.example.platform.VaultlineDocumentsProvider { *; }
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keepclassmembers class **$$serializer {
    *;
}
-dontwarn java.lang.invoke.**
-dontwarn javax.naming.**
