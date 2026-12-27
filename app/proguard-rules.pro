# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in C:\Users\user\AppData\Local\Android\Sdk/tools/proguard/proguard-android.txt
# You can edit the include path and order by changing the proguardFiles
# directive in build.gradle.

# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard/index.html

# WebView rules
-keepattributes EnclosingMethod,InnerClasses,Signature,SourceFile,LineNumberTable,*Annotation*,SourceDir

# For WebView JavaScript interfaces
-keepattributes JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep classes used in WebView
-keep class android.webkit.** { *; }

# Allow R8 to optimize but keep enough for debugging/mapping
-keepattributes SourceFile,LineNumberTable

# If you use ViewBinding, sometimes it's helpful to keep it if there are issues
-keep class com.indiacybercafe.app.databinding.** { *; }

# To prevent R8 from stripping away any methods that might be called from JavaScript
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep User model class for Firebase Realtime Database
-keep class com.indiacybercafe.app.models.** { *; }
-keepclassmembers class com.indiacybercafe.app.models.** { *; }

# Glide
-keep public class * extends com.bumptech.glide.module.AppGlideModule
-keep class com.bumptech.glide.GeneratedAppGlideModuleImpl { *; }
