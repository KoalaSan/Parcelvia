plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

val appVersionCode: Int = providers.environmentVariable("PARCELVIA_VERSION_CODE").orNull
    ?.trim()?.toIntOrNull()?.takeIf { it > 0 } ?: 1
val appVersionName: String = providers.environmentVariable("PARCELVIA_VERSION_NAME").orNull
    ?.trim()?.takeIf { it.isNotEmpty() } ?: "0.1.0-alpha"

android {
    namespace = "com.koalasan.parcelvia"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.koalasan.parcelvia"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
        vectorDrawables.useSupportLibrary = true
    }
    signingConfigs {
        // Firma alfa persistente (CI): si PARCELVIA_KEYSTORE_PATH existe, el debug
        // se firma siempre con la misma clave y las alfas se actualizan encima.
        val ksPath = providers.environmentVariable("PARCELVIA_KEYSTORE_PATH").orNull
        if (!ksPath.isNullOrBlank()) {
            create("alpha") {
                storeFile = file(ksPath)
                storePassword = providers.environmentVariable("PARCELVIA_KEYSTORE_PASSWORD").orNull
                keyAlias = "parcelvia-alpha"
                keyPassword = providers.environmentVariable("PARCELVIA_KEYSTORE_PASSWORD").orNull
            }
        }
    }
    buildTypes {
        debug {
            isMinifyEnabled = false
            signingConfigs.findByName("alpha")?.let { signingConfig = it }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true }
    lint { abortOnError = false; disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion") }
    testOptions { unitTests.isReturnDefaultValues = true }
    packaging { resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/LICENSE*", "/META-INF/NOTICE*") }
}
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        freeCompilerArgs.addAll("-opt-in=androidx.compose.material3.ExperimentalMaterial3Api", "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi", "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi")
    }
}
ksp { arg("room.schemaLocation", "$projectDir/schemas"); arg("room.generateKotlin", "true") }
dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    testImplementation(libs.junit)
}
