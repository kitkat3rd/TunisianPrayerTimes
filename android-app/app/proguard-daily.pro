# The daily build (app/build.gradle.kts): R8 shrinks and optimizes as for a release, but keeps the names, so that a
# crash's stack trace on the owner's phone reads as the code.
-dontobfuscate
