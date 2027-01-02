import java.net.URI as NetUri
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use(::load)
    }
}

fun readSecret(propertyName: String, envName: String): String {
    val fromLocal = localProperties.getProperty(propertyName)?.trim()
    if (!fromLocal.isNullOrEmpty()) return fromLocal
    return System.getenv(envName)?.trim().orEmpty()
}

val abiSplitsEnabled = providers.gradleProperty("abiSplits")
    .map { it.equals("true", ignoreCase = true) }
    .getOrElse(false)

abstract class DownloadKagiriFonts : DefaultTask() {
    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun download() {
        val families = mapOf(
            "Red+Hat+Text" to "red_hat_text",
            "Instrument+Sans" to "instrument_sans",
            "Spline+Sans+Mono" to "spline_sans_mono",
        )
        val weights = mapOf(400 to "regular", 500 to "medium", 600 to "semibold", 700 to "bold")
        val outDir = outputDir.get().asFile.resolve("font").apply { mkdirs() }
        families.forEach { (family, prefix) ->
            val wanted = if (prefix == "spline_sans_mono") listOf(400, 500, 700) else weights.keys.toList()
            val cssUrl = "https://fonts.googleapis.com/css2?family=$family:wght@" +
                wanted.joinToString(";") + "&display=swap"
            val css = NetUri(cssUrl).toURL().openConnection().apply {
                setRequestProperty("User-Agent", "curl/8.0")
                connectTimeout = 15_000
                readTimeout = 15_000
            }.getInputStream().bufferedReader().readText()
            val blocks = Regex("""font-weight: (\d+);[^}]*url\((https://[^)]+\.ttf)\)""")
                .findAll(css)
            val seen = mutableSetOf<Int>()
            blocks.forEach { match ->
                val weight = match.groupValues[1].toInt()
                if (!seen.add(weight)) return@forEach
                val name = weights[weight] ?: return@forEach
                val target = outDir.resolve("${prefix}_$name.ttf")
                if (!target.exists() || target.length() == 0L) {
                    NetUri(match.groupValues[2]).toURL().openStream().use { input ->
                        target.outputStream().use { input.copyTo(it) }
                    }
                }
            }
            check(seen.size == wanted.size) { "Font download incomplete for $family: ${seen.size}/${wanted.size}" }
        }
    }
}

val downloadKagiriFonts = tasks.register<DownloadKagiriFonts>("downloadKagiriFonts") {
    outputDir.set(layout.buildDirectory.dir("generated/kagiriFonts/res"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.res?.addGeneratedSourceDirectory(downloadKagiriFonts) { it.outputDir }
    }
}

android {
    namespace = "ranarth.kagiri"
    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "ranarth.kagiri"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 1
        versionName = "0.1.0"

        // Official Kagiri tracker app credentials from local.properties or CI secrets.
        buildConfigField("String", "MAL_CLIENT_ID", "\"${readSecret("kagiri.mal.clientId", "KAGIRI_MAL_CLIENT_ID")}\"")
        buildConfigField("String", "MANGABAKA_CLIENT_ID", "\"${readSecret("kagiri.mangabaka.clientId", "KAGIRI_MANGABAKA_CLIENT_ID")}\"")
        buildConfigField("String", "ANILIST_CLIENT_ID", "\"${readSecret("kagiri.anilist.clientId", "KAGIRI_ANILIST_CLIENT_ID")}\"")
        buildConfigField("String", "ANILIST_CLIENT_SECRET", "\"${readSecret("kagiri.anilist.clientSecret", "KAGIRI_ANILIST_CLIENT_SECRET")}\"")
        buildConfigField("String", "SHIKIMORI_CLIENT_ID", "\"${readSecret("kagiri.shikimori.clientId", "KAGIRI_SHIKIMORI_CLIENT_ID")}\"")
        buildConfigField("String", "SHIKIMORI_CLIENT_SECRET", "\"${readSecret("kagiri.shikimori.clientSecret", "KAGIRI_SHIKIMORI_CLIENT_SECRET")}\"")
        buildConfigField("String", "BANGUMI_CLIENT_ID", "\"${readSecret("kagiri.bangumi.clientId", "KAGIRI_BANGUMI_CLIENT_ID")}\"")
        buildConfigField("String", "BANGUMI_CLIENT_SECRET", "\"${readSecret("kagiri.bangumi.clientSecret", "KAGIRI_BANGUMI_CLIENT_SECRET")}\"")
        buildConfigField("String", "HIKKA_CLIENT_ID", "\"${readSecret("kagiri.hikka.clientId", "KAGIRI_HIKKA_CLIENT_ID")}\"")
        buildConfigField("String", "HIKKA_CLIENT_SECRET", "\"${readSecret("kagiri.hikka.clientSecret", "KAGIRI_HIKKA_CLIENT_SECRET")}\"")
        buildConfigField("String", "COMICK_CLIENT_ID", "\"${readSecret("kagiri.comick.clientId", "KAGIRI_COMICK_CLIENT_ID")}\"")
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    flavorDimensions += "tier"
    productFlavors {
        create("lite") {
            dimension = "tier"
            versionNameSuffix = "-lite"
            buildConfigField("boolean", "HAS_KAGIRI_VISION", "false")
        }
        create("kagiri") {
            dimension = "tier"
            buildConfigField("boolean", "HAS_KAGIRI_VISION", "true")
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    if (abiSplitsEnabled) {
        splits {
            abi {
                isEnable = true
                reset()
                include("arm64-v8a")
                isUniversalApk = true
            }
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.testLogging {
                    showStandardStreams = true
                    exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
                }
            }
        }
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/**/LICENSE.txt",
                "META-INF/**/LICENSE.md",
                "META-INF/**/NOTICE.txt",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }
}

dependencies {
    implementation(project(":source-api"))
    "kagiriImplementation"(project(":kagiri-vision"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.work.runtime.ktx)

    implementation(libs.haze)
    implementation(libs.haze.blur)

    implementation(libs.okhttp)
    implementation(libs.okhttp.dnsoverhttps)
    implementation(libs.luaj.jse)
    implementation(libs.jsoup)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.coil.svg)

    testImplementation(libs.robolectric)
}
