# Soham Launcher (SAROTECH) R8 / ProGuard Rules
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

-keep public class com.sarotech.sohamlauncher.SohamApp
-keep public class com.sarotech.sohamlauncher.ui.view.** { *; }
-keep public class com.sarotech.sohamlauncher.service.** { *; }

-dontwarn kotlinx.coroutines.**
-dontwarn androidx.biometric.**
