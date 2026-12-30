plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val ktlint by configurations.creating

android {
    namespace = "com.btg47.tldr"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.btg47.tldr"
        minSdk = 33
        targetSdk = 37
        versionCode = 1
        versionName = "0.1"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // App personal, sin Play Store: se instala directo con la firma de esta computadora
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    // Imágenes de prueba: existen solo en local; sin ellas se ve el respaldo de cada sección
    sourceSets["main"].assets.directories += rootProject.file("prototipos/img").path

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions.unitTests.isIncludeAndroidResources = true
    testOptions.unitTests.all { it.maxParallelForks = 2 }
}

dependencies {
    ktlint(libs.ktlint.cli)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.room.runtime)
    ksp(libs.room.compiler)
    implementation(libs.jsoup)
    implementation(libs.msal)
    implementation(libs.work.runtime)
    implementation(libs.glance.appwidget)

    debugImplementation(libs.compose.ui.test.manifest)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.junit)
    testImplementation(libs.work.testing)
}

// Las reglas activas están en .editorconfig
val revisaKotlin by tasks.registering(JavaExec::class) {
    group = "verification"
    description = "Revisa el código Kotlin con ktlint"
    classpath = ktlint
    mainClass = "com.pinterest.ktlint.Main"
    args("src/**/*.kt")
}

tasks.named("check") { dependsOn(revisaKotlin) }
