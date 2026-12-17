import java.util.Properties

plugins { id("com.android.application"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose") }

val v = Properties().apply { rootProject.file("version.properties").inputStream().use { load(it) } }
val (major, minor, patch) = listOf("major", "minor", "patch").map { v.getProperty(it).toInt() }

android {
    namespace = "me.anasrizz.youz"
    compileSdk = 36
    defaultConfig {
        applicationId = "me.anasrizz.youz"
        minSdk = 26
        targetSdk = 35
        versionCode = major * 10000 + minor * 100 + patch
        versionName = "$major.$minor.$patch"
        ndk { abiFilters += (findProperty("abi") as String?) ?: "arm64-v8a" }
    }
    signingConfigs { create("release") {
        storeFile = rootProject.file("release.jks")
        storePassword = System.getenv("KEY_PASS")
        keyAlias = "youz"
        keyPassword = System.getenv("KEY_PASS")
    } }
    buildTypes { release { signingConfig = signingConfigs.getByName("release") } }
    buildFeatures { buildConfig = true; compose = true }
    // The default pattern drops folders starting with "_", which removes uBlock Origin's _locales.
    androidResources { ignoreAssetsPattern = "!.svn:!.git:!.ds_store:!*.scc:.*:!CVS:!thumbs.db:!picasa.ini:!*~" }
    lint { checkReleaseBuilds = false }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    packaging { jniLibs.useLegacyPackaging = true }
}

dependencies {
    implementation("org.mozilla.geckoview:geckoview-${findProperty("abi") ?: "arm64-v8a"}:140.0.20250707120347")
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-session:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("io.github.junkfood02.youtubedl-android:library:0.18.1")
    implementation("io.github.junkfood02.youtubedl-android:ffmpeg:0.18.1")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation(platform("androidx.compose:compose-bom:2025.10.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3:1.5.0-alpha13")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.animation:animation")
}
