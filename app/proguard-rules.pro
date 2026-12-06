# ProGuard / R8 rules for Fevro Browser release optimization (Google Play AAB & APK)

# Preserve stack trace metadata and annotations for Play Console / crash diagnostics & reflection
-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,*Annotation*
-renamesourcefileattribute SourceFile

# Preserve ViewModel / AndroidViewModel reflective constructors (by viewModels())
-keep class * extends androidx.lifecycle.ViewModel {
    public <init>(...);
}
-keep class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
    public <init>(...);
}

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
-keep class com.ashgranger.fevro.data.**_Impl$* { *; }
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

# AndroidX DataStore Preferences & Protobuf GeneratedMessageLite reflection safety
-keep class androidx.datastore.preferences.PreferencesProto** { *; }
-keep class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite { *; }
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
    <methods>;
}
-keep class * extends com.google.protobuf.GeneratedMessageLite { *; }
-keepclassmembers class * extends com.google.protobuf.GeneratedMessageLite {
    <fields>;
    <methods>;
}

# Firebase Firestore, Analytics, Components & gRPC reflection safety
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations
-keep class com.google.firebase.** { *; }
-keep class com.google.firestore.** { *; }
-keep class io.grpc.** { *; }
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
    @com.google.firebase.firestore.DocumentId <fields>;
    @com.google.firebase.firestore.ServerTimestamp <fields>;
}
-dontwarn io.grpc.**
-dontwarn com.google.firebase.**

# AndroidX Security Crypto (EncryptedSharedPreferences) & Google Tink protobuf/keyset reflection
-keep class androidx.security.crypto.** { *; }
-keep class com.google.crypto.tink.** { *; }
-dontwarn com.google.crypto.tink.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**

# Kotlinx Serialization & Coroutines safety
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

# OkHttp, Okio & optional TLS/platform providers
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn java.lang.invoke.**
