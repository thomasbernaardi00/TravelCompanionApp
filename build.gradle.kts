// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    id("com.android.application") version "8.8.0" apply false
    id("org.jetbrains.kotlin.android") version "2.1.10" apply false
    id("androidx.navigation.safeargs.kotlin") version "2.8.3" apply false
}
val mapsApiKey = project.findProperty("MAPS_API_KEY") ?: ""

android {
    defaultConfig {
        resValue("string", "google_maps_key", mapsApiKey.toString())
    }
}