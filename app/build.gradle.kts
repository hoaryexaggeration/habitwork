import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
    id("org.jetbrains.kotlin.plugin.serialization")
}

val appVersionName = (project.findProperty("habitwork.versionName") as String?) ?: "1.0.1"
val appVersionCode = (project.findProperty("habitwork.versionCode") as String?)?.toIntOrNull() ?: 2

// Phase 08 API address. Order: Gradle property, environment variable,
// local.properties key (habitwork.api.baseUrl), then emulator default.
// No secret or URL is hard-coded in app source.
fun localApiBaseUrl(): String? {
    val file = rootProject.file("local.properties")
    if (!file.exists()) return null
    val props = Properties()
    file.inputStream().use { props.load(it) }
    return props.getProperty("habitwork.api.baseUrl")?.trim()?.takeIf { it.isNotEmpty() }
}
val apiBaseUrl = (project.findProperty("HABITWORK_API_BASE_URL") as String?)?.trim()?.takeIf { it.isNotEmpty() }
    ?: System.getenv("HABITWORK_API_BASE_URL")?.trim()?.takeIf { it.isNotEmpty() }
    ?: localApiBaseUrl()
    ?: "http://10.0.2.2:8080"

// Release signing comes from local properties or environment variables.
// No keystore or password is committed to the repository.
fun releaseSigningValue(propertyName: String, envName: String): String? =
    (project.findProperty(propertyName) as String?)?.trim()?.takeIf { it.isNotEmpty() }
        ?: System.getenv(envName)?.trim()?.takeIf { it.isNotEmpty() }

val releaseStoreFile = releaseSigningValue("habitwork.release.storeFile", "HABITWORK_RELEASE_STORE_FILE")
val releaseStorePassword = releaseSigningValue("habitwork.release.storePassword", "HABITWORK_RELEASE_STORE_PASSWORD")
val releaseKeyAlias = releaseSigningValue("habitwork.release.keyAlias", "HABITWORK_RELEASE_KEY_ALIAS")
val releaseKeyPassword = releaseSigningValue("habitwork.release.keyPassword", "HABITWORK_RELEASE_KEY_PASSWORD")
val hasReleaseSigning = releaseStoreFile != null && releaseStorePassword != null &&
    releaseKeyAlias != null && releaseKeyPassword != null &&
    rootProject.file(releaseStoreFile).exists()

android {
    namespace = "com.habitwork.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.habitwork.app"
        minSdk = 26
        targetSdk = 34
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
        buildConfigField("String", "API_BASE_URL", "\"${apiBaseUrl.replace("\"", "\\\"")}\"")
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.10"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packagingOptions {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    // Compose libraries. Versions match Compose BOM 2024.06.00, except
    // material-icons-extended which stays on 1.6.1 (API-compatible).
    val composeVersion = "1.6.8"
    val material3Version = "1.2.1"
    implementation("androidx.compose.ui:ui:$composeVersion")
    implementation("androidx.compose.ui:ui-graphics:$composeVersion")
    implementation("androidx.compose.ui:ui-tooling-preview:$composeVersion")
    implementation("androidx.compose.material3:material3:$material3Version")
    implementation("androidx.compose.material:material:$composeVersion")
    implementation("androidx.compose.material:material-icons-extended:1.6.1")
    implementation("androidx.compose.runtime:runtime:$composeVersion")
    implementation("androidx.compose.runtime:runtime-livedata:$composeVersion")
    implementation("androidx.compose.runtime:runtime-rxjava3:$composeVersion")
    implementation("androidx.compose.foundation:foundation:$composeVersion")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.2")
    implementation("androidx.navigation:navigation-compose:2.7.7")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.1")

    // Room with KSP
    val roomVersion = "2.6.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    // Lifecycle & ViewModel
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.2")

    // WorkManager
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    // Coil for image loading
    implementation("io.coil-kt:coil-compose:2.6.0")

    // Activity
    implementation("androidx.activity:activity-ktx:1.9.0")

    // Core KTX
    implementation("androidx.core:core-ktx:1.13.1")

    // Phase 08 remote social layer
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")

    // Test
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("androidx.room:room-testing:$roomVersion")
    testImplementation("org.robolectric:robolectric:4.13")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4:$composeVersion")
    testImplementation("androidx.compose.ui:ui-test-junit4:$composeVersion")
    testImplementation("androidx.test.ext:junit:1.2.1")
    debugImplementation("androidx.compose.ui:ui-tooling:$composeVersion")
    debugImplementation("androidx.compose.ui:ui-test-manifest:$composeVersion")
}