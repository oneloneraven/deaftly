import com.oneloneraven.deaftly.devicetests.CopyAppTextTask
import com.oneloneraven.deaftly.devicetests.TestEmulator
import com.oneloneraven.deaftly.devicetests.registerDeviceTestLibraries

plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.androidx.baselineprofile)
}

android {
    namespace = "com.oneloneraven.deaftly.baselineprofile"
    compileSdk = 37

    defaultConfig {
        minSdk = 28
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    targetProjectPath = ":app"

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    testOptions {
        managedDevices {
            localDevices {
                create(TestEmulator.NAME) {
                    device = TestEmulator.DEVICE
                    apiLevel = TestEmulator.API_LEVEL
                    systemImageSource = "aosp"
                    testedAbi = TestEmulator.ABI
                }
            }
        }
    }
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        allWarningsAsErrors = true
    }
}

baselineProfile {
    managedDevices += TestEmulator.NAME
    useConnectedDevices = false
}

// The journeys find controls by the app's own text, so renaming a label can't break them.
val copyAppText =
    tasks.register<CopyAppTextTask>("copyAppText") {
        val appResources = rootProject.layout.projectDirectory.dir("app/src/main/res")
        text.from(fileTree(appResources) { include("values*/strings.xml", "values*/templates.xml") })
    }

androidComponents {
    onVariants { variant ->
        variant.sources.res?.addGeneratedSourceDirectory(copyAppText, CopyAppTextTask::outputDir)
        val loader = variant.artifacts.getBuiltArtifactsLoader()
        variant.instrumentationRunnerArguments.put("targetAppId", variant.testedApks.map { loader.load(it)?.applicationId })
    }
}

dependencies {
    implementation(libs.androidx.test.junit)
    implementation(libs.androidx.test.uiautomator)
    implementation(libs.androidx.benchmark.macro.junit4)
    implementation(libs.junit)
}

val downloadDeviceTestLibraries = registerDeviceTestLibraries("benchmarkRelease")

tasks.named("check") {
    dependsOn(downloadDeviceTestLibraries)
}
