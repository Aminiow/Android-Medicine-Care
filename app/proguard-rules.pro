# Medicare proguard rules (release build uses minifyEnabled=false, so these are
# defensive defaults kept for when shrinking is enabled in a future build).
-keepattributes Signature
-keepattributes *Annotation*
# Gson uses reflection over model classes.
-keep class com.aminio.medicare.model.** { *; }
-keep class com.aminio.medicare.data.BackupService$Snapshot { *; }
-dontwarn com.google.errorprone.annotations.**
