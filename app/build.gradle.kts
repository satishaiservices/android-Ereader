import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "in.satishyadav.epustak"
    compileSdk = 37

    defaultConfig {
        applicationId = "in.satishyadav.epustak"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
            isShrinkResources = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = false
        disable += setOf(
            "GradleDependency",
            "NewerVersionAvailable",
            "AndroidGradlePluginVersion",
            "ObsoleteSdkInt"
        )
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/license.txt",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt",
                "META-INF/notice.txt",
                "META-INF/ASL2.0",
                "META-INF/INDEX.LIST",
                "META-INF/versions/9/OSGI-INF/MANIFEST.MF",
                "META-INF/services/javax.xml.stream.XMLEventFactory",
                "META-INF/services/javax.xml.stream.XMLInputFactory",
                "META-INF/services/javax.xml.stream.XMLOutputFactory"
            )
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
    }
}

ksp {
    arg("room.generateKotlin", "true")
}

val wordnetData by configurations.creating

val generateOfflineDictionary by tasks.registering(Exec::class) {
    group = "epustak"
    description = "Compiles ~120,000-word offline WordNet 3.1 SQLite dictionary into app assets."
    val scriptFile = rootProject.file("scripts/generate_dictionary.py")
    val outDbFile = layout.projectDirectory.file("src/main/assets/dictionary.db").asFile
    inputs.files(wordnetData, scriptFile)
    outputs.file(outDbFile)
    doFirst {
        val jarFile = wordnetData.files.firstOrNull {
            it.name.contains("extjwnl-data-wn31") && it.name.endsWith(".jar")
        } ?: wordnetData.files.firstOrNull { it.name.endsWith(".jar") }
            ?: error("WordNet 3.1 JAR (extjwnl-data-wn31) not found in wordnetData configuration.")
        val pyCmd = if (System.getProperty("os.name").lowercase().contains("win")) "python" else "python3"
        commandLine(pyCmd, scriptFile.absolutePath, "--jar", jarFile.absolutePath, "--out", outDbFile.absolutePath)
    }
}

tasks.named("preBuild").configure {
    dependsOn(generateOfflineDictionary)
}

tasks.withType<Test>().configureEach {
    dependsOn(generateOfflineDictionary)
    maxHeapSize = "1536m"
    forkEvery = 1
    maxParallelForks = 2
}

dependencies {
    wordnetData("net.sf.extjwnl:extjwnl-data-wn31:1.2")

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.documentfile)

    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.pdfbox.android)
    implementation(libs.apache.poi)
    implementation(libs.apache.poi.ooxml)
    implementation(libs.apache.poi.scratchpad)
    implementation(libs.aalto.xml) {
        exclude(group = "stax", module = "stax-api")
    }

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core.ktx)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.room.testing)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
