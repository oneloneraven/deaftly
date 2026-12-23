plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.android.lint)
    alias(libs.plugins.kover)
    `java-test-fixtures`
}

kotlin {
    jvmToolchain(21)
    explicitApi()
    compilerOptions {
        allWarningsAsErrors = true
    }
}

kover {
    currentProject {
        createVariant("tested") { add("jvm") }
        sources { excludedSourceSets.add("testFixtures") }
        instrumentation { disabledForAll = !providers.gradleProperty("coverage").isPresent }
    }
}

dependencies {
    api(libs.kotlinx.coroutines.core)
    implementation(libs.commons.codec)

    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)
}
