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
        name.startsWith("assemble") || name.startsWith("install")
    }
    if (!building) return@run current
    (current + 1).also {
        buildNumberFile.writeText("{ \"build\": $it }\n")
        println("[build] build number $it")
    }
}

android {
    namespace = "com.lokal.size"
    // Must match what is installed in Unity's SDK, nothing gets downloaded
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.lokal.size"
        minSdk = 26
        targetSdk = 36
        versionCode = buildNumber.coerceAtLeast(1)
        versionName = "1.0.$buildNumber"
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

// app/build/outputs/apk/<build type>/SizeAnalyzer_v1.0.<build>.apk
androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            (output as? com.android.build.api.variant.impl.VariantOutputImpl)?.outputFileName
                ?.set("SizeAnalyzer_v${android.defaultConfig.versionName}.apk")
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
