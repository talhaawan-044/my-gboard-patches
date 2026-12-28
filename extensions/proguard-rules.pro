# R8 rules shared by all extensions (applied in settings.gradle.kts).

-dontobfuscate
-dontoptimize
-keepattributes *

# Keep all extension classes and dependencies except unused Kotlin stdlib classes.
-keep class !kotlin.**,!kotlinx.**,** {
    *;
}
