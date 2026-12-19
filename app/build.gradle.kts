import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val versionProps = Properties().apply {
    rootProject.file("version.properties").inputStream().use { load(it) }
}
val appVersionCode = versionProps.getProperty("VERSION_CODE").toInt()
val appVersionName = providers.gradleProperty("appVersionName")
    .orElse("${versionProps.getProperty("VERSION_BASE")}.$appVersionCode")
val distributionChannel = providers.gradleProperty("distributionChannel").orElse("unknown")

android {
    namespace = "com.thekami.datamanager"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.thekami.datamanager"
        minSdk = 24
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName.get()
        manifestPlaceholders["distributionChannel"] = distributionChannel.get()
    }

    signingConfigs {
        create("release") {
            val path = System.getenv("KEYSTORE_PATH")
            if (path != null) {
                storeFile = file(path)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    lint {
        // Play supplies additional translations after build; this lane validates the source and RTL conventions.
        if (providers.gradleProperty("localizationValidation").isPresent) {
            checkOnly.addAll(listOf("HardcodedText", "StringFormatInvalid", "StringFormatMatches",
                "RtlEnabled", "RtlHardcoded", "RtlSymmetry"))
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.tv.material)
    implementation(libs.play.app.update)
    testImplementation(libs.junit)
}
