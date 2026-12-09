# Crashlytics readable stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# kotlinx.serialization (used with Ktor and GitLive Firebase Firestore)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.markduenas.insights.**$$serializer { *; }
-keepclassmembers class com.markduenas.insights.** {
    *** Companion;
}
-keepclasseswithmembers class com.markduenas.insights.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Voyager screens implement java.io.Serializable for Android state restoration
-keepnames class * implements cafe.adriel.voyager.core.screen.Screen
-keepclassmembers class * implements cafe.adriel.voyager.core.screen.Screen {
    private static final long serialVersionUID;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
    <fields>;
}
