import org.gradle.api.tasks.util.PatternFilterable
import org.gradle.testing.jacoco.tasks.JacocoReport
import org.gradle.testing.jacoco.tasks.JacocoCoverageVerification

plugins {
    jacoco
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)

    alias(libs.plugins.ksp) 
    alias(libs.plugins.room) 

}

// URL de compilación, nunca introducida por el usuario en el login.
fun literalConfig(valor: String) = "\"" + valor.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "com.example.boxview"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.example.boxview"
        minSdk = 24
        targetSdk = 36
        versionCode = 3
        versionName = "1.2"

    }

    // Firma opcional con la clave de evaluación del equipo, fuera de Git.
    val rutaFirma = providers.gradleProperty("boxviewKeystore").orNull
    if (rutaFirma != null) {
        signingConfigs.create("equipo") {
            storeFile = file(rutaFirma)
            storePassword = providers.environmentVariable("BOXVIEW_STORE_PASSWORD").orNull
            keyAlias = providers.gradleProperty("boxviewKeyAlias").orElse("boxview").get()
            keyPassword = providers.environmentVariable("BOXVIEW_KEY_PASSWORD").orNull
        }
    }
    testCoverage {
        jacocoVersion = "0.8.13"
    }
    buildTypes {
        debug {
            enableUnitTestCoverage = true
            buildConfigField("String", "BOXVIEW_API_URL", literalConfig(
                providers.gradleProperty("boxviewApiUrl").orElse("http://10.0.2.2:8080/").get()))
        }
        release {
            buildConfigField("String", "BOXVIEW_API_URL", literalConfig(
                providers.gradleProperty("boxviewReleaseApiUrl").orElse("").get()))
            if (rutaFirma != null) signingConfig = signingConfigs.getByName("equipo")
            isMinifyEnabled = false
        }
        create("demo") {
            initWith(getByName("debug"))
            enableUnitTestCoverage = false
            matchingFallbacks += listOf("debug")
            isDebuggable = true
            if (rutaFirma != null) signingConfig = signingConfigs.getByName("equipo")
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
    kotlinOptions {
        jvmTarget = "11"
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    // API REST: sesión central y contratos reutilizables.
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("io.mockk:mockk:1.14.5")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    testImplementation("com.squareup.okhttp3:okhttp:3.14.9")
    testImplementation("org.xerial:sqlite-jdbc:3.46.1.0")

    implementation("androidx.navigation:navigation-compose:2.9.5")
    // Cámara y lectura de códigos QR.
    implementation("androidx.camera:camera-camera2:1.4.2")
    implementation("androidx.camera:camera-lifecycle:1.4.2")
    implementation("androidx.camera:camera-view:1.4.2")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")
    implementation("com.google.zxing:core:3.5.3") // Crear QR de cajas para impresión/lectura
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")

    implementation(libs.room.runtime)
    implementation(libs.room.ktx) // Soporte para Corrutinas y Flow con Room
    ksp(libs.room.compiler)       // Procesador de anotaciones usando KSP
    implementation(libs.compose.viewmodel) // Permite usar 'viewModel()' en Compose
    implementation(libs.compose.icons.extended)


    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

// Cobertura JVM: AGP configura el agente y el archivo de ejecución de la variante debug.
jacoco { toolVersion = "0.8.13" }
val coberturaExec = layout.buildDirectory.file(
    "outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec"
)
val filtrosLogica: PatternFilterable.() -> Unit = {
    include("com/example/boxview/remoto/**", "com/example/boxview/viewmodel/**",
        "com/example/boxview/modelo/**", "com/example/boxview/MensajesUsuarioKt*")
    // Solo implementaciones generadas por Room/KSP y clases sintéticas de recursos.
    exclude("**/*_Impl.class", "**/*_Impl$*.class", "**/*_ImplKt*.class",
        "**/R.class", "**/R$*.class", "**/BuildConfig.class")
}
val clasesLogica = files(
    fileTree(layout.buildDirectory.dir("tmp/kotlin-classes/debug")) { filtrosLogica(this) },
    fileTree(layout.buildDirectory.dir("intermediates/javac/debug/compileDebugJavaWithJavac/classes")) { filtrosLogica(this) }
)
val comprobarDatosCobertura = tasks.register("comprobarDatosCobertura") {
    group = "verification"
    dependsOn("testDebugUnitTest")
    doLast {
        check(!clasesLogica.asFileTree.isEmpty) { "No se encontraron clases compiladas de la lógica." }
        val datos = coberturaExec.get().asFile
        check(datos.isFile && datos.length() > 0) {
            "No se generaron datos JaCoCo en ${datos.absolutePath}. Ejecuta :app:testDebugUnitTest con --rerun-tasks."
        }
    }
}
val reporteCobertura = tasks.register<JacocoReport>("jacocoTestReport") {
    group = "verification"
    description = "Cobertura real de la lógica Android mediante las pruebas JVM debug."
    dependsOn(comprobarDatosCobertura)
    executionData(coberturaExec)
    classDirectories.setFrom(clasesLogica)
    sourceDirectories.setFrom(files("src/main/java", "src/main/kotlin"))
    reports {
        xml.required.set(true)
        xml.outputLocation.set(layout.buildDirectory.file("reports/jacoco/logica/jacoco.xml"))
        html.required.set(true)
        html.outputLocation.set(layout.buildDirectory.dir("reports/jacoco/logica/html"))
    }
}
tasks.register<JacocoCoverageVerification>("jacocoCoverageVerification") {
    group = "verification"
    description = "Exige 80% de cobertura de líneas de la lógica Android; falla si no se cumple."
    dependsOn(reporteCobertura)
    executionData(coberturaExec)
    classDirectories.setFrom(clasesLogica)
    sourceDirectories.setFrom(files("src/main/java", "src/main/kotlin"))
    violationRules {
        rule {
            limit { counter = "LINE"; value = "COVEREDRATIO"; minimum = "0.80".toBigDecimal() }
        }
    }
}
