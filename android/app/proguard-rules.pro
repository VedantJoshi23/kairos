# R8 rules for the release build (docs/release/RELEASE-CHECKLIST.md; STD-PERFORMANCE; Law 1).
# Most libraries ship consumer rules; the ones below are written out so that a library bump
# cannot silently drop them, and for what only this app knows. CI runs the minified build
# on the emulator (ci/release-emulator.sh) and uploads R8's mapping.txt and missing_rules.txt.

# Crash reports and Play's deobfuscation: keep file names and line numbers in stack traces.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# The error sheet and the crash report print an exception's class name; keep those readable.
-keepnames class * extends java.lang.Throwable

# Annotations, generics and inner-class info that reflection-based libraries read.
-keepattributes *Annotation*,InnerClasses,Signature,Exceptions,EnclosingMethod

# kotlinx.serialization: the bootstrap file, the skin catalogue and style guard (JSON), the trip
# and the boot record (protobuf), the guidance engine's gateway JSON (the JsonElement tree).
# Generated serializers are found through Companion.serializer() and $$serializer.
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class io.github.vedantjoshi23.kairos.**$$serializer { *; }
-keepclassmembers class io.github.vedantjoshi23.kairos.** { *** Companion; }
-keepclasseswithmembers class io.github.vedantjoshi23.kairos.** { kotlinx.serialization.KSerializer serializer(...); }

# Room: the database is instantiated by name (TripDatabase_Impl, and the location one); entities and
# DAOs are reached by generated code. -dontwarn for the optional paging artifact.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-dontwarn androidx.room.paging.**

# Hilt and Dagger: the generated components and the Application, activity and service entry points
# are kept by the Hilt Gradle plugin and the libraries' consumer rules.

# DataStore (preferences): protobuf-lite messages are reflected on for their fields.
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite { <fields>; }

# MapLibre Native calls Java from C++ (JNI) by name and its GeoJSON types go through Gson, so the
# SDK stays whole. Its native libraries are not touched by R8 anyway.
-keep class org.maplibre.** { *; }
-dontwarn org.maplibre.**
-keepclassmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-dontwarn com.google.gson.**
-dontwarn okhttp3.**
-dontwarn okio.**

# Annotation-only artifacts some libraries reference but do not ship.
-dontwarn javax.annotation.**
-dontwarn org.checkerframework.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
