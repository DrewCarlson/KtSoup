import de.undercouch.gradle.tasks.download.Download
import org.gradle.internal.os.OperatingSystem

plugins {
    kotlin("multiplatform")
    id("de.undercouch.download")
    alias(libs.plugins.mavenPublish)
}

val lexborSourcePath = rootProject.file("lexbor/source/lexbor").absolutePath
val lexborBinPath = rootProject.file("lexbor-bin/${libs.versions.lexbor.get()}")

fun lexborSourceFiles(folder: String): List<File> =
    rootProject.file("${lexborSourcePath}/${folder}")
        .listFiles()
        .orEmpty()
        .toList()

// NOTE: The res.h files are internal tables that only compile after certain other headers.
// Sorting is required because the order of listFiles() is different on each system.
fun List<File>.filterHeaders(): List<File> =
    filter { it.name.endsWith(".h") && !it.name.endsWith("res.h") }.sorted()

kotlin {
    @OptIn(org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation::class)
    abiValidation()
    jvmToolchain(17)
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }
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
    configure(
        listOfNotNull(
            if (!currentOs.isLinux) mingwX64() else null,
            if (!currentOs.isWindows) linuxX64() else null,
            if (!currentOs.isWindows) linuxArm64() else null,
            if (currentOs.isMacOsX) macosArm64() else null,
            if (currentOs.isMacOsX) iosSimulatorArm64() else null,
            if (currentOs.isMacOsX) iosArm64() else null,
            if (currentOs.isMacOsX) iosX64() else null,
        )
    ) {
        compilerOptions.optIn.add("kotlinx.cinterop.ExperimentalForeignApi")
        compilations.getByName("main") {
            val nativeTargetName = konanTarget.name
            val staticLibPath = lexborBinPath.resolve(nativeTargetName)
            cinterops.create("lexbor").apply {
                packageName("lexbor")
                includeDirs("$lexborSourcePath/..")
                headers(lexborSourceFiles("core").filterHeaders())
                headers(lexborSourceFiles("css").filterHeaders())
                headers(lexborSourceFiles("dom").filterHeaders())
                headers(lexborSourceFiles("encoding").filterHeaders())
                headers(lexborSourceFiles("html").filterHeaders())
                headers(lexborSourceFiles("ns").filterHeaders())
                headers(lexborSourceFiles("ports").filterHeaders())
                headers(lexborSourceFiles("punycode").filterHeaders())
                headers(lexborSourceFiles("selectors").filterHeaders())
                headers(lexborSourceFiles("tag").filterHeaders())
                //headers(lexborSourceFiles("unicode").filterHeaders())
                headers(lexborSourceFiles("utils").filterHeaders())
                // NOTE: Under normal conditions, lexbor compiles with __declspec(dllimport)
                // for static win32 builds.  These compilerOpts disable this behavior for
                // correct static linking on windows.
                compilerOpts("-DLEXBOR_BUILDING", "-DLEXBOR_STATIC")
                extraOpts(
                    "-libraryPath", staticLibPath.absolutePath,
                    "-staticLibrary", "liblexbor_static.a",
                    "-compiler-options", "-std=c99"
                )
                val downloadTaskName = "downloadLiblexbor${nativeTargetName}"
                val extractTaskName = "extractLiblexbor${nativeTargetName}"
                val downloadTask = tasks.register<Download>(downloadTaskName) {
                    enabled = !staticLibPath.exists()
                    src("https://github.com/DrewCarlson/KtSoup/releases/download/lexbor-v${libs.versions.lexbor.get()}/${nativeTargetName}.zip")
                    dest(layout.buildDirectory.file("lexbor-${libs.versions.lexbor.get()}/${nativeTargetName}.zip"))
                }
                val extractTask = tasks.register<Copy>(extractTaskName) {
                    enabled = !staticLibPath.exists()
                    dependsOn(downloadTask.get())
                    from(zipTree(downloadTask.get().dest))
                    into(lexborBinPath)
                }
                tasks.getByName(interopProcessingTaskName).dependsOn(extractTask)
            }
        }
    }

    sourceSets {
        all {
            explicitApi()
            languageSettings {
                optIn("kotlin.ExperimentalStdlibApi")
            }
        }
        commonMain {
            dependencies {
                implementation(libs.coroutines.core)
            }
        }
        commonTest {
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.coroutines.test)
            }
        }
        jvmMain {
            dependencies {
                implementation(libs.jsoup)
            }
        }
        jvmTest {
            dependencies {
                implementation(kotlin("test-junit"))
            }
        }
        jsMain {
            dependencies {
                npm("node-html-parser", "9.0.23")
            }
        }
    }
}
