# Keep the accessibility service class referenced from the manifest.
-keep class io.github.eminbayramov.openshade.ShadeService { *; }
# Looked up by name in ShizukuShell.
-keepclassmembers class rikka.shizuku.Shizuku { *** newProcess(...); }

# LiquidGlass: keep the view classes and their JNI entry points.
-keep class com.example.liquidglass.** { *; }
-keepclasseswithmembernames class * { native <methods>; }
