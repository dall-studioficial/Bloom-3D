# Keep LiveWallpaperService entry point for Android system manifest lookup
-keep class com.dallstudio.wallpapers3d.service.LiveWallpaperService { *; }

# Keep GL and Model classes to preserve JSON serialization and OpenGL binding methods
-keep class com.dallstudio.wallpapers3d.model.** { *; }
-keep class com.dallstudio.wallpapers3d.gl.** { *; }

# Preserve line numbers and source file names for production stack trace symbolication in Play Console
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

