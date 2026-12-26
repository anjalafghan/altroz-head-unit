# Google's R8: drops unused code and speeds up the rest. Names stay, so error logs remain readable.
-dontobfuscate
-allowaccessmodification
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable
-keep class com.altroz.nowplaying.MainActivity { <init>(); }
-keep class com.altroz.nowplaying.HomeActivity { <init>(); }
-keep class com.altroz.nowplaying.HomeButton { <init>(); }
-keep class com.altroz.nowplaying.NetTest { <init>(); }
-keep class org.conscrypt.** { *; }
-dontwarn **
