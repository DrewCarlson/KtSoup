import org.gradle.internal.os.OperatingSystem

plugins {
    kotlin("multiplatform")
    alias(libs.plugins.mavenPublish)
}

val testGenSrcPath = "build/ktgen/config"
val installTestConfig = tasks.register("installTestConfig") {
    val configFile = layout.projectDirectory.file("${testGenSrcPath}/config.kt").asFile
    val resourcePath = file("src/commonTest/resources").absolutePath + File.separator
    inputs.property("resourcePath", resourcePath)
    outputs.file(configFile)
    doLast {
        configFile.writeText(
            """|package ktsoup
               |
               |const val RESOURCE_BASE_PATH = "${resourcePath.replace("\\", "\\\\")}"
               |""".trimMargin()
        )
    }
}

kotlin {
    @OptIn(org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation::class)
    abiValidation()
    jvmToolchain(17)
    jvm()
    js {
        nodejs()
    }
    val currentOs = OperatingSystem.current()
    if (!currentOs.isLinux) mingwX64()
    if (!currentOs.isWindows) linuxX64()
    if (!currentOs.isWindows) linuxArm64()
    if (currentOs.isMacOsX) macosArm64()
    if (currentOs.isMacOsX) iosSimulatorArm64()
    if (currentOs.isMacOsX) iosArm64()
    if (currentOs.isMacOsX) iosX64()

    targets.forEach { target ->
        target.compilations.findByName("test")?.apply {
            tasks.named(compileKotlinTaskName) {
                dependsOn(installTestConfig)
            }
        }
    }

    sourceSets {
        all { explicitApi() }
        commonMain {
            dependencies {
                implementation(project(":ktsoup-core"))
                implementation(libs.kotlinx.io.core)
            }
        }
        commonTest {
            kotlin.srcDir(testGenSrcPath)
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.coroutines.test)
            }
        }
        jvmTest {
            dependencies {
                implementation(kotlin("test-junit"))
            }
        }
    }
}
