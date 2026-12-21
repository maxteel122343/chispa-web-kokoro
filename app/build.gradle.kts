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
        applicationId = "com.aistudio.chispa.wkcsbu"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        val envTtsUrl = System.getenv("CHISPA_TTS_URL")
            ?.trim()
            ?.trim('"', '\'')
            ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
        val fileTtsUrl = listOf(
            rootProject.file(".env"),
            rootProject.file(".env.example"),
        ).firstNotNullOfOrNull { envFile ->
            if (!envFile.isFile) null
            else envFile.useLines { lines ->
                lines.map { it.trim() }
                    .firstOrNull { it.startsWith("CHISPA_TTS_URL=") }
                    ?.substringAfter("=")
                    ?.trim()
                    ?.trim('"', '\'')
                    ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
            }
        }
        val resolvedChispaTtsUrl = envTtsUrl
            ?: fileTtsUrl
            ?: "https://web-tau-seven-t7yuo47lw8.vercel.app/api/tts"

        buildConfigField(
            "String",
            "CHISPA_TTS_URL",
            "\"${resolvedChispaTtsUrl.replace("\\", "\\\\").replace("\"", "\\\"")}\"",
        )

        val envChatUrl = System.getenv("CHISPA_CHAT_URL")
            ?.trim()
            ?.trim('"', '\'')
            ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
        val fileChatUrl = listOf(
            rootProject.file(".env"),
            rootProject.file(".env.example"),
        ).firstNotNullOfOrNull { envFile ->
            if (!envFile.isFile) null
            else envFile.useLines { lines ->
                lines.map { it.trim() }
                    .firstOrNull { it.startsWith("CHISPA_CHAT_URL=") }
                    ?.substringAfter("=")
                    ?.trim()
                    ?.trim('"', '\'')
                    ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
            }
        }
        val resolvedChispaChatUrl = envChatUrl
            ?: fileChatUrl
            ?: "https://web-tau-seven-t7yuo47lw8.vercel.app/api/chat"

        buildConfigField(
            "String",
            "CHISPA_CHAT_URL",
            "\"${resolvedChispaChatUrl.replace("\\", "\\\\").replace("\"", "\\\"")}\"",
        )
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
        debug {
            signingConfig = signingConfigs.getByName("debugConfig")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debugConfig")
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

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

secrets {
    // Configure real secrets in the AI Studio Secrets panel (injected into .env).
    // Placeholder defaults live in .env.example (committed without real keys).
    propertiesFileName = ".env"
    defaultPropertiesFileName = ".env.example"
    // Handled explicitly in defaultConfig so an empty entry in .env doesn't emit invalid Java syntax.
    ignoreList.add("CHISPA_TTS_URL")
    ignoreList.add("CHISPA_CHAT_URL")
    // Kept exclusively on the Vercel server proxy — never bundled into the APK.
    ignoreList.add("QWEN_API_KEY")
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
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.google.material)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.android)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(platform(libs.supabase.bom))
    implementation(libs.supabase.postgrest)
    implementation(libs.supabase.auth)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
