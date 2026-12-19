# Tunisian Prayer Times shared module

The Android phone and TV apps use this Kotlin Multiplatform module for prayer calculations, calendar data, parsers, and common UI resources.

## Source sets

- `shared/src/commonMain` contains shared models, calculations, parsers, and UI resources.
- `shared/src/androidMain` contains the Android implementations used by both apps.
- `shared/src/javaMain` contains JVM implementations used by the shared test suite.
- `shared/src/commonTest` and `shared/src/javaTest` contain the shared tests.

## Run the shared JVM tests

From this directory, run `./gradlew :shared:javaTest` on macOS or Linux, or `gradlew.bat :shared:javaTest` on Windows. The tests use the reference prayer tables in `test-data/inm-prayer-times/meteo-2026` and the fixtures in `test-data` at the repository root.
