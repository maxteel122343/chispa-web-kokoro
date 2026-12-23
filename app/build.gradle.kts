plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.secrets)
}

android {
    namespace = "com.example"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.aistudio.chispa.kvrxmp"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        val envProps = mutableMapOf<String, String>()
        listOf(rootProject.file(".env.example"), rootProject.file(".env")).forEach { envFile ->
            if (envFile.exists()) {
                envFile.readLines().forEach { rawLine ->
                    val line = rawLine.trim()
                    if (line.isNotEmpty() && !line.startsWith("#") && line.contains("=")) {
                        val idx = line.indexOf("=")
                        val k = line.substring(0, idx).trim()
                        val v = line.substring(idx + 1).trim().removeSurrounding("\"").removeSurrounding("'")
                        if (k.isNotEmpty()) {
                            if (v.isNotEmpty() || !envProps.containsKey(k)) {
                                envProps[k] = v
                            }
                        }
                    }
                }
            }
        }
        val secretKeys = listOf(
            "CHISPA_TTS_URL",
            "KOKORO_FASTAPI_TTS_ENDPOINT",
            "KOKORO_TTS_API_KEY",
            "KOKORO_TTS_MODEL",
            "QWEN_API_KEY",
            "SUPABASE_ANON_KEY",
            "SUPABASE_URL",
            "VITE_SUPABASE_ANON_KEY",
            "VITE_SUPABASE_URL",
        )
        secretKeys.forEach { key ->
            val raw = if (key == "KOKORO_TTS_MODEL") {
                envProps[key].orEmpty().ifEmpty { "kokoro" }
            } else {
                envProps[key].orEmpty()
            }
            val escaped = raw.replace("\\", "\\\\").replace("\"", "\\\"")
            buildConfigField("String", key, "\"$escaped\"")
        }
    }

    signingConfigs {
        create("debugConfig") {
            storeFile = file("${rootDir}/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("debugConfig")
        }
        debug {
            signingConfig = signingConfigs.getByName("debugConfig")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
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

    androidResources {
        noCompress += "task"
    }
}

secrets {
    propertiesFileName = ".env"
    defaultPropertiesFileName = ".env.example"
    ignoreList.addAll(
        listOf(
            "CHISPA_TTS_URL",
            "KOKORO_FASTAPI_TTS_ENDPOINT",
            "KOKORO_TTS_API_KEY",
            "KOKORO_TTS_MODEL",
            "QWEN_API_KEY",
            "SUPABASE_ANON_KEY",
            "SUPABASE_URL",
            "VITE_SUPABASE_ANON_KEY",
            "VITE_SUPABASE_URL",
        )
    )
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
    implementation(libs.androidx.compose.material3.window.size)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.okhttp)
    implementation(libs.pdfbox.android)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.mediapipe.tasks.vision)

    testImplementation(libs.junit)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
