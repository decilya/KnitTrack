import com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
    id("kotlin-parcelize")
    id("io.gitlab.arturbosch.detekt")
    id("com.google.gms.google-services")
    id("com.google.firebase.crashlytics")
}
// Ключ загрузки хранит владелец. Значения приходят из ~/.gradle/gradle.properties или из CI
// (ORG_GRADLE_PROJECT_*); без них release-сборка остаётся неподписанной.
val uploadKeystore: String? = providers.gradleProperty("knittrackKeystoreFile").orNull

android {
    namespace = "com.knittrack.app"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    defaultConfig {
        // Имя в Google Play, после публикации не меняется. Пакет кода (namespace) от него не зависит.
        applicationId = "com.decilya.knittrack"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    signingConfigs {
        if (uploadKeystore != null) {
            create("upload") {
                storeFile = file(uploadKeystore)
                storePassword = providers.gradleProperty("knittrackKeystorePassword").get()
                keyAlias = providers.gradleProperty("knittrackKeyAlias").get()
                keyPassword = providers.gradleProperty("knittrackKeyPassword").get()
            }
        }
    }
    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("upload")
            // Без настроек Firebase отправлять mapping некуда, и сборка бы падала.
            configure<CrashlyticsExtension> {
                mappingFileUploadEnabled = file("google-services.json").exists()
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
    googleServices {
        missingGoogleServicesStrategy = com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy.WARN
    }

    sourceSets {
        getByName("androidTest").assets.directories.add("$projectDir/schemas")
        getByName("test").assets.directories.add("$projectDir/schemas")
        getByName("test").resources.directories.add("$projectDir/schemas")
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            // Классы тестов независимы: у каждого своя база и свой TimeProvider.
            all { it.maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceAtLeast(1) }
        }
    }
}
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

detekt {
    allRules = false
    config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
    baseline = file("$rootDir/config/detekt/baseline.xml")
}
dependencies {
    // Firebase (BoM)
    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-crashlytics")
    // Navigation
    implementation("androidx.navigation:navigation-compose:2.10.2")
    val composeBom = platform("androidx.compose:compose-bom:2026.12.00")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.20.0")
    implementation("androidx.core:core-splashscreen:1.2.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("com.google.dagger:hilt-android:2.61")
    ksp("com.google.dagger:hilt-compiler:2.61")
    testImplementation("com.google.dagger:hilt-android-testing:2.61")
    kspTest("com.google.dagger:hilt-compiler:2.61")
    implementation("androidx.hilt:hilt-lifecycle-viewmodel-compose:1.4.0")
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("androidx.datastore:datastore-preferences:1.3.0")
    implementation("com.google.code.gson:gson:2.15.0")
    implementation("com.jakewharton.timber:timber:5.0.1")
    implementation("sh.calvin.reorderable:reorderable:3.1.0")
    // Окно оценки Google Play
    implementation("com.google.android.play:review:2.0.2")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
    // Compose UI-тесты на JVM (Robolectric). Activity регистрируется в ComposeUiTestBase,
    // а не через ui-test-manifest: тот не попадает в манифест unit-тестов и ломает release-прогон.
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.test:core-ktx:1.7.0")
    testImplementation("androidx.room:room-testing:2.8.5")
    testImplementation("io.mockk:mockk:1.14.13")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    // Инструментальные тесты (эмулятор/устройство)
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test:core-ktx:1.7.0")
    androidTestImplementation("androidx.room:room-testing:2.8.5")
}
