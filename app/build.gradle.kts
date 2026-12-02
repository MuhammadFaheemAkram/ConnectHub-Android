plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.serialization)
}

// Step 8B: Firebase reads app/google-services.json (NOT committed: copy it from
// the Firebase console, project connecthub-ecaf1). Without the file the plugin
// is skipped, the app still builds and runs, and push stays off (PushRegistrar
// checks that Firebase is configured). So CI and other machines build too.
if (file("google-services.json").exists()) {
    apply(plugin = libs.plugins.google.services.get().pluginId)
}

android {
    namespace = "co.bitfuse.connecthub"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "co.bitfuse.connecthub"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Step 8A: the ConnectHub API (the FastAPI project, port 8006).
        // 10.0.2.2 is how the Android emulator reaches the Mac's localhost.
        // For a physical phone: ./gradlew installDebug -PconnecthubApiBaseUrl=http://192.168.x.x:8006/api/v1/
        // (or `adb reverse tcp:8006 tcp:8006` and http://localhost:8006/api/v1/).
        val apiBaseUrl = providers.gradleProperty("connecthubApiBaseUrl")
            .getOrElse("http://10.0.2.2:8006/api/v1/")
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
        // Step 8A: java.time (Instant, for the API's ISO-8601 dates) needs API 26;
        // minSdk is 24. Desugaring adds it to older devices at build time.
        isCoreLibraryDesugaringEnabled = true
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// Step 8A: Room writes each schema version to app/schemas/ (committed): the
// migration copies its CREATE statements from there, and MigrationTest reads them.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}
android.sourceSets.getByName("androidTest").assets.srcDir("$projectDir/schemas")

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.room.runtime)
    implementation(libs.coil.compose)
    implementation(libs.hilt.android)
    implementation(libs.kotlinx.coroutines.android)
    // Step 8A: the real API.
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.exifinterface)
    // Step 8B: push, and knowing when the app is in the foreground (socket on/off).
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.socket.io.client) {
        // It brings OkHttp 3 and org.json; the app's OkHttp 4 replaces OkHttp 3
        // (same package, compatible), and Android itself has org.json.
        exclude(group = "org.json", module = "json")
    }
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    ksp(libs.hilt.compiler)
    ksp(libs.androidx.room.compiler)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
