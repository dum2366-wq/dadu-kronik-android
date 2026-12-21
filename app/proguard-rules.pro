# Keep data model & JSON classes safe under R8 minification
-keep class com.example.dadukronik.model.** { *; }
-keep class org.json.** { *; }
-keep class androidx.core.content.FileProvider { *; }
-dontwarn org.json.**
