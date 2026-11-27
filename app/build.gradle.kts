import java.util.Properties
import org.gradle.testing.jacoco.plugins.JacocoTaskExtension
import org.gradle.testing.jacoco.tasks.JacocoReport
import org.gradle.testing.jacoco.tasks.JacocoCoverageVerification

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    jacoco
}

jacoco {
    toolVersion = "0.8.14"
}

tasks.withType<Test>().configureEach {
    extensions.configure<JacocoTaskExtension> {
        isIncludeNoLocationClasses = true
        includes = listOf("com.example.proyecto_acis.*")
        excludes = listOf("jdk.internal.*")
    }
}

// Se incluye toda la lógica de estos paquetes, también las clases sin pruebas.
val clasesLogica = files(
    fileTree(layout.buildDirectory.dir("intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes")) {
        include("com/example/proyecto_acis/domain/**", "com/example/proyecto_acis/ui/viewmodel/**", "com/example/proyecto_acis/data/repository/**")
    },
    fileTree(layout.buildDirectory.dir("intermediates/javac/debug/compileDebugJavaWithJavac/classes")) {
        include("com/example/proyecto_acis/domain/**", "com/example/proyecto_acis/ui/viewmodel/**", "com/example/proyecto_acis/data/repository/**")
    }
)

val coberturaLogica = tasks.register<JacocoReport>("coberturaLogica") {
    group = "verification"
    description = "Mide líneas y ramas de domain, ViewModels y repositorios (incluye lógica local y remota)."
    dependsOn("testDebugUnitTest")
    executionData(layout.buildDirectory.file("jacoco/testDebugUnitTest.exec"))
    classDirectories.setFrom(clasesLogica)
    sourceDirectories.setFrom(files("src/main/java"))
    doFirst {
        check(classDirectories.asFileTree.files.any { it.extension == "class" }) {
            "No se encontraron clases de lógica. Revisa las rutas de compilación antes de medir cobertura."
        }
    }
    reports {
        html.required = true
        xml.required = true
        csv.required = true
    }
}

val verificarCoberturaLogica = tasks.register<JacocoCoverageVerification>("verificarCoberturaLogica") {
    group = "verification"
    description = "Exige al menos un 80 % de líneas cubiertas en la lógica de ACIS."
    dependsOn(coberturaLogica)
    executionData(layout.buildDirectory.file("jacoco/testDebugUnitTest.exec"))
    classDirectories.setFrom(clasesLogica)
    sourceDirectories.setFrom(files("src/main/java"))
    violationRules {
        rule {
            limit {
                counter = "LINE"
                value = "COVEREDRATIO"
                minimum = "0.80".toBigDecimal()
            }
        }
    }
}

tasks.named("check") {
    dependsOn(verificarCoberturaLogica)
}

val archivoFirma = rootProject.file("keystore.properties")
val datosFirma = Properties().apply {
    if (archivoFirma.isFile) archivoFirma.inputStream().use { load(it) }
}

android {
    namespace = "com.example.proyecto_acis"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.proyecto_acis"
        minSdk = 24
        targetSdk = 37
        versionCode = 2
        versionName = "1.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (archivoFirma.isFile) {
            create("entrega") {
                fun dato(nombre: String): String = requireNotNull(datosFirma.getProperty(nombre)?.takeIf { it.isNotBlank() }) {
                    "Falta $nombre en keystore.properties"
                }
                storeFile = rootProject.file(dato("storeFile"))
                storePassword = dato("storePassword")
                keyAlias = dato("keyAlias")
                keyPassword = dato("keyPassword")
            }
        }
    }
    buildTypes {
        release {
            isDebuggable = false
            if (archivoFirma.isFile) signingConfig = signingConfigs.getByName("entrega")
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
    sourceSets {
        getByName("test").kotlin.directories += "src/sharedTest/java"
        getByName("androidTest").kotlin.directories += "src/sharedTest/java"
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp)
    implementation(libs.room.runtime)
    implementation(libs.datastore.preferences)
    ksp(libs.room.compiler)
    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.robolectric)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.okhttp.mockwebserver)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
