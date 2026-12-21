plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.kotlinAndroid)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    id("com.google.gms.google-services")
}

android {
    namespace = "com.bookamigo.android"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.bookamigo.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }

    buildTypes {
        debug {
            manifestPlaceholders["usesCleartextTraffic"] = true
            manifestPlaceholders["mapsApiKey"] = (project.findProperty("BOOKAMIGO_MAPS_API_KEY") as? String) ?: System.getenv("BOOKAMIGO_MAPS_API_KEY") ?: ""
            val debugUrl = (project.findProperty("BOOKAMIGO_API_BASE_URL") as? String)
                ?: System.getenv("BOOKAMIGO_API_BASE_URL")
                ?: "https://bndavxvdlrmfumiywbcs.supabase.co/functions/v1/auth"
            buildConfigField("String", "API_BASE_URL", "\"$debugUrl\"")
            val marketplaceUrl = (project.findProperty("BOOKAMIGO_MARKETPLACE_BASE_URL") as? String)
                ?: System.getenv("BOOKAMIGO_MARKETPLACE_BASE_URL")
                ?: "https://bndavxvdlrmfumiywbcs.supabase.co/functions/v1/marketplace"
            buildConfigField("String", "MARKETPLACE_BASE_URL", "\"$marketplaceUrl\"")
            buildConfigField("String", "DEBUG_BUILD_ID", "\"customer-home-recovery-2f5cc47\"")
        }
        release {
            manifestPlaceholders["usesCleartextTraffic"] = false
            manifestPlaceholders["mapsApiKey"] = (project.findProperty("BOOKAMIGO_MAPS_API_KEY") as? String) ?: System.getenv("BOOKAMIGO_MAPS_API_KEY") ?: ""
            val releaseUrl = (project.findProperty("BOOKAMIGO_API_BASE_URL") as? String)
                ?: System.getenv("BOOKAMIGO_API_BASE_URL")
                ?: "https://bndavxvdlrmfumiywbcs.supabase.co/functions/v1/auth"
            require(releaseUrl.startsWith("https://")) { "Release API_BASE_URL must use https://" }
            buildConfigField("String", "API_BASE_URL", "\"$releaseUrl\"")
            val marketplaceUrl = (project.findProperty("BOOKAMIGO_MARKETPLACE_BASE_URL") as? String)
                ?: System.getenv("BOOKAMIGO_MARKETPLACE_BASE_URL")
                ?: "https://bndavxvdlrmfumiywbcs.supabase.co/functions/v1/marketplace"
            if (marketplaceUrl.isNotBlank()) require(marketplaceUrl.startsWith("https://")) { "Release MARKETPLACE_BASE_URL must use https://" }
            buildConfigField("String", "MARKETPLACE_BASE_URL", "\"$marketplaceUrl\"")
            buildConfigField("String", "DEBUG_BUILD_ID", "\"release-no-debug-id\"")
        }
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf("-Xskip-metadata-version-check")
    }
}

dependencies {
    implementation(projects.shared)
    implementation(libs.androidx.activity.compose)
    implementation(platform("com.google.firebase:firebase-bom:35.2.0"))
    implementation("com.google.firebase:firebase-analytics")
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-messaging")
    implementation("com.google.android.gms:play-services-location:21.3.0")
    implementation("com.google.android.gms:play-services-maps:19.0.0")
    implementation("com.google.maps.android:maps-compose:6.1.0")
    implementation("com.razorpay:checkout:1.6.41")
}
