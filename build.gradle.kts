plugins {
    kotlin("jvm") version "2.2.0"
    kotlin("plugin.serialization") version "2.2.0"
    id("com.github.johnrengelman.shadow") version "8.1.1"
}

group = "io.unitime"
version = file("src/main/resources/version.properties").readLines().first { it.startsWith("version=") }.substringAfter("=").trim()

repositories {
    mavenCentral()
}

dependencies {
    implementation("com.github.ajalt.clikt:clikt-jvm:5.0.3")
    implementation("com.github.ajalt.mordant:mordant:3.0.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.slf4j:slf4j-api:2.0.16")
    implementation("com.github.javaparser:javaparser-core:3.26.2")
    implementation("org.smali:dexlib2:2.5.2")
    implementation("ch.qos.logback:logback-classic:1.5.12")

    testImplementation(kotlin("test"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.3")
}

tasks.test {
    useJUnitPlatform()
}

kotlin {
    jvmToolchain(17)
}

tasks.shadowJar {
    archiveBaseName.set("unitime")
    manifest { attributes["Main-Class"] = "unitime.MainKt" }
    archiveClassifier.set("")
    archiveVersion.set("")
    mergeServiceFiles()
}
