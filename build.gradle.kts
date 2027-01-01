plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.roborazzi) apply false
}

println("::warning title=Root evaluated::ok")
gradle.buildFinished {
    val failure = result.failure
    if (failure != null) {
        val messages = generateSequence(failure as Throwable?) { it.cause }
            .mapNotNull { it.message }
            .joinToString(" | ")
            .replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
        println("::error title=Gradle failure::$messages")
    }
}
