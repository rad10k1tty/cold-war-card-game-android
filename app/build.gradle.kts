import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore/keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.arpk.cwacg"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.arpk.cwacg"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (keystoreProps.isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystoreProps.isNotEmpty()) signingConfig = signingConfigs.getByName("release")
        }
        debug {
            applicationIdSuffix = ""
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/LICENSE*", "/META-INF/NOTICE*")
    }
    lint {
        abortOnError = true
        checkReleaseBuilds = true
        warningsAsErrors = false
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
    }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    implementation(projects.core.designsystem)
    implementation(projects.core.domain)
    implementation(projects.core.data)
    implementation(projects.feature.menu)
    implementation(projects.feature.game)
    implementation(projects.feature.archive)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    debugImplementation(libs.compose.ui.test.manifest)
}

/** v8 acceptance: the packaged APK/AAB must not contain card scans, SVG sources or the HTML preview. */
val verifyNoCardImages by tasks.registering {
    group = "verification"
    description = "Fails if any APK/AAB under build/outputs contains card images, SVG or HTML preview files."
    doLast {
        val forbidden = Regex("""(?i)(\.webp$|\.svg$|\.html$|card_preview|archive\.html|/(cia|kgb|obj|event|military|political|economic|media)_[a-z0-9_]+\.(png|jpe?g|webp)$|back_(cia|kgb|group|objective))""")
        val outputs = fileTree(layout.buildDirectory.dir("outputs")) { include("**/*.apk", "**/*.aab") }.files
        if (outputs.isEmpty()) throw GradleException("No APK/AAB found; build first")
        val report = StringBuilder()
        for (file in outputs) {
            java.util.zip.ZipFile(file).use { zip ->
                val bad = zip.entries().toList().map { it.name }.filter { forbidden.containsMatchIn(it) }
                report.append("${file.name}: ${zip.size()} entries, forbidden=${bad.size}\n")
                if (bad.isNotEmpty()) throw GradleException("Forbidden card graphics in ${file.name}: $bad")
            }
        }
        val out = layout.buildDirectory.file("reports/verifyNoCardImages.txt").get().asFile
        out.parentFile.mkdirs()
        out.writeText(report.toString())
        println(report)
    }
}
