# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in /Users/gfan/dev/sdk_current/tools/proguard/proguard-android.txt
# You can edit the include path and order by changing the proguardFiles
# directive in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

-keepattributes LineNumberTable,SourceFile
-keep class com.tutpro.baresip.plus.Camera2 { *; }
-dontobfuscate
-dontoptimize

# Keep specific navigationevent classes required for platform back callback invocation
-keep class androidx.navigationevent.NavigationEventInput {
    *;
}
-keep class androidx.navigationevent.OnBackInvokedInput {
    *;
}
