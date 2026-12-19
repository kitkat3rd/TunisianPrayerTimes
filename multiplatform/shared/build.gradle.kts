import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

plugins {
    kotlin("multiplatform")
    kotlin("plugin.serialization")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.compose")
    kotlin("plugin.compose")
}

// The Compose libraries at the versions the org.jetbrains.compose plugin (multiplatform/build.gradle.kts) brings.
val composeVersion: String = org.jetbrains.compose.ComposeBuildConfig.composeVersion
val composeMaterial3Version: String = org.jetbrains.compose.ComposeBuildConfig.composeMaterial3Version

// Both Android apps compile the same public key into their shared calendar code.
object IslamicDatePublicKey {
    fun decode(pem: String): ByteArray {
        val lines = pem.trim().lines()
        require(lines.size >= 3 && lines.first() == "-----BEGIN PUBLIC KEY-----" &&
            lines.last() == "-----END PUBLIC KEY-----") {
            "Expected an X.509 SubjectPublicKeyInfo PEM containing a public key."
        }
        val bytes = Base64.getDecoder().decode(lines.subList(1, lines.lastIndex).joinToString(""))
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(bytes)) as ECPublicKey
        val p256 = AlgorithmParameters.getInstance("EC").apply {
            init(ECGenParameterSpec("secp256r1"))
        }.getParameterSpec(ECParameterSpec::class.java)
        val curve = key.params
        require(curve.curve == p256.curve && curve.generator == p256.generator &&
            curve.order == p256.order && curve.cofactor == p256.cofactor && key.encoded.contentEquals(bytes)) {
            "The Islamic date verification key must be a P-256 public key in DER format."
        }
        return bytes
    }
}

abstract class GenerateIslamicDateSigningKey : DefaultTask() {
    @get:Input @get:Optional abstract val pem: Property<String>
    @get:OutputDirectory abstract val sources: DirectoryProperty

    @TaskAction fun generate() {
        val der = pem.orNull?.let(IslamicDatePublicKey::decode)
        val expression = der?.joinToString(prefix = "byteArrayOf(", postfix = ")") ?: "null"
        val output = sources.file("com/tunisianprayertimes/IslamicDateSigningKey.kt").get().asFile
        output.parentFile.mkdirs()
        output.writeText("""
            package com.tunisianprayertimes

            internal object IslamicDateSigningKey {
                val publicKeyDer: ByteArray? get() = $expression
            }
        """.trimIndent() + "\n")
    }
}

abstract class VerifyProductionIslamicDateKey : DefaultTask() {
    @get:Input @get:Optional abstract val pem: Property<String>
    @get:Input abstract val fixturePem: Property<String>

    @TaskAction fun verify() {
        val configured = pem.orNull ?: throw GradleException(
            "Signed Android releases require config/islamic-dates-public.pem. " +
                "Use -PunsignedRelease=true for an unsigned rehearsal."
        )
        check(!IslamicDatePublicKey.decode(configured).contentEquals(IslamicDatePublicKey.decode(fixturePem.get()))) {
            "The test fixture key cannot be used for a signed Android release."
        }
    }
}

val ownerSigningPem = providers.fileContents(rootProject.layout.projectDirectory.file("../config/islamic-dates-public.pem")).asText
val rehearsalPemPath = providers.gradleProperty("islamicDateRehearsalPublicKey")
val dateSigningPem = if (rehearsalPemPath.isPresent) {
    require(providers.gradleProperty("unsignedRelease").orNull == "true") {
        "An Islamic date rehearsal key requires -PunsignedRelease=true."
    }
    val file = rootProject.file(rehearsalPemPath.get())
    providers.fileContents(layout.file(provider { file })).asText.orElse(providers.provider<String> {
        throw GradleException("Missing Islamic date rehearsal public key: $file")
    })
} else ownerSigningPem
val generateDateSigningKey = tasks.register<GenerateIslamicDateSigningKey>("generateIslamicDateSigningKey") {
    pem.set(dateSigningPem)
    sources.set(layout.buildDirectory.dir("generated/islamicDateSigningKey"))
}
tasks.register<VerifyProductionIslamicDateKey>("verifyProductionIslamicDateKey") {
    pem.set(ownerSigningPem)
    fixturePem.set(providers.fileContents(rootProject.layout.projectDirectory.file("../test-data/islamic-calendar/test-verification-key.pem")).asText)
}

kotlin {
    jvm("java")

    android {
        namespace = "com.tunisianprayertimes.shared"
        compileSdk = 36
        minSdk = 26

        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    sourceSets {
        val commonMain by getting {
            kotlin.srcDir(generateDateSigningKey.flatMap { it.sources })
            dependencies {
                implementation("org.jetbrains.compose.runtime:runtime:$composeVersion")
                implementation("org.jetbrains.compose.foundation:foundation:$composeVersion")
                implementation("org.jetbrains.compose.material3:material3:$composeMaterial3Version")
                implementation("org.jetbrains.compose.ui:ui:$composeVersion")
                implementation("org.jetbrains.compose.components:components-resources:$composeVersion")
                implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
            }
        }

        val javaMain by getting {
            dependencies {
                implementation("org.jetbrains.compose.desktop:desktop:$composeVersion")
            }
        }

        val commonTest by getting {
            dependencies {
                implementation(kotlin("test"))
            }
        }

        val javaTest by getting {
            // The Python publisher and app parser verify the same correction payload.
            resources.srcDir(rootProject.file("../test-data"))
            // The prayer-formula inputs the Android app bundles.
            resources.srcDir(rootProject.file("../data/prayer-formula"))
            dependencies {
                implementation(kotlin("test"))
            }
        }

        androidMain {
            dependencies {
                implementation("androidx.core:core-ktx:1.16.0")
            }
        }
    }
}

// The prayer-formula golden test compares against the meteo.tn tables scraped into test-data/inm-prayer-times/meteo-2026.
// Declared as an input so the test reruns when the tables change.
abstract class DocsCsvArgument : CommandLineArgumentProvider {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val directory: DirectoryProperty

    override fun asArguments() = listOf("-Dtunisianprayertimes.docsCsv=${directory.get().asFile.absolutePath}")
}

tasks.withType<Test>().configureEach {
    jvmArgumentProviders += objects.newInstance<DocsCsvArgument>().apply {
        directory.set(rootProject.layout.projectDirectory.dir("../test-data/inm-prayer-times/meteo-2026"))
    }
}
