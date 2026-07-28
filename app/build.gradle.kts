plugins {
    id("com.android.application")
}

android {
    namespace = "id.co.pln.tiketkantor"
    compileSdk = 36

    defaultConfig {
        applicationId = "id.co.pln.tiketkantor"
        minSdk = 23
        targetSdk = 36
        versionCode = 4
        versionName = "1.0-phase4"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}


dependencies {
    testImplementation("junit:junit:4.13.2")
}
