# Add project specific ProGuard rules here.
 -keep class net.objecthunter.exp4j.ExpressionBuilder**
 -keepclassmembers class net.objecthunter.exp4j.ExpressionBuilder** {
    *;
 }
# Option screens & Fragments & JNI Bridges
 -keep class com.hutao.launcher.prefs.screens** {*;}
 -keep class com.hutao.launcher.rust.** {*;}
 -keep class com.hutao.launcher.ui.** {*;}
 -keep class com.hutao.launcher.updater.** {*;}
