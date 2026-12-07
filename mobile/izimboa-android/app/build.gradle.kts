plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Numéro de version, toujours croissant pour Google Play : VERSION_CODE pour une construction manuelle,
// 100 + numéro du run GitHub Actions en CI, 1 sinon.
val buildNumber = System.getenv("VERSION_CODE")?.toIntOrNull()
    ?: System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()?.plus(100)
    ?: 1

android {
    namespace = "com.izimboa.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.izimboa.app"
        minSdk = 26          // Android 8 : la grande majorité des téléphones au Cameroun
        targetSdk = 36
        versionCode = buildNumber
        versionName = "1.0.$buildNumber"

        buildConfigField("String", "API_URL", "\"https://api.izimboa.com\"")
        buildConfigField("String", "AUTH_URL", "\"https://auth.izimboa.com/realms/izimboa\"")
        buildConfigField("String", "CLIENT_ID", "\"izimboa-mobile\"")
        // Schéma propre à cette application : « izimboa:// » est déjà pris par Izimboa Pro sur les mêmes téléphones.
        buildConfigField("String", "REDIRECT_URI", "\"com.izimboa.app:/callback\"")
        manifestPlaceholders["appAuthRedirectScheme"] = "com.izimboa.app"
        // Service Course (VTC) : construit, mais fermé tant que la licence du ministère des Transports n'est pas obtenue.
        buildConfigField("boolean", "RIDES_ENABLED", "false")
    }

    // Signature de publication : clé d'envoi Google Play fournie par l'environnement, jamais dans le dépôt.
    val keystorePath = System.getenv("ANDROID_KEYSTORE_PATH")
    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystorePath != null) signingConfig = signingConfigs.getByName("release")
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    implementation(libs.play.services.location)
    implementation(libs.appauth)
    implementation(libs.okhttp)
    implementation(libs.okhttp.coroutines)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.osmdroid)           // carte OpenStreetMap, légère, sans clé Google
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit)
    // Captures d'écran des écrans sur la JVM : ./gradlew :app:testDebugUnitTest -Droborazzi.test.record=true
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}

tasks.withType<Test>().configureEach {
    systemProperty("roborazzi.test.record", System.getProperty("roborazzi.test.record") ?: "false")
    System.getenv("ROBOLECTRIC_DEPS_DIR")?.let {
        systemProperty("robolectric.offline", "true")
        systemProperty("robolectric.dependency.dir", it)
    }
}
