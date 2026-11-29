plugins {
    id("java")
    id("com.gradleup.shadow") version "9.3.0"
}

val serverVersion = "26.2"

java.sourceCompatibility = JavaVersion.VERSION_25

repositories {
    mavenCentral()

    // Paper
    maven("https://repo.papermc.io/repository/maven-public/")

    // Skript (jitpack mirror, matches local Skript dev setup)
    maven("https://jitpack.io")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:$serverVersion.build.+")
    compileOnly("com.github.SkriptLang:Skript:2.16.2")
    // Already on the server's runtime classpath (Paper's own logging backend) - only needed here
    // to silence a specific noisy authlib logger (see LogQuiet).
    compileOnly("org.apache.logging.log4j:log4j-core:2.26.0")

    // jME3/Bullet physics bindings (no jMonkeyEngine engine needed) - the ragdoll solver.
    // Native library is bundled ourselves (src/main/resources/libbulletjme.so) since this
    // artifact ships classes only.
    implementation("com.github.stephengold:Libbulletjme:21.2.1")
}

tasks {
    shadowJar {
        archiveClassifier.set("")
    }
    build {
        dependsOn(shadowJar)
    }
}
