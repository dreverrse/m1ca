plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.m1ca.browser"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.m1ca.browser"
        minSdk = 26
        targetSdk = 34
        versionCode = (project.findProperty("vcode") as String?)?.toIntOrNull() ?: 1
        versionName = (project.findProperty("vname") as String?) ?: "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        val envPath = System.getenv("M1CA_KEYSTORE_PATH")
        if (!envPath.isNullOrBlank() && java.io.File(envPath).exists()) {
            create("release") {
                storeFile = java.io.File(envPath)
                storePassword = System.getenv("M1CA_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("M1CA_KEY_ALIAS")
                keyPassword = System.getenv("M1CA_KEY_PASSWORD")
            }
        } else if (!envPath.isNullOrBlank()) {
            project.logger.warn("m1ca: M1CA_KEYSTORE_PATH set but the file does not exist — release will fall back to the debug key")
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // Release signing comes from the environment. The debug fallback keeps
            // local builds working, but an APK signed with the shared debug key can
            // be replaced by anyone who unpacks it — CI must provide the real key.
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            if (signingConfig?.name == "debug") {
                project.logger.warn("m1ca: release is signed with the DEBUG key — not distributable")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.webkit:webkit:1.11.0")

    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}

/**
 * Release signing from the environment:
 *   M1CA_KEYSTORE_PATH, M1CA_KEYSTORE_PASSWORD, M1CA_KEY_ALIAS, M1CA_KEY_PASSWORD
 * Returns null when any of them is missing, so the caller can fall back to debug.
 */
fun releaseSigningConfig(): org.gradle.api.signing.SigningConfig? {
    val path = System.getenv("M1CA_KEYSTORE_PATH") ?: return null
    val storePassword = System.getenv("M1CA_KEYSTORE_PASSWORD") ?: return null
    val alias = System.getenv("M1CA_KEY_ALIAS") ?: return null
    val keyPassword = System.getenv("M1CA_KEY_PASSWORD") ?: return null
    if (path.isBlank() || !java.io.File(path).exists()) {
        logger.warn("m1ca: M1CA_KEYSTORE_PATH set but the file does not exist — falling back to the debug key")
        return null
    }
    val cfg = signingConfigs.create("release")
    cfg.storeFile = java.io.File(path)
    cfg.storePassword = storePassword
    cfg.keyAlias = alias
    cfg.keyPassword = keyPassword
    return cfg
}

/**
 * Fails when the Rust native core is missing. Without it every native call
 * returns null and the app silently runs the Kotlin fallbacks — a build that
 * looks fine and ships without the engine it advertises.
 *
 * Enforced in CI (CI=true) or with -PrequireNative=true; a plain local debug
 * build only warns, so the JVM fallback path stays testable.
 */
tasks.register("verifyNativeLibs") {
    doLast {
        val required = System.getenv("CI") != null || (project.findProperty("requireNative") as String?) == "true"
        val roots = listOf("arm64-v8a", "armeabi-v7a")
        val missing = roots.filter { abi ->
            val f = project.file("src/main/jniLibs/$abi/libm1ca_core.so")
            !f.exists()
        }
        if (missing.isEmpty()) {
            logger.lifecycle("m1ca: native core present for ${roots.joinToString(", ")}")
        } else if (required) {
            throw GradleException(
                "m1ca: libm1ca_core.so missing for ${missing.joinToString(", ")}. " +
                    "Build the Rust core first (cargo build --release --features jni-bridge)."
            )
        } else {
            logger.warn("m1ca: libm1ca_core.so missing for ${missing.joinToString(", ")} — building with the JVM fallback engine")
        }
    }
}

tasks.named("preBuild") { dependsOn("verifyNativeLibs") }
