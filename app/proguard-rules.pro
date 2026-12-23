# ML Kit (OCR): components are created reflectively through their no-arg constructors
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
-keep class com.google.mlkit.common.internal.CommonComponentRegistrar { <init>(); }
-keep class com.google.mlkit.** { <init>(); }
-keep class com.google.mlkit.vision.text.internal.** { *; }
-dontwarn com.google.mlkit.**

# Tesseract JNI bindings
-keep class com.googlecode.tesseract.android.** { *; }
