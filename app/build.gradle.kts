plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

val releaseKeystore: String? = System.getenv("WIRD_KEYSTORE_FILE")?.takeIf { it.isNotBlank() }

android {
    namespace = "app.wird"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.wird"
        minSdk = 26
        targetSdk = 35
        versionCode = 32
        versionName = "4.0.0"
    }

    signingConfigs {
        // مفتاح تطوير ثابت (غير سري) حتى تُثبَّت كل نسخة من GitHub Actions فوق السابقة دون فقد البيانات
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
            // التوقيع بالصيغتين القديمة والجديدة: بعض أدوات التثبيت (مثل MIUI) تتعثر بالجديدة وحدها
            enableV1Signing = true
            enableV2Signing = true
        }
        // مفتاح النشر الحقيقي: لا يوجد في المستودع أبدًا. يصل من أسرار GitHub عبر متغيرات البيئة
        // (WIRD_KEYSTORE_FILE وWIRD_KEYSTORE_PASSWORD). من دونها تُبنى نسخة release غير موقّعة للفحص فقط.
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = System.getenv("WIRD_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("WIRD_KEY_ALIAS") ?: "wird"
                keyPassword = System.getenv("WIRD_KEY_PASSWORD") ?: System.getenv("WIRD_KEYSTORE_PASSWORD")
                enableV1Signing = true
                enableV2Signing = true
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (releaseKeystore != null) signingConfig = signingConfigs.getByName("release")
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
        buildConfig = true
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.animation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    implementation(libs.haze)
    implementation(libs.androidx.media)
    implementation(libs.adhan)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}

tasks.withType<Test>().configureEach {
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
