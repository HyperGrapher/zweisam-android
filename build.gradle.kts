plugins {
    base
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.roborazzi) apply false
    alias(libs.plugins.spotless)
}

val ktlintVersion = libs.versions.ktlint.get()

// Part of `./gradlew check`.
spotless {
    kotlin {
        target("app/src/**/*.kt", "asr/src/**/*.kt")
        ktlint(ktlintVersion)
    }
    kotlinGradle {
        target("*.kts", "app/*.kts", "asr/*.kts")
        ktlint(ktlintVersion)
    }
    format("xml") {
        target("app/src/**/*.xml", "asr/src/**/*.xml")
        trimTrailingWhitespace()
        endWithNewline()
    }
}
