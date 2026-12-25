# Atributos necessários para o R8 full mode preservar tipos genéricos e anotações do Firestore (@DocumentId, @ServerTimestamp, List<Long>)
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,AnnotationDefault

# Modelos deserializados pelo Cloud Firestore (toObject / toObjects)
-keep class pt.upcacare.app.models.** { *; }
-keepclassmembers class pt.upcacare.app.models.** {
    <fields>;
    <methods>;
}

# Metadados Kotlin para reflexão (Firestore / Hilt)
-keep class kotlin.Metadata { *; }

# Anotações Firebase Firestore
-keepattributes *Annotation*
-keepclassmembers class * {
    @com.google.firebase.firestore.* <fields>;
    @com.google.firebase.firestore.* <methods>;
}

# Hilt / Dagger
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }

# ML Kit Barcode Scanning
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**

# CameraX
-keep class androidx.camera.** { *; }

# Jsoup (INFOMED)
-keep class org.jsoup.** { *; }
-dontwarn org.jsoup.**
