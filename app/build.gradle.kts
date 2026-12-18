plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.dallstudio.wallpapers3d"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.dallstudio.wallpapers3d"
        minSdk = 26
        targetSdk = 37
        versionCode = 13
        versionName = "1.3"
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
        buildConfig = true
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
    implementation(libs.play.billing.ktx)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)

    debugImplementation(libs.androidx.compose.ui.tooling)
}

val compileSceneAssets by tasks.registering {
    group = "build"
    description = "Compiles raw 3D models/textures from scene-src/ into binary .bin assets."
    val sceneSrcDir = rootProject.file("scene-src")
    val assetsSceneDir = file("src/main/assets/scene")
    val scriptFile = rootProject.file("build_apk.py")

    inputs.dir(sceneSrcDir).optional()
    inputs.file(scriptFile).optional()
    outputs.dir(assetsSceneDir)

    doLast {
        if (!sceneSrcDir.exists() || !scriptFile.exists()) return@doLast
        val pythonCandidates = if (System.getProperty("os.name").lowercase().contains("win")) {
            listOf("py", "python", "python3")
        } else {
            listOf("python3", "python")
        }
        var compiled = false
        for (py in pythonCandidates) {
            try {
                val proc = ProcessBuilder(py, scriptFile.absolutePath, "--assets-only")
                    .directory(rootProject.projectDir)
                    .inheritIO()
                    .start()
                if (proc.waitFor() == 0) {
                    compiled = true
                    break
                }
            } catch (_: Exception) {
                // Try next Python executable
            }
        }
        if (!compiled) {
            logger.lifecycle("Python not found on PATH; using pre-compiled .bin assets in app/src/main/assets/scene/.")
        }
    }
}

tasks.named("preBuild") {
    dependsOn(compileSceneAssets)
}

