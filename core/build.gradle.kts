plugins {
    alias(libs.plugins.android.library)
}

// jniLibs and the BoltFFI bindings are generated (gitignored); fail early with the fix instead of a missing-class error.
if (fileTree("src/main/jniLibs") { include("**/*.so") }.isEmpty) {
    throw GradleException("Core native libs missing: run scripts/build-core.ps1")
}

android {
    namespace = "id.my.rgmtrv.beryllium.core"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        minSdk = 25
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
}

dependencies {
    api(libs.kotlinx.coroutines.android)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
