import groovy.json.JsonSlurper
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.baselineprofile)
}

// A release passes its version, such as 1.2.0, and the signing key. Without a key the release build is left unsigned.
val patroVersion = providers.gradleProperty("patroVersion").getOrElse("0.1.0")
val keystore = providers.environmentVariable("PATRO_KEYSTORE").orNull

// Where an invited friend lands, and the QR code of that address. Every app reads the same file.
val invite = JsonSlurper().parseText(
    providers.fileContents(layout.projectDirectory.file("../../core/invite.json")).asText.get(),
) as Map<*, *>
val inviteCode = invite["code"] as Map<*, *>

android {
    namespace = "io.github.nepalopensystems.patro"
    // 37.2 is the newest stable platform; Compose needs at least 37.1.
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "io.github.nepalopensystems.patro"
        minSdk = 26
        targetSdk = 37
        versionName = patroVersion
        // 1.2.3 is 10203, so a newer version always has a higher code.
        versionCode = patroVersion.split(".").fold(0) { code, part -> code * 100 + part.toInt() }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "INVITE_LINK", "\"${invite["link"]}\"")
        buildConfigField("int", "INVITE_CODE_SIZE", "${inviteCode["size"]}")
        buildConfigField("String", "INVITE_CODE_PATH", "\"${inviteCode["path"]}\"")
    }

    signingConfigs {
        if (keystore != null) {
            create("release") {
                storeFile = file(keystore)
                storePassword = providers.environmentVariable("PATRO_KEYSTORE_PASSWORD").get()
                keyAlias = "patro"
                keyPassword = storePassword
            }
        }
    }

    buildTypes {
        debug {
            val emulators = providers.gradleProperty("firebaseEmulators").getOrElse("")
            buildConfigField("String", "FIREBASE_EMULATORS", "\"$emulators\"")
        }
        release {
            buildConfigField("String", "FIREBASE_EMULATORS", "\"\"")
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    // The fonts every platform shares.
    sourceSets.named("main") { res.directories.add("../../fonts/res") }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        warningsAsErrors = true
        abortOnError = true
        checkDependencies = true
    }

    testOptions {
        unitTests.all { it.useJUnitPlatform() }
        managedDevices.localDevices.create("pixel") {
            device = "Pixel 9"
            apiLevel = 37
            systemImageSource = "aosp-atd"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_21
        allWarningsAsErrors = true
    }
}

baselineProfile {
    // Merges the startup profile so that R8 lays out startup classes first in the dex files.
    dexLayoutOptimization = true
}

dependencies {
    implementation(project(":calendar"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.tooling.preview)
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    implementation(libs.splashscreen)
    implementation(libs.serialization.json)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.datastore)
    implementation(libs.coroutines.android)
    implementation(libs.coroutines.play.services)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.credentials)
    implementation(libs.credentials.play.services)
    implementation(libs.googleid)
    implementation(libs.play.review)
    implementation(libs.exifinterface)
    implementation(libs.profileinstaller)
    debugImplementation(libs.compose.tooling)
    baselineProfile(project(":baselineprofile"))

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.launcher)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test)
    androidTestImplementation(libs.test.ext.junit)
    androidTestImplementation(libs.test.runner)
}
