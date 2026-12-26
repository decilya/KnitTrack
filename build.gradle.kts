buildscript {
    dependencies {
        // Kotlin встроен в AGP 9; версия компилятора задаётся здесь.
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21")
    }
}
// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    id("com.android.application") version "9.5.3" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    id("com.google.dagger.hilt.android") version "2.61" apply false
    id("com.google.devtools.ksp") version "2.3.16" apply false
    id("io.gitlab.arturbosch.detekt") version "1.23.8" apply false
    id("com.google.gms.google-services") version "4.6.0" apply false
    id("com.google.firebase.crashlytics") version "3.0.8" apply false
}
