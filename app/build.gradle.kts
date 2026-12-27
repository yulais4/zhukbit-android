import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "ru.bcalc"
    compileSdk = 35

    defaultConfig {
        applicationId = "ru.zhukbit"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "1.1.0"
    }

    // Подпись release-сборки: android/keystore.properties (не коммитится), формат — см. README.
    // Без этого файла собирайте debug-APK (build-apk.ps1 делает это сам).
    val keystoreFile = rootProject.file("keystore.properties")
    signingConfigs {
        if (keystoreFile.exists()) {
            val props = Properties().apply { keystoreFile.inputStream().use { load(it) } }
            create("release") {
                storeFile = rootProject.file(props.getProperty("storeFile"))
                storePassword = props.getProperty("storePassword")
                keyAlias = props.getProperty("keyAlias")
                keyPassword = props.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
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
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    // Стиль Fluent 2 — библиотека Microsoft Fluent UI Android (Compose-контролы из пакета tokenized)
    implementation("com.microsoft.fluentui:fluentui_controls:0.3.4")
    implementation("com.microsoft.fluentui:fluentui_tablayout:0.3.5")
    implementation("com.microsoft.fluentui:fluentui_topappbars:0.3.9")
    // FluentTheme следит за темой через LiveData.observeAsState, но библиотека не объявляет эту зависимость
    implementation("androidx.compose.runtime:runtime-livedata")
    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    // В локальных тестах android.jar содержит только заглушки org.json — нужна настоящая реализация
    testImplementation("org.json:json:20240303")
}
