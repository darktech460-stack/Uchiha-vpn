plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.uchihavpn"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.nexora.vpn"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    buildTypes {
        getByName("release") {
            val apiBase = providers.gradleProperty("nexoraApiBaseUrl").orElse("https://8328-i9gs3deb8kspgh2t7pzp9-36572885.sg1.manus.computer").get()
            buildConfigField("String", "NEXORA_API_BASE_URL", "\"$apiBase\"")
        }
        getByName("debug") {
            val apiBase = providers.gradleProperty("nexoraApiBaseUrl").orElse("https://8328-i9gs3deb8kspgh2t7pzp9-36572885.sg1.manus.computer").get()
            buildConfigField("String", "NEXORA_API_BASE_URL", "\"$apiBase\"")
        }
    }


    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(files("libs/libXray.aar"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
