plugins {
    `java-gradle-plugin`
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    // Provided at runtime by the builds that apply the plugin.
    compileOnly("com.android.tools.build:gradle-api:9.1.0")
    compileOnly("org.jetbrains.kotlin:kotlin-stdlib:2.2.10")
    // JSON for the sector list; Gradle runs with its own Groovy.
    compileOnly(localGroovy())
}

gradlePlugin {
    plugins {
        create("bundledData") {
            id = "tunisianprayertimes.bundled-data"
            implementationClass = "com.tunisianprayertimes.buildlogic.BundledDataPlugin"
        }
        create("sectorList") {
            id = "tunisianprayertimes.sector-list"
            implementationClass = "com.tunisianprayertimes.buildlogic.SectorListPlugin"
        }
        create("quranAssets") {
            id = "tunisianprayertimes.quran-assets"
            implementationClass = "com.tunisianprayertimes.buildlogic.QuranAssetsPlugin"
        }
        create("quranAssetPack") {
            id = "tunisianprayertimes.quran-asset-pack"
            implementationClass = "com.tunisianprayertimes.buildlogic.QuranAssetPackPlugin"
        }
    }
}
