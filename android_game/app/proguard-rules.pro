# Keep OsmDroid reflection-instantiated tile sources and overlays
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**

# Keep domain models for serialization/state safety
-keep class com.sectorzero.citydefense.domain.model.** { *; }
