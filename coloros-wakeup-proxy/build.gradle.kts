plugins {
    id("com.android.application")
}

fun releaseSecret(propertyName: String, environmentName: String): String? =
    providers.gradleProperty(propertyName)
        .orElse(providers.environmentVariable(environmentName))
        .orNull

val releaseStoreFilePath = releaseSecret("nmcake.releaseStoreFile", "NMCAKE_RELEASE_STORE_FILE")
val releaseStorePassword = releaseSecret("nmcake.releaseStorePassword", "NMCAKE_RELEASE_STORE_PASSWORD")
val releaseKeyAlias = releaseSecret("nmcake.releaseKeyAlias", "NMCAKE_RELEASE_KEY_ALIAS")
val releaseKeyPassword = releaseSecret("nmcake.releaseKeyPassword", "NMCAKE_RELEASE_KEY_PASSWORD")
val hasReleaseSigning = listOf(
    releaseStoreFilePath,
    releaseStorePassword,
    releaseKeyAlias,
    releaseKeyPassword
).all { !it.isNullOrBlank() }

android {
    namespace = "com.suda.yzune.wakeupschedule"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.suda.yzune.wakeupschedule"
        minSdk = 33
        targetSdk = 36
        versionCode = 259
        versionName = "6.0.19"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(requireNotNull(releaseStoreFilePath))
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV2Signing = true
            }
        }
    }

    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}

tasks.configureEach {
    if (name.matches(Regex("(assemble|bundle|package).*Release$"))) {
        doFirst {
            check(hasReleaseSigning) {
                "NMcake release signing is missing. Configure the shared nmcake.release* properties " +
                    "or matching NMCAKE_RELEASE_* environment variables."
            }
        }
    }
}
