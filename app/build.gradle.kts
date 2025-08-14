plugins {
    alias(libs.plugins.androidApplication)
}

android {
    namespace = "com.app.chanuta"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.app.chanuta"
        minSdk = 24
        targetSdk = 34
        versionCode = 5
        versionName = "5.5"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

}

dependencies {

    implementation(libs.appcompat)
    implementation("com.github.delight-im:Android-AdvancedWebView:v3.2.1")
    implementation(libs.swiperefreshlayout.v110)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)
    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
}