plugins {
    id(Plugins.ksp)
    id(Plugins.application)
    id(Plugins.hiltAndroid)
    id(Plugins.jetbrainsKotlinAndroid)
    id(Plugins.googleService)
    id(Plugins.crashlytics)
    id(Plugins.composeCompiler)
}

android {
    compileSdk = ConfigurationData.compileSdk
    namespace = ConfigurationData.applicationId

    defaultConfig {
        applicationId = ConfigurationData.applicationId
        minSdk = ConfigurationData.minSdk
        targetSdk = ConfigurationData.targetSdk
        versionCode = ConfigurationData.versionCode
        versionName = ConfigurationData.versionName
        vectorDrawables.useSupportLibrary = ConfigurationData.useSupportLibrary

        compileOptions {
            sourceCompatibility = ConfigurationData.javaVersion
            targetCompatibility = ConfigurationData.javaVersion
        }

        buildFeatures {
            buildConfig = true
        }
    }

    signingConfigs {
        create("release") {
            storeFile = file("../keystore.jks")
            storePassword = System.getenv("RELEASE_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("RELEASE_KEYSTORE_ALIAS")
            keyPassword = System.getenv("RELEASE_KEY_PASSWORD")
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = ConfigurationData.isMinifyEnabled
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    buildFeatures {
        compose = true
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
    lint {
        baseline = File("lint-baseline.xml")
        warningsAsErrors = true
        textReport = true
        textOutput = File("stdout")
        explainIssues = false
    }
}

kotlin {
    jvmToolchain(ConfigurationData.javaVersionInt)
}

tasks.withType<Test> {
    useJUnitPlatform()
}

dependencies {
    implementation(project(":data"))
    implementation(project(":domain"))
    implementation(project(":device"))

    implementation(Libs.Coroutines.kotlinxCoroutinesCore)

    implementation(platform(Libs.AndroidX.Compose.Bom))
    implementation(Libs.AndroidX.Compose.Material3)
    implementation(Libs.AndroidX.Compose.ui)
    implementation(Libs.AndroidX.Compose.uiTooling)


    implementation(Libs.AndroidX.hiltNavigationCompose)
    implementation(Libs.Hilt.hiltAndroid)
    ksp(Libs.Hilt.hiltCompiler)

    implementation(Libs.AndroidX.materialIconExtended)
    implementation(Libs.AndroidX.activityKtx)

    implementation(platform(Libs.Firebase.Bom))
    implementation(Libs.Firebase.analytics)
    implementation(Libs.Firebase.crashlytics)

    testImplementation(Libs.Test.junit5)
    testRuntimeOnly(Libs.Test.junitPlatformLauncher)
    testImplementation(Libs.Test.mockk)
    testImplementation(Libs.Coroutines.kotlinxCoroutinesTest)
    testImplementation(platform(Libs.AndroidX.Compose.Bom))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    // Pinned to the qualified Robolectric/API 36 test setup.
    //noinspection NewerVersionAvailable
    testImplementation("org.robolectric:robolectric:4.16.1")
    // Keep Vintage aligned with the existing Jupiter 5.11.4 engine.
    //noinspection NewerVersionAvailable
    testRuntimeOnly("org.junit.vintage:junit-vintage-engine:5.11.4")

    implementation(Libs.Other.capturable)
}
