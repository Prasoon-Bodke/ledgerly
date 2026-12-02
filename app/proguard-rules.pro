# ProGuard rules for Ledgerly

# Keep Hilt generated classes
-keep class dagger.hilt.** { *; }
-keep class com.prasoon.ledgerly.**_HiltComponents { *; }

# Keep Room entities and DAOs
-keep class com.prasoon.ledgerly.data.entity.** { *; }
-keep class com.prasoon.ledgerly.data.dao.** { *; }

# Keep serialization
-keep class kotlinx.serialization.** { *; }
-keep class com.prasoon.ledgerly.domain.model.** { *; }

# Keep Vico charts
-keep class com.patrykpolewicz.vico.** { *; }

# Keep WorkManager
-keep class androidx.work.** { *; }

# Keep Biometric
-keep class androidx.biometric.** { *; }

# Keep DataStore
-keep class androidx.datastore.** { *; }

# Keep Navigation
-keep class androidx.navigation.** { *; }

# Keep Compose
-keep class androidx.compose.** { *; }

# Keep Material3
-keep class androidx.compose.material3.** { *; }

# Prevent obfuscation of R class
-keep class com.prasoon.ledgerly.R
-keep class com.prasoon.ledgerly.R$* { *; }

# Keep enum values
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep Parcelable
-keep class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}

# Keep @Keep annotations
-keep @androidx.annotation.Keep class *
-keep @androidx.annotation.Keep interface *
-keepclassmembers @androidx.annotation.Keep class * { *; }
-keepclasseswithmembers @androidx.annotation.Keep class * { *; }

# Suppress warnings
-dontwarn kotlinx.coroutines.**
-dontwarn androidx.work.**
-dontwarn dagger.hilt.**
-dontwarn com.patrykpolewicz.vico.**

# Remove logging in release
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
    public static *** w(...);
}