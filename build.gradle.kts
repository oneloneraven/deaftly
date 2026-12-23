import com.oneloneraven.deaftly.guard.VerifyCommentsTask
import io.gitlab.arturbosch.detekt.getSupportedKotlinVersion

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.lint) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.androidx.baselineprofile) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.roborazzi) apply false
    alias(libs.plugins.spotless)
    alias(libs.plugins.detekt)
    alias(libs.plugins.kover)
}

dependencies {
    kover(project(":app"))
    kover(project(":core"))
}

kover {
    currentProject {
        createVariant("tested") {}
    }
}

val ktlintRules =
    mapOf(
        "ktlint_code_style" to "ktlint_official",
        "ktlint_function_naming_ignore_when_annotated_with" to "Composable",
    )

spotless {
    kotlin {
        target("*/src/**/*.kt")
        ktlint(libs.versions.ktlint.get()).editorConfigOverride(ktlintRules)
    }
    kotlinGradle {
        target("*.gradle.kts", "*/*.gradle.kts")
        ktlint(libs.versions.ktlint.get()).editorConfigOverride(ktlintRules)
    }
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom("config/detekt/detekt.yml")
    source.setFrom(fileTree(".") { include("*/src/**/*.kt") })
}

// detekt 1.23 embeds its own Kotlin compiler, so keep the Kotlin plugin from upgrading it.
configurations.matching { it.name == "detekt" }.configureEach {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.jetbrains.kotlin") {
            useVersion(getSupportedKotlinVersion())
        }
    }
}

val verifyComments =
    tasks.register<VerifyCommentsTask>("verifyComments") {
        group = "verification"
        description = "Fails on a comment longer than one line."
        root.set(layout.projectDirectory)
        sources.from(
            fileTree(".") {
                include("*/src/**/*.kt", "*/src/**/*.cpp", "*/src/**/*.h", "*/src/**/*.xml", "app/src/main/cpp/CMakeLists.txt")
                include("*.kts", "*/*.kts", "*/*.pro", "gradle.properties", "config/**", ".github/**")
                exclude("**/build/**", "**/node_modules/**", ".github/**/*.md", "**/src/test/resources/**")
            },
        )
        report.set(layout.buildDirectory.file("reports/comments/long.txt"))
    }

tasks.named("check") {
    dependsOn("spotlessCheck", "detekt", verifyComments)
}
