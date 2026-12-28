import org.gradle.internal.os.OperatingSystem

plugins {
    kotlin("multiplatform")
    alias(libs.plugins.mavenPublish)
}

kotlin {
    @OptIn(org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation::class)
    abiValidation()
    jvmToolchain(17)
    jvm()
    js {
        browser {
            testTask {
                useKarma {
                    useFirefoxHeadless()
                }
            }
        }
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


    sourceSets {
        all { explicitApi() }
        commonMain {
            dependencies {
                implementation(project(":ktsoup-core"))
                implementation(libs.ktor.client.core)
                implementation(libs.atomicfu)
                implementation(libs.coroutines.core)
            }
        }
        commonTest {
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.coroutines.test)
            }
        }
        jvmTest {
            dependencies {
                implementation(kotlin("test-junit"))
                implementation(libs.ktor.client.cio)
                implementation(libs.ktor.client.okhttp)
                implementation(libs.ktor.client.mock)
            }
        }
    }
}
