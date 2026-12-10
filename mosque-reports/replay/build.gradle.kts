plugins {
    application
    kotlin("jvm") version "2.2.10"
}

repositories { mavenCentral() }

kotlin {
    jvmToolchain(17)
    sourceSets.main {
        kotlin.srcDir("../../android-app/app/src/main/java/com/tunisianprayertimes/mosque/presence")
        kotlin.include("AdaptiveVisitDetector.kt", "PresenceGeometry.kt", "SelectedWalkReplay.kt")
    }
}

dependencies {
    implementation("org.json:json:20240303")
    testImplementation("junit:junit:4.13.2")
}

application { mainClass.set("com.tunisianprayertimes.mosque.replay.SelectedWalkReplayKt") }
tasks.named<JavaExec>("run") { workingDir(projectDir.resolve("../..")) }
