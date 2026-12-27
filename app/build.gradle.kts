import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// GitHub Actions sets these variables. The defaults are only used elsewhere.
val repository = providers.environmentVariable("GITHUB_REPOSITORY").orElse("UglyAssCock/University-DZ").get()
val buildNumber = providers.environmentVariable("GITHUB_RUN_NUMBER").orElse("1").get().toInt()
val keystorePath = providers.environmentVariable("KEYSTORE_FILE").orNull

// The manifest needs the AdMob app ID too. Reading it from AdConfig.kt keeps one place to edit.
val adMobAppId = providers.fileContents(
    layout.projectDirectory.file("src/main/java/com/universitydz/app/ads/AdConfig.kt"),
).asText.map { source ->
    Regex("""APP_ID\s*=\s*"([^"]+)"""").find(source)?.groupValues?.get(1)
        ?: error("APP_ID not found in AdConfig.kt")
}.get()

android {
    namespace = "com.universitydz.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.universitydz.app"
        minSdk = 26
        targetSdk = 36
        versionCode = buildNumber
        versionName = "1.0.$buildNumber"
        manifestPlaceholders["adMobAppId"] = adMobAppId
        buildConfigField(
            "String",
            "CATALOG_URL",
            "\"https://raw.githubusercontent.com/$repository/main/data/catalog.json\"",
        )
        buildConfigField("String", "REPORT_URL", "\"https://github.com/$repository/issues/new\"")
    }

    signingConfigs {
        // A fixed debug key lets a new APK install over the previous one.
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = providers.environmentVariable("KEYSTORE_PASSWORD").get()
                keyAlias = "upload"
                keyPassword = providers.environmentVariable("KEYSTORE_PASSWORD").get()
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    bundle {
        // Keep French and Arabic in every install, so the in-app switch always works.
        language {
            enableSplit = false
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        freeCompilerArgs.add("-Xannotation-default-target=param-property")
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.icons)
    implementation(libs.androidx.core)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.compose)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.navigation)
    implementation(libs.androidx.datastore)
    implementation(libs.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.play.ads)
    testImplementation(libs.junit)
}
