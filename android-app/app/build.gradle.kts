import org.gradle.api.GradleException
import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.dsl.ApplicationExtension
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties
import java.net.URI
import java.security.MessageDigest
import java.security.DigestInputStream
import java.io.OutputStream

val unsignedRelease = providers.gradleProperty("unsignedRelease")
    .map { it.toBooleanStrict() }
    .getOrElse(false)
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (!unsignedRelease && keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use(::load)
    }
}

val isReleaseTask = gradle.startParameter.taskNames.any { it.contains("Release", ignoreCase = true) }

fun requireKeystoreProperty(name: String): String {
    return keystoreProperties.getProperty(name)
        ?: throw GradleException("Missing '$name' in ${keystorePropertiesFile.name}.")
}

if (isReleaseTask && !unsignedRelease && !keystorePropertiesFile.exists()) {
    throw GradleException("Missing ${keystorePropertiesFile.path}. Create it before running release builds.")
}

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    // Bundles data/prayer-formula and data/official-islamic-dates as assets.
    id("tunisianprayertimes.bundled-data")
    // Google Play delivers the mushaf's pages (the vector book), selected recitations and the five tafsir books on demand.
    id("tunisianprayertimes.quran-assets")
}

// The Release workflow versions each release (-PappVersionCode, -PappVersionName); a local build keeps these.
val appVersionCode = providers.gradleProperty("appVersionCode").map(String::toInt).getOrElse(157)
val appVersionName = providers.gradleProperty("appVersionName").getOrElse("2.146")

// A release is production unless the Play beta artifact was explicitly requested.
val mosqueBeta = providers.gradleProperty("mosquePlayBeta").map(String::toBooleanStrict).orElse(false)
val reportOrigin = providers.gradleProperty("mosqueReportsOrigin").orElse("https://mosque-silencing-reports.pages.dev").get().trimEnd('/')
val devReportOrigin = if (providers.gradleProperty("mosqueDevLocal").orNull == "true") "http://127.0.0.1:8788" else reportOrigin
run {
    val uri = URI.create(reportOrigin)
    require(uri.scheme == "https" && uri.host != null && uri.rawUserInfo == null &&
        uri.rawPath.isEmpty() && uri.rawQuery == null && uri.rawFragment == null) { "mosqueReportsOrigin must be an HTTPS origin" }
}
// The mosque review records. The catalogue version is a hash of their bytes; the report review tools
// hash the same ordered set. The first release has the Tunisian catalogue only.
val mosqueCatalogues = listOf("tunisia-mosques.geojson")
    .map { layout.projectDirectory.file("src/main/assets/mosques/$it").asFile }
val catalogueDigest = MessageDigest.getInstance("SHA-256").let { digest ->
    mosqueCatalogues.forEach { catalogue ->
        catalogue.inputStream().use { input ->
            DigestInputStream(input, digest).use { it.transferTo(OutputStream.nullOutputStream()) }
        }
    }
    digest.digest().take(8).joinToString("") { "%02x".format(it) }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

configure<ApplicationExtension> {
    namespace = "com.tunisianprayertimes"
    compileSdk = 36


    signingConfigs {
        create("release") {
            if (!unsignedRelease && keystorePropertiesFile.exists()) {
                storeFile = file(requireKeystoreProperty("storeFile"))
                storePassword = requireKeystoreProperty("storePassword")
                keyAlias = requireKeystoreProperty("keyAlias")
                keyPassword = requireKeystoreProperty("keyPassword")
            }
        }
    }

    defaultConfig {
        applicationId = "com.tunisianprayertimes"
        minSdk = 26
        // Only the isolated device-test build overrides this compile-time constant.
        buildConfigField("boolean", "MOSQUE_DEVICE_TEST", "false")
        buildConfigField("String", "MOSQUE_CATALOG_VERSION", "\"" + catalogueDigest + "\"")
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        versionCode = appVersionCode
        versionName = appVersionName
        
        androidResources {
            localeFilters += "ar"
        }
        
        ndk {
            // Target the most common architectures for debug to avoid split issues
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".dev"
            buildConfigField("String", "MOSQUE_REPORT_CHANNEL", "\"dev\"")
            buildConfigField("String", "MOSQUE_REPORT_ORIGIN", "\"" + devReportOrigin + "\"")
        }
        release {
            buildConfigField("String", "MOSQUE_REPORT_CHANNEL", if (mosqueBeta.get()) "\"beta\"" else "\"production\"")
            buildConfigField("String", "MOSQUE_REPORT_ORIGIN", "\"" + reportOrigin + "\"")
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = if (unsignedRelease) null else signingConfigs.getByName("release")
            ndk {
                debugSymbolLevel = "FULL"
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        // The owner's everyday build (13 Dec 2026, D:\MushafVectorBook\app_vector\quran_open_1213\DESIGN.md): as fast as
        // a release (R8, not debuggable, so Android compiles it ahead of time with the baseline profile), installed over
        // the debug build (".dev" and the debug key: the same data) with the debug build's name and report server (src/debug).
        // Profileable for timing; not obfuscated (proguard-daily.pro), so a crash's stack reads as the code.
        create("daily") {
            initWith(getByName("release"))
            applicationIdSuffix = ".dev"
            signingConfig = signingConfigs.getByName("debug")
            isDebuggable = false
            isProfileable = true
            matchingFallbacks += listOf("release")
            buildConfigField("String", "MOSQUE_REPORT_CHANNEL", "\"dev\"")
            buildConfigField("String", "MOSQUE_REPORT_ORIGIN", "\"" + devReportOrigin + "\"")
            proguardFiles("proguard-daily.pro")
        }
    }

    sourceSets {
        getByName("daily") {
            manifest.srcFile("src/debug/AndroidManifest.xml")
            res.directories.add("src/debug/res")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        // MediaPlayer streams recitations that a build bundles directly through AssetFileDescriptor.
        noCompress += "mp3"
        // The package leaves out the mosque review records. The app reads the small file that
        // prepareMosqueIndex writes from the Tunisian record. The Algerian catalogue is not in the first
        // release. Both files stay in the assets folder, where the review tools read them. The same goes for
        // neighborhoods.json: the app reads the lean copy that prepareNeighborhoodCatalog writes from it. A
        // pattern set here replaces the default list, so the default entries come first.
        ignoreAssetsPattern = "!.svn:!.git:!.ds_store:!*.scc:.*:<dir>_*:!CVS:!thumbs.db:!picasa.ini:!*~" +
            ":!algeria-mosques.geojsonl:!tunisia-mosques.geojson:!neighborhoods.json"
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            // Prayer times are instants in the place's zone (plan 6.6); the tests read Tunisian times as the
            // phone's clock, so the phone is in Tunisia unless a test sets another zone (CI runs in UTC).
            // One Robolectric sandbox per SDK level (26 to 35) outgrows Gradle's default 512 MB: the suite stopped
            // with an OutOfMemoryError before its last classes, already at 03647f2fc.
            // Three JVMs run the test classes side by side (fewer on a machine with fewer cores): CI's runner has
            // four cores and 16 GB, and each JVM takes up to the heap below.
            all {
                it.systemProperty("user.timezone", "Africa/Tunis")
                it.maxHeapSize = "2g"
                it.maxParallelForks = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(1, 3)
            }
        }
    }
}

abstract class GenerateOfflineAssets : Exec() {
    @get:OutputDirectory
    abstract val assetsDirectory: DirectoryProperty
}

/**
 * The app's copy of the neighborhoods record: the same data without the review tools' provenance ("sources", about
 * 2.6 MB the app never reads) and without whitespace. The record itself stays as the locality tools write it.
 */
abstract class LeanNeighborhoodCatalog : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val record: RegularFileProperty

    @get:OutputDirectory
    abstract val assetsDirectory: DirectoryProperty

    @TaskAction
    fun write() {
        @Suppress("UNCHECKED_CAST")
        val catalog = groovy.json.JsonSlurper().parse(record.get().asFile, "UTF-8") as MutableMap<String, Any?>
        requireNotNull(catalog.remove("sources")) { "neighborhoods.json has no \"sources\" to leave out" }
        val text = groovy.json.JsonGenerator.Options().disableUnicodeEscaping().build().toJson(catalog)
        val directory = assetsDirectory.get().asFile
        directory.deleteRecursively()
        directory.mkdirs()
        directory.resolve("neighborhoods-app.json").writeText(text + "\n", Charsets.UTF_8)
    }
}

// Every base contains the same public catalog. Play supplies on-demand asset packs; the APK uses the CDN.
val tafsirRepo = rootProject.projectDir.parentFile
val tafsirTool = tafsirRepo.resolve("scripts/quran_tafsir/packaging.py")
val tafsirStage = tafsirRepo.resolve("scripts/quran-data/tafsir-stage.json")
val tafsirCatalog = tafsirRepo.resolve("scripts/quran-data/tafsir-catalog.json")
val quranPackCatalog = layout.projectDirectory.file("src/main/assets/quran/packs.json")
val tafsirPython = providers.gradleProperty("tafsirPython")
    .orElse(if (System.getProperty("os.name").startsWith("Windows")) "python" else "python3")

val prepareTafsirCatalog = tasks.register<GenerateOfflineAssets>("prepareTafsirCatalog") {
    assetsDirectory.set(layout.buildDirectory.dir("generated/tafsirCatalog/assets"))
    inputs.files(tafsirTool, tafsirStage, tafsirCatalog, quranPackCatalog)
    commandLine(tafsirPython.get(), tafsirTool, "--stage", tafsirStage, "prepare",
        "--catalog", tafsirCatalog, "--packs", quranPackCatalog.asFile, "--output", assetsDirectory.get().asFile)
}

val prepareMosqueIndex = tasks.register<GenerateOfflineAssets>("prepareMosqueIndex") {
    // The app reads only this generated file: the names and the outline of every approved mosque.
    val generator = tafsirRepo.resolve("scripts/mosques/build_detection_index.py")
    val arabicNames = tafsirRepo.resolve("scripts/mosques/arabic-names.tsv")
    assetsDirectory.set(layout.buildDirectory.dir("generated/mosqueIndex/assets"))
    inputs.files(generator, arabicNames, mosqueCatalogues)
    // A file that an earlier layout wrote here must not stay in the package.
    val output = assetsDirectory
    doFirst { output.get().asFile.deleteRecursively() }
    commandLine(tafsirPython.get(), generator, "--names", arabicNames, *mosqueCatalogues.toTypedArray(),
        assetsDirectory.file("mosques/catalogue.bin").get().asFile)
}

val prepareNeighborhoodCatalog = tasks.register<LeanNeighborhoodCatalog>("prepareNeighborhoodCatalog") {
    record.set(layout.projectDirectory.file("src/main/assets/neighborhoods.json"))
    assetsDirectory.set(layout.buildDirectory.dir("generated/neighborhoodCatalog/assets"))
}

androidComponents.onVariants { variant ->
    variant.sources.assets?.addGeneratedSourceDirectory(prepareTafsirCatalog, GenerateOfflineAssets::assetsDirectory)
    variant.sources.assets?.addGeneratedSourceDirectory(prepareMosqueIndex, GenerateOfflineAssets::assetsDirectory)
    variant.sources.assets?.addGeneratedSourceDirectory(prepareNeighborhoodCatalog, LeanNeighborhoodCatalog::assetsDirectory)
    val label = variant.name.replaceFirstChar { it.uppercaseChar() }
    val apk = variant.artifacts.get(SingleArtifact.APK)
    val bundle = variant.artifacts.get(SingleArtifact.BUNDLE)
    val checkApk = tasks.register<Exec>("verify${label}TafsirApk") {
        inputs.files(apk, tafsirTool, tafsirStage, quranPackCatalog)
        commandLine(tafsirPython.get(), tafsirTool, "--stage", tafsirStage, "verify", "--packs", quranPackCatalog.asFile, apk.get().asFile)
    }
    val checkBundle = tasks.register<Exec>("verify${label}TafsirBundle") {
        inputs.files(bundle, tafsirTool, tafsirStage, quranPackCatalog)
        commandLine(tafsirPython.get(), tafsirTool, "--stage", tafsirStage, "verify", "--packs", quranPackCatalog.asFile, bundle.get().asFile)
    }
    tasks.matching { it.name == "assemble${label}" || it.name == "package${label}" }.configureEach { finalizedBy(checkApk) }
    tasks.matching { it.name == "bundle${label}" }.configureEach { finalizedBy(checkBundle) }
}

dependencies {
    implementation("com.tunisianprayertimes:shared")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.appcompat:appcompat:1.8.0")
    implementation("androidx.media:media:1.8.0")
    implementation("com.google.android.material:material:1.14.0")
    implementation("androidx.datastore:datastore-preferences:1.1.7")
    implementation("com.google.android.gms:play-services-location:21.4.0")
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    // Quran packs for Play installs; other installs download them from the quran-cdn Worker.
    implementation("com.google.android.play:asset-delivery-ktx:2.3.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    implementation("net.sf.geographiclib:GeographicLib-Java:2.1")
    implementation("org.maplibre.gl:android-sdk:13.8.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // Compose
    implementation(platform("androidx.compose:compose-bom:2025.04.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Unit tests (Robolectric)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("org.json:json:20240303")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    testImplementation("androidx.test:core:1.7.0")
    testImplementation("androidx.test.ext:junit:1.3.0")
    testImplementation("androidx.test:runner:1.7.0")
    testImplementation("androidx.work:work-testing:2.12.0")
    testImplementation(platform("androidx.compose:compose-bom:2025.04.01"))
    testImplementation("androidx.compose.ui:ui-test-junit4")

    // Instrumented tests (Compose)
    androidTestImplementation("androidx.test:core:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test:rules:1.7.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation(platform("androidx.compose:compose-bom:2025.04.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    // The Compose rules take a StandardTestDispatcher. Compose then runs the app's coroutines on the
    // main thread, as the app does; the default dispatcher ran them on the test and IO threads.
    androidTestImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
