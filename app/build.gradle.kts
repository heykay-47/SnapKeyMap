plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val keystorePath: String? = System.getenv("SIGNING_KEYSTORE_PATH")

android {
    namespace = "com.heykay.snapkeymap"
    compileSdk = 36
    buildToolsVersion = "35.0.0"

    defaultConfig {
        applicationId = "com.heykay.snapkeymap"
        minSdk = 29
        targetSdk = 36
        // F-Droid reads both as literals from this file.
        versionCode = 10400
        versionName = "1.4.0"
    }

    // F-Droid can't inspect the dependency list that Google encrypts into the signing block.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storeType = "pkcs12"
                storePassword = System.getenv("SIGNING_STORE_PASSWORD")
                keyAlias = System.getenv("SIGNING_KEY_ALIAS")
                keyPassword = System.getenv("SIGNING_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            val releaseSigning = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            signingConfig = releaseSigning
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    jvmToolchain(17)
}

// Releases up to v1.0.14 used the CI run number (at most 67), so this scheme always installs over them.
android.defaultConfig.let { config ->
    val version = Regex("""(0|[1-9][0-9]*)\.(0|[1-9][0-9]?)\.(0|[1-9][0-9]?)""").matchEntire(config.versionName!!)
    checkNotNull(version) {
        "versionName ${config.versionName} must be major.minor.patch without leading zeros, with minor and patch below 100"
    }
    val (major, minor, patch) = version.destructured.toList().map(String::toInt)
    val expected = major * 10000 + minor * 100 + patch
    check(config.versionCode == expected) {
        "versionCode for ${config.versionName} must be $expected, not ${config.versionCode}"
    }
}

// Unit tests read the text from this file, and Gradle can't see that on its own.
tasks.withType<Test>().configureEach {
    inputs.file("src/main/res/values/strings.xml").withPathSensitivity(PathSensitivity.RELATIVE)
}

abstract class WhatsNewAsset : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val changelog: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun copy() {
        val dir = outputDir.get().asFile
        dir.deleteRecursively()
        dir.mkdirs()
        changelog.files.filter { it.isFile }.forEach { it.copyTo(dir.resolve("whats_new.txt")) }
    }
}

// A version without a changelog builds fine and shows no What's new.
androidComponents.onVariants { variant ->
    val task = tasks.register<WhatsNewAsset>("${variant.name}WhatsNewAsset") {
        changelog.from(rootProject.file("fastlane/metadata/android/en-US/changelogs/${android.defaultConfig.versionCode}.txt"))
    }
    variant.sources.assets?.addGeneratedSourceDirectory(task, WhatsNewAsset::outputDir)
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
    implementation("org.lsposed.hiddenapibypass:hiddenapibypass:6.2")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20260814")
}
