# ProGuard rules for Ledgerly
# Enable optimization
-optimizationpasses 5
-dontusemaximumsourcenames
-dontpreverify

# Keep Hilt generated classes
-keep class dagger.hilt.** { *; }
-keep class com.user.ledgerly.**_HiltComponents { *; }
-keep class * extends dagger.hilt.internal.ModulesInjector
-keep class * extends dagger.internal.MembersInjector
-keep @dagger.hilt.android.migration.StartWithContexts class *
-keep class dagger.hilt._internal.** { *; }
-keep class hilt_aggregated_deps.** { *; }

# Keep Room entities and DAOs
-keep class com.user.ledgerly.data.entity.** { *; }
-keep class com.user.ledgerly.data.dao.** { *; }
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao interface *
-keepclassmembers class * extends androidx.room.RoomDatabase {
    <methods>;
}

# Keep Room generated code
-keep class **Impl { *; }
-keep class **Factory { *; }
-keep class **Dao { *; }
-keep @androidx.room.Dao classes
-keep @androidx.room.Entity classes
-keep @androidx.room.Dao classes
-keep @androidx.room.FullyQualifiedColumnType classes
-keep @androidx.room.ColumnInfo classes

# Keep Parcelable implementations
-keepclassmembers class * implements androidx.room.Entity {
    static **<init>(android.os.Parcel);
    static android.os.Parcelable$Creator<?>[] access$000;
    static * access$000(***);
    public <init>(android.os.Parcel);
    public void writeToParcel(android.os.Parcel,int);
}

# Keep DataStore
-keep class androidx.datastore.** { *; }
-keep class com.user.ledgerly.data.store.** { *; }

# Keep WorkManager
-keep class androidx.work.** { *; }
-keep class * extends androidx.work.ListenableWorker
-keep class * extends androidx.work.CoroutineWorker
-keep class * extends androidx.work.OneTimeWorkRequest
-keep class * extends androidx.work.PeriodicWorkRequest
-dontwarn androidx.work.impl.utils.thread.NameFactory
-dontwarn androidx.work.impl.utils.taskexecutor.WorkManagerTaskExecutor
-dontwarn androidx.work.impl.WorkerThreadFactory

# Keep Biometric
-keep class androidx.biometric.** { *; }

# Keep Navigation
-keep class androidx.navigation.** { *; }

# Keep Compose
-keep class androidx.compose.** { *; }
-keep class * extends androidx.compose.ui.graphics.vector.ImageVector
-keep class * extends androidx.compose.material3icons.**

# Keep Material3
-keep class androidx.compose.material3.** { *; }
-keep class androidx.compose.material.** { *; }

# Keep serialization
-keep class kotlinx.serialization.** { *; }
-keep class com.user.ledgerly.domain.model.** { *; }

# Keep Vico charts (if enabled)
-keep class com.patrykpolewicz.vico.** { *; }
-dontwarn com.patrykpolewicz.vico.**

# Keep Kotlin Coroutines
-keep class kotlin.coroutines.** { *; }
-keep class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.coroutines.flow.**

# Keep Retrofit (if added in future)
-if class okhttp3.OkHttpClient
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
-dontwarn okhttp3.**

# Keep logging methods for debug builds only
# Release builds strip these via assumenosideeffects
-keepclassmembers class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
    public static *** w(...);
}

# Remove debug logging in release
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
    public static *** w(...);
}

# Android specific - prevent obfuscation of resource classes
-keep class com.user.ledgerly.R { *; }
-keep class com.user.ledgerly.R$* { *; }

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

# Keep custom views
-keep public class com.user.ledgerly.ui.** { *; }

# Keep application classes
-keep public class com.user.ledgerly.LedgerlyApplication { *; }

# Keep Activity classes
-keep public class * extends android.app.Activity { *; }

# Keep Fragment classes
-keep public class * extends androidx.fragment.app.Fragment { *; }

# Keep ViewModel classes
-keep public class * extends androidx.lifecycle.ViewModel { *; }

# Keep Repository classes
-keep class com.user.ledgerly.data.repository.** { *; }

# Keep UseCase classes
-keep class com.user.ledgerly.domain.usecase.** { *; }

# Keep Parser classes
-keep class com.user.ledgerly.parser.** { *; }

# Keep Worker classes
-keep class * extends androidx.work.Worker { *; }

# Keep Capture classes
-keep class com.user.ledgerly.capture.** { *; }

# Keep Categorizer classes
-keep class com.user.ledgerly.categorizer.** { *; }

# Keep IMAP and JavaMail / Activation classes for release builds
-keep class com.user.ledgerly.imap.** { *; }
-keep class javax.mail.** { *; }
-keep class com.sun.mail.** { *; }
-keep class javax.activation.** { *; }
-keep class com.sun.activation.** { *; }
-keep class org.apache.harmony.awt.** { *; }
-dontwarn javax.mail.**
-dontwarn com.sun.mail.**
-dontwarn javax.activation.**
-dontwarn com.sun.activation.**
-dontwarn org.apache.harmony.awt.**
-dontwarn java.awt.**
-dontwarn javax.security.**

# Keep Crypto utilities (if any)
-keep class com.user.ledgerly.util.** { *; }

# Suppress warnings for known libraries
-dontwarn kotlinx.coroutines.**
-dontwarn androidx.lifecycle.**
-dontwarn androidx.hilt.**
-dontwarn com.patrykpolewicz.vico.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**

# Keep Kotlin metadata
-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*
-keepattributes RuntimeVisibleAnnotations
-keepattributes RuntimeTypeAnnotations

# Allow optimization access to protected methods
-keepallowoptimization