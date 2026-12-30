import javax.inject.Inject

plugins {
    alias(libs.plugins.android.library)
}

val ndk = "28.2.13676358"

android {
    namespace = "com.hypergrapher.zweisam.asr"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    ndkVersion = ndk
    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint {
        error += setOf("NewApi", "MissingPermission", "InlinedApi")
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
    }
}

/** Builds TinyASR and the bridge with cargo, one library for each kind of processor. */
@CacheableTask
abstract class CargoBuild : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @get:Internal
    abstract val bridge: DirectoryProperty

    @get:Input
    abstract val abis: ListProperty<String>

    @get:Input
    abstract val ndkVersion: Property<String>

    @get:Internal
    abstract val ndkFolder: DirectoryProperty

    @get:Internal
    abstract val cargoTarget: DirectoryProperty

    @get:OutputDirectory
    abstract val libraries: DirectoryProperty

    @get:Inject
    abstract val exec: ExecOperations

    @get:Inject
    abstract val files: FileSystemOperations

    @TaskAction
    fun build() {
        val clang = ndkFolder.dir("toolchains/llvm/prebuilt/linux-x86_64/bin").get()
        check(clang.asFile.isDirectory) {
            "The NDK is missing. Install it with: sdkmanager \"ndk;${ndkVersion.get()}\""
        }
        files.delete { delete(libraries) }
        for (abi in abis.get()) {
            val target = TARGETS.getValue(abi)
            val name = target.uppercase().replace('-', '_')
            exec.exec {
                workingDir(bridge)
                commandLine("cargo", "build", "--release", "--locked", "--target", target)
                environment("CARGO_TARGET_DIR", cargoTarget.get().asFile.path)
                environment("CARGO_TARGET_${name}_LINKER", clang.file("${target}26-clang").asFile.path)
                // Newer phones have memory pages of 16 KB.
                environment("RUSTFLAGS", "-C link-arg=-Wl,-z,max-page-size=16384")
            }
            files.copy {
                from(cargoTarget.file("$target/release/libzweisam_asr.so"))
                into(libraries.dir(abi))
            }
        }
    }

    private companion object {
        val TARGETS = mapOf("arm64-v8a" to "aarch64-linux-android", "x86_64" to "x86_64-linux-android")
    }
}

androidComponents {
    val sdk = sdkComponents.sdkDirectory
    onVariants { variant ->
        // Phones are arm64. x86_64 is only for the emulator, so a release never has it, unless CI asks for it to try
        // the shrunk app there: -Pzweisam.abis=x86_64
        val asked = providers.gradleProperty("zweisam.abis").map { it.split(',') }
        val usual = if (variant.buildType == "release") listOf("arm64-v8a") else listOf("arm64-v8a", "x86_64")
        val cargo =
            tasks.register<CargoBuild>("cargoBuild" + variant.name.replaceFirstChar { it.uppercase() }) {
                group = "build"
                description = "Builds TinyASR and the bridge for ${variant.name}."
                bridge = layout.projectDirectory.dir("native/bridge")
                sources.from(fileTree("native") { exclude("**/target/**") })
                abis = asked.orElse(usual)
                ndkVersion = ndk
                ndkFolder = sdk.map { it.dir("ndk/$ndk") }
                cargoTarget = layout.buildDirectory.dir("cargo")
            }
        variant.sources.jniLibs?.addGeneratedSourceDirectory(cargo, CargoBuild::libraries)
    }
    beforeVariants(selector().withBuildType("release")) {
        it.hostTests[com.android.build.api.variant.HostTestBuilder.UNIT_TEST_TYPE]?.enable = false
    }
}

dependencies {
    api(libs.kotlinx.coroutines.android)
    api(libs.okhttp)
    implementation(libs.androidx.core)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
}
