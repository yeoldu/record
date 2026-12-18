plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    // Снимки экранов без телефона: ./gradlew recordPaparazziDebug
    id("app.cash.paparazzi")
}

android {
    namespace = "com.dia.record"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.dia.record"
        // 26: AudioRecord.setPreferredDevice и MediaCodec AAC есть везде;
        // OGG/Opus включается только с API 29, это проверяется в коде.
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
        // Vosk тянет нативные библиотеки под все процессоры; оставляем телефонные ARM.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Подписываем debug-ключом, чтобы release-APK можно было сразу поставить.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures { compose = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.4")
    implementation("androidx.activity:activity-compose:1.9.1")

    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("com.alphacephei:vosk-android:0.3.75")
}
