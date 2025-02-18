plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.goog.videocachepro"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.goog.videocachepro"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions {
        jvmTarget = "1.8"
    }
}

dependencies {

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.2.0")

    val version="2.19.1"

    implementation("com.google.android.exoplayer:exoplayer-core:$version")
    implementation("com.google.android.exoplayer:exoplayer-dash:$version")
    implementation("com.google.android.exoplayer:exoplayer-hls:$version")
    implementation("com.google.android.exoplayer:exoplayer-ui:$version")
    implementation("com.google.android.exoplayer:extension-okhttp:$version")


    implementation(project(":libcache"))
    implementation(project(":libdash"))
    implementation(project(":libhls"))
    implementation(project(":libss"))
    implementation(project(":libokhttp"))

}