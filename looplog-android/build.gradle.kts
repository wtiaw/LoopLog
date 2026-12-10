plugins {
    alias(libs.plugins.agp)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

kotlin {
    jvmToolchain(17)
}

android {
    namespace = "com.wtiaw.looplog"
    compileSdk = 36

    sourceSets {
        getByName("main") {
            assets.srcDirs("src/main/assets", "../uhabits-core/assets/main")
        }
    }

    defaultConfig {
        applicationId = "com.wtiaw.looplog"
        minSdk = 28
        targetSdk = 35
        versionCode = 13
        versionName = "0.1.12"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        getByName("debug") {
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
        create("release") {
            val storeFilePath = System.getenv("LOOPLOG_STORE_FILE")
                ?: findProperty("LOOPLOG_STORE_FILE") as String?
            val storePwd = System.getenv("LOOPLOG_STORE_PASSWORD")
                ?: findProperty("LOOPLOG_STORE_PASSWORD") as String?
            val alias = System.getenv("LOOPLOG_KEY_ALIAS")
                ?: findProperty("LOOPLOG_KEY_ALIAS") as String?
            val keyPwd = System.getenv("LOOPLOG_KEY_PASSWORD")
                ?: findProperty("LOOPLOG_KEY_PASSWORD") as String?
            if (!storeFilePath.isNullOrBlank() && !storePwd.isNullOrBlank() &&
                !alias.isNullOrBlank() && !keyPwd.isNullOrBlank()
            ) {
                storeFile = file(storeFilePath)
                storePassword = storePwd
                keyAlias = alias
                keyPassword = keyPwd
            }
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            val releaseSigning = signingConfigs.getByName("release")
            signingConfig = if (releaseSigning.storeFile != null) {
                releaseSigning
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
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
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    implementation(project(":uhabits-core"))
    implementation(project(":design-system"))
    implementation(project(":workout-core"))

    implementation(libs.core.ktx)
    implementation(libs.activity.compose)
    implementation(libs.navigation.compose)
    implementation(libs.lifecycle.runtime.ktx)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.datastore.preferences)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.health.connect)
    implementation(libs.documentfile)

    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
