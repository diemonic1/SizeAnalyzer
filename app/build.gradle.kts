import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// The build number goes up by one every time an APK is built (assemble*/install* tasks), before the build,
// so the APK carries the new one (as Video Player / Lokal_android).
val buildNumberFile = rootProject.file("build-number.json")
val buildNumber: Int = run {
    val current = Regex("\"build\"\\s*:\\s*(\\d+)").find(buildNumberFile.takeIf { it.exists() }?.readText().orEmpty())
        ?.groupValues?.get(1)?.toInt() ?: 0
    val building = gradle.startParameter.taskNames.any { t ->
        val name = t.substringAfterLast(':')
        (name.startsWith("assemble") || name.startsWith("install")) && !name.endsWith("Demo")
    }
    if (!building) return@run current
    (current + 1).also {
        buildNumberFile.writeText("{ \"build\": $it }\n")
        println("[build] build number $it")
    }
}

// Signing key of this computer: keystore.properties (not in git, see keystore.properties.example). Without it — the standard debug key.
val keystore = rootProject.file("keystore.properties").takeIf { it.exists() }
    ?.let { f -> Properties().apply { f.inputStream().use(::load) } }

android {
    // The package of the code only; the app's own name in Android is applicationId.
    namespace = "com.lokal.discat"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.diemonic.discat"
        minSdk = 26
        targetSdk = 36
        versionCode = buildNumber.coerceAtLeast(1)
        versionName = "1.0.$buildNumber"
    }

    signingConfigs {
        if (keystore != null) getByName("debug") {
            storeFile = file(keystore.getProperty("storeFile"))
            storePassword = keystore.getProperty("storePassword")
            keyAlias = keystore.getProperty("keyAlias")
            keyPassword = keystore.getProperty("keyPassword")
        }
    }

    buildTypes {
        // The README screenshots (tools/screenshots): invented data (src/demo), its own package, so it is installed
        // beside the real app and never touches it. Its build does not raise the build number.
        create("demo") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".demo"
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

// app/build/outputs/apk/<build type>/Discat_v1.0.<build>.apk
androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            (output as? com.android.build.api.variant.impl.VariantOutputImpl)?.outputFileName
                ?.set("Discat_v${android.defaultConfig.versionName}.apk")
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.05.01")
    implementation(composeBom)
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    testImplementation("junit:junit:4.13.2")
    // Android's org.json is a stub in JVM unit tests.
    testImplementation("org.json:json:20240303")
}
