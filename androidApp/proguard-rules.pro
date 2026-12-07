# Release R8 rules. Room, WorkManager, kotlinx.serialization, Ktor/OkHttp,
# Compose, Navigation and Firebase ship their own consumer rules.

# Keep line numbers for Crashlytics / Play stack traces (mapping is in the AAB).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Live2D Cubism Core is JNI and its AAR ships an empty proguard.txt.
-keep class com.live2d.sdk.cubism.core.** { *; }

# ONNX Runtime's native code looks up Java classes and fields by name.
-keep class ai.onnxruntime.** { *; }
