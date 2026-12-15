plugins {
    id("com.android.application")
}

android {
    namespace = "id.co.uswahkasir"
    compileSdk = 35

    defaultConfig {
        applicationId = "id.co.uswahkasir"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    signingConfigs {
        create("release") {
            val keystorePath = System.getenv("KEYSTORE_FILE")
            storeFile = if (keystorePath.isNullOrBlank()) null else file(keystorePath)
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = System.getenv("KEY_ALIAS")
            keyPassword = System.getenv("KEY_PASSWORD")
        }
    }

    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")
        }
    }
}
