import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    id("com.google.devtools.ksp")
    alias(libs.plugins.kotlin.serialization)
}

android {
    // MigrationTestHelper reads the exported schemas as test assets.
    sourceSets.getByName("androidTest").assets.srcDir("$projectDir/schemas")
    namespace = "id.my.rgmtrv.beryllium"
    compileSdk {
        version = release(37) { minorApiLevel = 1 } // Coil 3.7 / Compose 1.13 need 37.1
    }

    defaultConfig {
        applicationId = "id.my.rgmtrv.beryllium"
        minSdk = 25
        targetSdk = 37
        versionCode = (findProperty("versionCode") as String?)?.toInt() ?: 1
        versionName = findProperty("versionName") as String? ?: "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Release signing: env vars (CI) first, then a properties file named in local.properties
    // (`beryllium.signing=<path>`, keys storeFile/storePassword/keyAlias/keyPassword).
    // With neither, release builds come out unsigned.
    val signing: Properties? = run {
        val env = System.getenv()
        if (env["BERYLLIUM_KEYSTORE"] != null) {
            return@run Properties().apply {
                setProperty("storeFile", env["BERYLLIUM_KEYSTORE"])
                setProperty("storePassword", env["BERYLLIUM_STORE_PASSWORD"])
                setProperty("keyAlias", env["BERYLLIUM_KEY_ALIAS"])
                setProperty("keyPassword", env["BERYLLIUM_KEY_PASSWORD"])
            }
        }
        val local = rootProject.file("local.properties").takeIf { it.exists() }
            ?.let { f -> Properties().apply { f.inputStream().use(::load) } }
        val path = local?.getProperty("beryllium.signing") ?: return@run null
        val file = file(path)
        Properties().apply {
            file.inputStream().use(::load)
            // storeFile is relative to the properties file; default is the .jks next to it.
            setProperty("storeFile", file.resolveSibling(getProperty("storeFile") ?: "beryllium-release.jks").path)
        }
    }
    signingConfigs {
        if (signing != null) create("release") {
            storeFile = file(signing.getProperty("storeFile"))
            storePassword = signing.getProperty("storePassword")
            keyAlias = signing.getProperty("keyAlias")
            keyPassword = signing.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            signingConfigs.findByName("release")?.let { signingConfig = it }
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
    }

}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
}

dependencies {
    implementation(libs.androidx.appcompat)
    implementation(project(":core"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)

    coreLibraryDesugaring(libs.desugar.jdk.libs)

    implementation(libs.readium.shared)
    implementation(libs.readium.streamer)
    implementation(libs.readium.navigator.web.common)
    implementation(libs.readium.navigator.web.reflowable)
    implementation(libs.readium.navigator.web.fixedlayout)

    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    androidTestImplementation(composeBom)

    // Material Design 3
    implementation(libs.androidx.compose.material3)

    // Android Studio Preview support
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // UI Tests
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    // Optional - Add window size utils
    implementation(libs.androidx.compose.material3.adaptive)

    // Optional - Integration with activities
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material.icons.core)
    implementation("androidx.compose.material:material-icons-extended")
    // Optional - Integration with ViewModels
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    // Optional - Integration with LiveData
    implementation(libs.androidx.compose.runtime.livedata)
    // Optional - Integration with RxJava
    implementation(libs.androidx.compose.runtime.rxjava2)

    implementation(libs.room.runtime)

    // If this project uses any Kotlin source, use Kotlin Symbol Processing (KSP)
    // See Add the KSP plugin to your project
    ksp(libs.room.compiler)

    // optional - Kotlin Extensions and Coroutines support for Room
    implementation(libs.room.ktx)
// optional - RxJava2 support for Room
    implementation(libs.room.rxjava2)
// optional - RxJava3 support for Room
    implementation(libs.room.rxjava3)
// optional - Guava support for Room, including Optional and ListenableFuture
    implementation(libs.room.guava)
// optional - Test helpers
    testImplementation(libs.room.testing)
    androidTestImplementation(libs.room.testing) // MigrationTestHelper
// optional - Paging 3 Integration
    implementation(libs.room.paging)

    implementation(libs.kotlinx.serialization.json)

    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.work.runtime)
    implementation(libs.coil.compose)
}
// Room writes each schema version here (committed), so later versions can ship real migrations.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}
