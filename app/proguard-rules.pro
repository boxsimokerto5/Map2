# Preserve source file and line numbers for Play Console deobfuscated stack traces
-keepattributes SourceFile,LineNumberTable,Signature,*Annotation*,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# =========================================================
# MapLibre Native SDK & GeoJSON
# =========================================================
-keep class org.maplibre.android.** { *; }
-keep class org.maplibre.geojson.** { *; }
-dontwarn org.maplibre.**

# =========================================================
# Retrofit 2 & OkHttp 4
# =========================================================
-keep,allowobfuscation,allowshrinking interface com.example.map.NominatimApiService { *; }
-keep,allowobfuscation,allowshrinking interface com.example.map.OsrmApiService { *; }
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**

# =========================================================
# Moshi Codegen (@JsonClass(generateAdapter = true))
# =========================================================
-keep @com.squareup.moshi.JsonClass class com.example.map.** { *; }
-keep class com.example.map.**JsonAdapter {
    public <init>(com.squareup.moshi.Moshi);
}
-keepclassmembers class * {
    @com.squareup.moshi.Json <fields>;
}

# =========================================================
# Room Database & Entities
# =========================================================
-keep class * extends androidx.room.RoomDatabase
-keep class com.example.data.local.*_Impl { *; }
-keep class com.example.data.local.*Entity { *; }

# =========================================================
# General Kotlin / Annotation Safety
# =========================================================
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
