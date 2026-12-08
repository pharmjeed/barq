plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Release signing comes ONLY from environment variables (GitHub Actions secrets); nothing is committed.
val signingStore = System.getenv("ANDROID_KEYSTORE_FILE")
val hasSigning = !signingStore.isNullOrBlank() && file(signingStore).exists()

// The CI screenshot routes (spec §9: barq://open?route=…&demo=1) are compiled in ONLY for the CI screenshot build
// (`gradle assembleDebug -PbarqCiRoutes=true`). Any other build, including the published APK, ignores such links,
// so a link can never open the parent area (past the gate) or switch to the demo profile.
val barqCiRoutes: Boolean = (findProperty("barqCiRoutes") as? String)?.toBoolean() == true

// The shared repository folder `content/` (../../content from this module) is bundled as-is under the
// assets path `content/` (content/index.json, content/journeys/J01.json, content/characters/barq.png …).
val barqContentSource: File = file("../../content")
val barqAssetsRoot: File = layout.buildDirectory.get().asFile.resolve("generated/barqAssets")
val syncBarqContent = tasks.register<Sync>("syncBarqContent") {
    from(barqContentSource)
    into(File(barqAssetsRoot, "content"))
}

android {
    namespace = "com.pharmjeed.barq"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.pharmjeed.barq"
        minSdk = 26
        targetSdk = 35
        versionCode = (System.getenv("ANDROID_VERSION_CODE") ?: "1").toInt()
        versionName = System.getenv("ANDROID_VERSION_NAME") ?: "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("boolean", "CI_ROUTES", barqCiRoutes.toString())
    }

    signingConfigs {
        if (hasSigning) {
            create("release") {
                storeFile = file(signingStore!!)
                storeType = System.getenv("ANDROID_KEYSTORE_TYPE") ?: "pkcs12"
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasSigning) signingConfig = signingConfigs.getByName("release")
        }
    }

    sourceSets {
        getByName("main") {
            assets.srcDir(barqAssetsRoot)
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures { compose = true; buildConfig = true }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
        warningsAsErrors = false
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

tasks.named("preBuild") { dependsOn(syncBarqContent) }
// Lint tasks also read the generated assets folder; declare the dependency so Gradle never complains.
tasks.matching { it.name.contains("Lint", ignoreCase = true) }.configureEach { dependsOn(syncBarqContent) }

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
}
