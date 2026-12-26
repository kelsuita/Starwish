# Keep generated kotlinx.serialization serializers for backup models.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**

-keep,includedescriptorclasses class com.kelsuita.starswish.data.**$$serializer { *; }
-keepclassmembers class com.kelsuita.starswish.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.kelsuita.starswish.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# R8 inlining/optimizing MiuixTheme in release leaves the page background black on light theme
# (Miuix 0.9.5-rc06); keep the theme entry point unoptimized.
-keep class top.yukonga.miuix.kmp.theme.MiuixThemeKt { *; }
