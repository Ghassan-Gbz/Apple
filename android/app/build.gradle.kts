plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Release signing is OPTIONAL and driven only by environment variables / Gradle properties.
// Nothing secret is stored in the repository. See GITHUB_APK_GUIDE.md.
val gbzKeystorePath: String? = System.getenv("GBZ_KEYSTORE_PATH") ?: (project.findProperty("GBZ_KEYSTORE_PATH") as String?)
val gbzKeystorePassword: String? = System.getenv("GBZ_KEYSTORE_PASSWORD") ?: (project.findProperty("GBZ_KEYSTORE_PASSWORD") as String?)
val gbzKeyAlias: String? = System.getenv("GBZ_KEY_ALIAS") ?: (project.findProperty("GBZ_KEY_ALIAS") as String?)
val gbzKeyPassword: String? = System.getenv("GBZ_KEY_PASSWORD") ?: (project.findProperty("GBZ_KEY_PASSWORD") as String?)
val hasReleaseSigning = !gbzKeystorePath.isNullOrBlank() && file(gbzKeystorePath).exists() &&
    !gbzKeystorePassword.isNullOrBlank() && !gbzKeyAlias.isNullOrBlank() && !gbzKeyPassword.isNullOrBlank()

android {
    namespace = "com.gbz.os"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.gbz.os"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "RELEASE_CHANNEL", "\"stable-preview\"")
        buildConfigField("String", "BUILD_NUMBER", "\"${System.getenv("GITHUB_RUN_NUMBER") ?: "local"}\"")
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(gbzKeystorePath!!)
                storePassword = gbzKeystorePassword
                keyAlias = gbzKeyAlias
                keyPassword = gbzKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = false // R8 needs > 2 GB heap; enable on a larger machine if a smaller APK is wanted
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
    lint {
        abortOnError = false
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}
