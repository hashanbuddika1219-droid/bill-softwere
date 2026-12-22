# SmartShop POS — R8 / ProGuard optimization rules

# Keep Firestore data models & annotated classes
-keepattributes Signature,RuntimeVisibleAnnotations,AnnotationDefault,InnerClasses,EnclosingMethod
-keep @androidx.annotation.Keep class * { *; }
-keep class com.example.data.** { *; }
-keepclassmembers class com.example.data.** {
    public <init>();
    public *;
}

# Keep Update config model
-keep class com.example.update.** { *; }

# Keep Firebase / GMS / Credential Manager classes
-keepclassmembers class * extends com.google.firebase.firestore.QueryDocumentSnapshot { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**
-dontwarn androidx.credentials.**
-dontwarn com.google.android.libraries.identity.googleid.**

# Keep ML Kit & CameraX
-dontwarn com.google.mlkit.**
-dontwarn androidx.camera.**

# Keep ZXing & Coil
-dontwarn com.google.zxing.**
-dontwarn coil.**

# Keep BuildConfig
-keep class com.example.BuildConfig { *; }

# Strip verbose debug logs in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
