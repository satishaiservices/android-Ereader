# =====================================================================
# ePustak Strict R8 / ProGuard Rules
# =====================================================================

-repackageclasses 'in.satishyadav.epustak.o'
-allowaccessmodification
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Application Entry & Manifest Components
-keep public class in.satishyadav.epustak.EPustakApplication
-keep public class in.satishyadav.epustak.presentation.MainActivity

# Room 2.7.1 Entities, DAOs, and Generated Database Implementation
-keep class * extends androidx.room.RoomDatabase {
    *;
}
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao class * { *; }
-keep class in.satishyadav.epustak.data.local.db.*_Impl { *; }
-dontwarn androidx.room.paging.**

# DataStore Preferences 1.1.7 (Lite Protobuf Reflection)
-keepclassmembers class androidx.datastore.preferences.PreferencesProto$PreferenceMap {
    private androidx.datastore.preferences.protobuf.MapFieldLite preferences_;
}
-keepclassmembers class androidx.datastore.preferences.PreferencesProto$Value {
    private java.lang.Object value_;
    private int valueCase_;
}
-keep class androidx.datastore.preferences.PreferencesProto** { *; }
-dontwarn androidx.datastore.preferences.**

# Kotlin Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**

# Strip verbose debug logs in release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
