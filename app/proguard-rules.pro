# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in /Users/gfan/dev/sdk_current/tools/proguard/proguard-android.txt
# You can edit the include path and order by changing the proguardFiles
# directive in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Add any project specific keep options here:
-keepattributes LineNumberTable,SourceFile
-dontobfuscate
-dontoptimize

# Keep specific navigationevent classes required for platform back callback invocation
-keep class androidx.navigationevent.NavigationEventInput {
    *;
}
-keep class androidx.navigationevent.OnBackInvokedInput {
    *;
}
