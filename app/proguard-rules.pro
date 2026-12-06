# ProGuard / R8 rules for Fevro Browser release optimization (Google Play AAB & APK)

# Preserve stack trace metadata and annotations for Play Console / crash diagnostics & reflection
-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,*Annotation*
-renamesourcefileattribute SourceFile

# Preserve WebView @JavascriptInterface classes and methods (plus AndroidX WebKit WebMessageListener)
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep public class * extends android.webkit.WebViewClient
-keep public class * extends android.webkit.WebChromeClient
-keep class androidx.webkit.** { *; }
-dontwarn androidx.webkit.**

# Room Database, generated *_Impl classes, Entities, DAOs, and persisted Enums
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep @androidx.room.Dao abstract class * { *; }
-keep class com.ashgranger.fevro.data.**_Impl { *; }
-keep class com.ashgranger.fevro.data.**Entity { *; }
-keepclassmembers enum com.ashgranger.fevro.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-dontwarn androidx.room.paging.**

# Keep explicitly annotated and reflective/serialized models (Firestore, JSON, Parcelable/Serializable)
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}
-keep class com.ashgranger.fevro.data.SavedCredential { *; }
-keep class com.ashgranger.fevro.data.FeedbackEntry { *; }
-keep class com.ashgranger.fevro.data.DailyActivityPoint { *; }
-keep class com.ashgranger.fevro.data.AppUsageMetrics { *; }
-keep class com.ashgranger.fevro.data.BrowserPreferencesState { *; }
-keep class com.ashgranger.fevro.engine.NewsArticle { *; }
-keep class com.ashgranger.fevro.viewmodel.ReaderArticle { *; }
-keep class com.ashgranger.fevro.viewmodel.ReaderBlock { *; }
-keep class com.ashgranger.fevro.viewmodel.ReaderBlock$** { *; }

# Firebase Firestore & Analytics reflection safety
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations
-keep class com.google.firebase.firestore.** { *; }
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
    @com.google.firebase.firestore.DocumentId <fields>;
    @com.google.firebase.firestore.ServerTimestamp <fields>;
}

# AndroidX Security Crypto (EncryptedSharedPreferences) & Google Tink protobuf/keyset reflection
-keep class androidx.security.crypto.** { *; }
-keep class com.google.crypto.tink.** { *; }
-dontwarn com.google.crypto.tink.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**

# Kotlinx Serialization & Coroutines safety under R8 full mode
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.ashgranger.fevro.**$$serializer { *; }
-keepclassmembers class com.ashgranger.fevro.** {
    *** Companion;
}
-keepclasseswithmembers class com.ashgranger.fevro.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# AndroidX DataStore Proto/Preferences safety under R8 full mode
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# OkHttp, Okio & optional TLS/platform providers
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn java.lang.invoke.**

