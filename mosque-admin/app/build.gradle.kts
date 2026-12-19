import java.util.Properties
import org.gradle.api.file.ConfigurableFileCollection

plugins {
    id("com.android.application") version "9.1.0"
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.10"
    // The phone app's sectors (العمادات), to name the mosque's place like the phone app.
    id("tunisianprayertimes.sector-list")
}

val tvCertificate = rootProject.file("../tv-app/release-certificate.sha256").readText().trim()
val testCertificate = providers.gradleProperty("tvTestCertificate").orElse("").get().lowercase()
val localMosqueReports = providers.gradleProperty("mosqueAdminLocalReports").orNull == "true"
val appVersionCode = providers.gradleProperty("appVersionCode").map(String::toInt).getOrElse(1)
val appVersionName = providers.gradleProperty("appVersionName").getOrElse("0.1.0")
val unsignedRelease = providers.gradleProperty("unsignedRelease").map(String::toBooleanStrict).getOrElse(false)
val keystoreFile = rootProject.file("keystore.properties")
val keystore = Properties().apply {
    if (!unsignedRelease && keystoreFile.isFile) keystoreFile.inputStream().use(::load)
}
if (!unsignedRelease && gradle.startParameter.taskNames.any { it.contains("Release", ignoreCase = true) }) {
    check(keystoreFile.isFile) { "Create ${keystoreFile.path} before building a signed Mosque Admin release." }
}
val mosqueReportOrigin = "https://mosque-silencing-reports.pages.dev"
require(tvCertificate.matches(Regex("[a-f0-9]{64}")))
require(testCertificate.isEmpty() || testCertificate.matches(Regex("[a-f0-9]{64}")))

android {
    namespace = "com.tunisianprayertimes.mosqueadmin"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.tunisianprayertimes.mosqueadmin"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "TV_CERTIFICATE", "\"$tvCertificate\"")
        buildConfigField("String", "TV_TEST_CERTIFICATE", "\"\"")
        buildConfigField("String", "MOSQUE_REPORT_ORIGIN", "\"$mosqueReportOrigin\"")
    }
    signingConfigs {
        create("release") {
            if (keystoreFile.isFile && !unsignedRelease) {
                storeFile = rootProject.file(keystore.getProperty("storeFile"))
                storePassword = keystore.getProperty("storePassword")
                keyAlias = keystore.getProperty("keyAlias")
                keyPassword = keystore.getProperty("keyPassword")
            }
        }
    }
    buildTypes {
        debug {
            applicationIdSuffix = ".dev"
            buildConfigField("String", "TV_TEST_CERTIFICATE", "\"$testCertificate\"")
            if (localMosqueReports) buildConfigField("String", "MOSQUE_REPORT_ORIGIN", "\"http://127.0.0.1:8788\"")
        }
        release {
            signingConfig = if (unsignedRelease) null else signingConfigs.getByName("release")
        }
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// Keep the wire types, HTTP server and TV release parser in one place. The standalone
// worshipper app is outside this build.
val tvSources = rootProject.file("../tv-app/app/src")
abstract class CopyCompanionInputs : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val inputsToCopy: ConfigurableFileCollection
    @get:Input
    abstract val subdirectory: Property<String>
    @get:OutputDirectory
    abstract val destination: DirectoryProperty
    @get:Inject
    abstract val files: FileSystemOperations

    @TaskAction
    fun collectFiles() {
        files.sync {
            from(inputsToCopy)
            into(destination.get().asFile.resolve(subdirectory.get()))
        }
    }
}

val copyTvSources by tasks.registering(CopyCompanionInputs::class) {
    inputsToCopy.from(tvSources.resolve("main/java/com/tunisianprayertimes/tv/remote/CompanionProtocol.kt"))
    inputsToCopy.from(tvSources.resolve("main/java/com/tunisianprayertimes/tv/remote/DashboardServer.kt"))
    inputsToCopy.from(tvSources.resolve("github/java/com/tunisianprayertimes/tv/update/GithubReleases.kt"))
    inputsToCopy.from(rootProject.file("../multiplatform/shared/src/commonMain/kotlin/com/tunisianprayertimes/GouvernoratModels.kt"))
    inputsToCopy.from(rootProject.file("../multiplatform/shared/src/commonMain/kotlin/com/tunisianprayertimes/SectorList.kt"))
    destination.set(layout.buildDirectory.dir("generated/tvSources"))
    subdirectory.set("")
}
val copyTvFont by tasks.registering(CopyCompanionInputs::class) {
    inputsToCopy.from(tvSources.resolve("main/res/font/readex_pro.ttf"))
    destination.set(layout.buildDirectory.dir("generated/mosqueResources"))
    subdirectory.set("font")
}

val copyDashboard by tasks.registering(CopyCompanionInputs::class) {
    inputsToCopy.from(tvSources.resolve("main/assets/dashboard"))
    destination.set(layout.buildDirectory.dir("generated/dashboardAssets"))
    subdirectory.set("dashboard")
}

androidComponents.onVariants {
    it.sources.kotlin?.addGeneratedSourceDirectory(copyTvSources, CopyCompanionInputs::destination)
    it.sources.res?.addGeneratedSourceDirectory(copyTvFont, CopyCompanionInputs::destination)
    it.sources.assets?.addGeneratedSourceDirectory(copyDashboard, CopyCompanionInputs::destination)
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.04.01"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("androidx.work:work-runtime-ktx:2.10.1")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.foundation:foundation")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    implementation("androidx.camera:camera-camera2:1.4.2")
    implementation("androidx.camera:camera-lifecycle:1.4.2")
    implementation("androidx.camera:camera-view:1.4.2")
    implementation("com.google.zxing:core:3.5.3")
    implementation("com.google.android.gms:play-services-location:21.3.0")
    implementation("com.github.MuntashirAkon:libadb-android:3.1.1") {
        exclude(group = "org.bouncycastle", module = "bcprov-jdk15to18")
    }
    implementation("org.bouncycastle:bcpkix-jdk18on:1.79")
    implementation("org.conscrypt:conscrypt-android:2.5.3")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
}

