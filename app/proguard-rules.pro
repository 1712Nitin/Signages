# Keep Firestore & app data models
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class com.example.data.model.** { *; }
-keep class com.example.data.update.ReleaseInfo { *; }
-keep class com.example.data.update.UpdateSettings { *; }

# Keep Google Play Services / Credential Manager / Auth reflection entry points
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn com.google.android.gms.**

# Media3 / ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# OkHttp / Coil
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn coil.**

# Keep DataStore & Coroutines metadata safely
-dontwarn kotlinx.coroutines.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
