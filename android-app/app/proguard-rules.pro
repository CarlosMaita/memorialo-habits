-keep class kotlinx.serialization.** { *; }
-keepclassmembers class com.memorialo.app.core.network.** {
    <fields>;
}
-keepattributes *Annotation*,InnerClasses
-dontwarn kotlinx.serialization.**
-dontwarn javax.annotation.**
