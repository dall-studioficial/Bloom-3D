plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.dallstudio.wallpapers3d"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.dallstudio.wallpapers3d"
        minSdk = 26
        targetSdk = 36
        versionCode = 27
        versionName = "3.6.0"
    }

    val releaseStoreFile = providers.environmentVariable("BLOOM_RELEASE_STORE_FILE").orNull
    val releaseStorePassword = providers.environmentVariable("BLOOM_RELEASE_STORE_PASSWORD").orNull
    val releaseKeyAlias = providers.environmentVariable("BLOOM_RELEASE_KEY_ALIAS").orNull
    val releaseKeyPassword = providers.environmentVariable("BLOOM_RELEASE_KEY_PASSWORD").orNull
    val releaseSigningValues = listOf(
        releaseStoreFile,
        releaseStorePassword,
        releaseKeyAlias,
        releaseKeyPassword
    )
    val hasReleaseSigning = releaseSigningValues.all { !it.isNullOrBlank() }
    if (releaseSigningValues.any { !it.isNullOrBlank() } && !hasReleaseSigning) {
        throw GradleException("Configure all BLOOM_RELEASE_* environment variables to sign release builds.")
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(requireNotNull(releaseStoreFile))
                storePassword = requireNotNull(releaseStorePassword)
                keyAlias = requireNotNull(releaseKeyAlias)
                keyPassword = requireNotNull(releaseKeyPassword)
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)

    debugImplementation(libs.androidx.compose.ui.tooling)
}
