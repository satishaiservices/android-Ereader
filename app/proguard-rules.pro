# =====================================================================
# ePustak Strict R8 / ProGuard Rules
# =====================================================================

-repackageclasses 'in.satishyadav.epustak.o'
-allowaccessmodification
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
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

# PDFBox-Android (2.0.27.0)
-keep class com.tom_roush.pdfbox.** { *; }
-dontwarn com.tom_roush.pdfbox.**
-keep class org.spongycastle.** { *; }
-dontwarn org.spongycastle.**
-keep class org.bouncycastle.** { *; }
-dontwarn org.bouncycastle.**
-dontnote sun.java2d.cmm.kcms.KcmsServiceProvider

# Apache POI (5.3.0), XMLBeans & Aalto StAX
-keep class schemaorg_apache_xmlbeans.** { *; }
-keep class org.apache.xmlbeans.** { *; }
-keep public class * extends org.apache.xmlbeans.XmlObject { *; }
-keeppackagenames org.apache.poi.ss.formula.function
-keeppackagenames org.apache.xmlbeans.**
-keep class com.fasterxml.aalto.stax.** { *; }
-keep class org.apache.poi.ss.usermodel.** { *; }
-keep class org.apache.poi.xssf.usermodel.** { *; }
-keep class org.apache.poi.hssf.usermodel.** { *; }
-keep class org.apache.poi.xwpf.usermodel.** { *; }
-keep class org.apache.poi.hwpf.usermodel.** { *; }
-keep class org.apache.poi.xslf.usermodel.** { *; }
-keep class org.apache.poi.hslf.usermodel.** { *; }
-keep class org.apache.poi.sl.usermodel.** { *; }
-keep class org.openxmlformats.schemas.** { *; }

-dontwarn org.apache.**
-dontwarn org.openxmlformats.**
-dontwarn org.etsi.**
-dontwarn org.w3.**
-dontwarn org.w3c.**
-dontwarn org.xml.sax.**
-dontwarn com.microsoft.**
-dontwarn com.graphbuilder.**
-dontwarn com.fasterxml.aalto.**
-dontwarn org.codehaus.stax2.**
-dontwarn org.slf4j.**
-dontwarn java.awt.**
-dontwarn java.beans.**
-dontwarn java.lang.management.**
-dontwarn java.rmi.**
-dontwarn java.sql.**
-dontwarn javax.awt.**
-dontwarn javax.datatransfer.**
-dontwarn javax.imageio.**
-dontwarn javax.management.**
-dontwarn javax.naming.**
-dontwarn javax.script.**
-dontwarn javax.sql.**
-dontwarn javax.swing.**
-dontwarn javax.xml.stream.**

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
