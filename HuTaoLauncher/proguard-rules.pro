-dontwarn org.slf4j.impl.StaticLoggerBinder
-dontwarn com.github.luben.zstd.**
-dontwarn org.brotli.dec.**
-dontwarn java.lang.management.**
-dontwarn io.ktor.util.debug.**
-dontwarn java.awt.**
-dontwarn javax.swing.**
-dontwarn javax.naming.**
-dontwarn sun.misc.**
-dontwarn org.codehaus.**
-dontwarn org.apache.commons.logging.**
-dontwarn io.netty.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# Preserve native JNI methods across all modules
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# Room
-keepclassmembers class * {
    @androidx.room.* <fields>;
    @androidx.room.* <methods>;
}

# SDL & Native Bridges
-keep class org.libsdl.app.** { *; }
-keep class com.hutao.launcher.game.sdl.** { *; }
-keep class com.hutao.launcher.ui.control.input.** { *; }
-keep class org.lwjgl.glfw.CallbackBridge { *; }
-keep class com.oracle.dalvik.VMLauncher { *; }
-keep class com.hutao.launcher.bridge.** { *; }
-keep class com.hutao.launcher.utils.device.VulkanChecker { *; }
-keep class com.hutao.launcher.utils.device.VulkanCapabilities { *; }
-keep interface com.hutao.launcher.utils.device.VulkanLogCallback { *; }
-keep class com.hutao.launcher.game.input.CriticalNativeTest { *; }
-keep class com.hutao.launcher.rust.** { *; }

# Prevent R8 from over-optimizing constructors (Hilt + proguard-android-optimize.txt)
-keepclassmembers,allowobfuscation class * {
    @dagger.hilt.internal.GeneratedEntryPoint <init>(...);
}
-keep,allowobfuscation @dagger.hilt.android.AndroidEntryPoint class *

# Gson / Kotlinx Serialization Models & Enums
-keepclassmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep,allowobfuscation @kotlinx.serialization.Serializable class **
-keepclassmembers class * {
    @kotlinx.serialization.SerialName <fields>;
}
-keep class com.hutao.launcher.game.version.** { *; }
-keep class com.hutao.launcher.game.addons.** { *; }
-keep class com.hutao.launcher.game.download.** { *; }
-keep class com.hutao.launcher.game.account.** { *; }
-keep class com.hutao.launcher.game.renderer.** { *; }
-keep class com.hutao.launcher.info.** { *; }
-keep class com.hutao.launcher.upgrade.** { *; }
-keep class com.hutao.launcher.utils.logging.** { *; }
-keep class com.hutao.launcher.setting.** { *; }
-keep class com.hutao.launcher.ui.screens.NormalNavKey** { *; }
-keep class com.hutao.launcher.ui.screens.NestedNavKey** { *; }

# Libraries & Native Helpers
-keep class org.jackhuang.hmcl.** { *; }
-keep class com.movtery.** { *; }
-keep class com.github.steveice10.opennbt.** { *; }
-keep class org.jcodings.** { *; }
