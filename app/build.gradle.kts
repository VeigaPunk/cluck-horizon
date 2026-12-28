import java.util.Properties

plugins {
    id("com.android.application")
}

// Release signing is read from keystore.properties (never committed) or from
// environment variables. Without either, release builds fall back to debug signing.
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun signingValue(key: String, env: String): String? =
    keystoreProps.getProperty(key) ?: System.getenv(env)

android {
    namespace = "com.ds4cc.cluckhorizon"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ds4cc.cluckhorizon"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
    }

    signingConfigs {
        create("release") {
            val store = signingValue("storeFile", "CLUCK_STORE_FILE")
            if (store != null) {
                storeFile = rootProject.file(store)
                storePassword = signingValue("storePassword", "CLUCK_STORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "CLUCK_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "CLUCK_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            val release = signingConfigs.getByName("release")
            signingConfig = if (release.storeFile != null) release else signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { test ->
                test.maxHeapSize = "2g"
                // Robolectric downloads its Android runtime jars from here.
                test.systemProperty(
                    "robolectric.dependency.repo.url",
                    System.getenv("ROBOLECTRIC_REPO") ?: "https://repo1.maven.org/maven2"
                )
                test.systemProperty("cluck.shots", System.getProperty("cluck.shots") ?: "")
            }
        }
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16")
}
