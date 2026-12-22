plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.baselineprofile) apply false
    alias(libs.plugins.android.lint) apply false
    alias(libs.plugins.spotless)
}

// One formatter setup for every module. Rule settings live in the .editorconfig at the repository root.
val ktlintVersion = libs.versions.ktlint.get()
val composeRules = "${libs.compose.rules.ktlint.get()}"

// Spotless looks for .editorconfig beside this build by default; ours is one level up.
val editorConfig = rootDir.resolve("../.editorconfig")

// ktlint does not always hand the Compose rules their settings, so they are passed on from the same file.
val composeRuleSettings = providers.fileContents(layout.projectDirectory.file("../.editorconfig")).asText.get()
    .lines()
    .filter { it.startsWith("compose_") || it.startsWith("ktlint_compose_") }
    .associate { it.substringBefore("=").trim() to it.substringAfter("=").trim() }

spotless {
    kotlin {
        target("**/*.kt")
        targetExclude("**/build/**")
        ktlint(ktlintVersion)
            .setEditorConfigPath(editorConfig)
            .editorConfigOverride(composeRuleSettings)
            .customRuleSets(listOf(composeRules))
    }
    kotlinGradle {
        target("**/*.kts")
        targetExclude("**/build/**")
        ktlint(ktlintVersion).setEditorConfigPath(editorConfig)
    }
}
