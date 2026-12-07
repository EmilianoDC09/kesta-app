import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    compilerOptions {
        // Igual que el modulo shared (Java 17, por maps-compose).
        jvmTarget = JvmTarget.JVM_17
    }

}
dependencies {
    implementation(project(":shared"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)

    // Tarea 5: recibe los avisos de bajada de precio (KestaMessagingService).
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.kotlinx.coroutines.android) // runBlocking en KestaMessagingService

    implementation(libs.compose.uiToolingPreview)
    debugImplementation(libs.compose.uiTooling)
}

// URL del backend para la compilacion release. El valor por defecto es invalido a proposito:
// una release sin servidor configurado falla con "sin conexion" en vez de apuntar a localhost.
val releaseApiBaseUrl: String = providers.gradleProperty("kesta.api.baseUrl.release")
    .getOrElse("https://configurar-servidor-piloto.invalid/api/v1/")

// Clave de Google Maps ("Maps SDK for Android"). Va en local.properties, que no se sube a git:
//   MAPS_API_KEY=tu_clave
// Sin clave la app compila y funciona, pero el mapa se ve en gris (sin calles).
// Nota: en un script de Gradle, "java" es la extension de Gradle, no el paquete; por eso Properties se importa arriba.
val propiedadesLocales: Properties = run {
    val localProperties = rootProject.file("local.properties")
    val propiedades = Properties()
    if (localProperties.exists()) {
        localProperties.inputStream().use { entrada -> propiedades.load(entrada) }
    }
    propiedades
}
val mapsApiKey: String = propiedadesLocales.getProperty("MAPS_API_KEY", "")

// Firebase (tarea 5, notificaciones push). Tambien en local.properties; los valores salen de google-services.json
// (Consola de Firebase > Configuracion del proyecto > Tus apps > app Android com.kesta.app):
//   FIREBASE_APP_ID=      client[0].client_info.mobilesdk_app_id   (1:1234567890:android:abc...)
//   FIREBASE_API_KEY=     client[0].api_key[0].current_key
//   FIREBASE_PROJECT_ID=  project_info.project_id
//   FIREBASE_SENDER_ID=   project_info.project_number
// No se usa el plugin com.google.gms.google-services: la app inicializa Firebase en KestaApplication con estos
// valores. Sin ellos la app compila y funciona, pero no recibe avisos.
fun firebase(nombre: String): String =
    "\"" + propiedadesLocales.getProperty("FIREBASE_$nombre", "").trim().replace("\"", "") + "\""

android {
    namespace = "com.kesta.app"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.kesta.app"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
        manifestPlaceholders["MAPS_API_KEY"] = mapsApiKey
        buildConfigField("String", "FIREBASE_APP_ID", firebase("APP_ID"))
        buildConfigField("String", "FIREBASE_API_KEY", firebase("API_KEY"))
        buildConfigField("String", "FIREBASE_PROJECT_ID", firebase("PROJECT_ID"))
        buildConfigField("String", "FIREBASE_SENDER_ID", firebase("SENDER_ID"))
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        debug {
            // PC de desarrollo por USB: adb reverse tcp:3000 tcp:3000
            buildConfigField("String", "API_BASE_URL", "\"http://localhost:3000/api/v1/\"")
        }
        release {
            // Servidor del piloto (HTTPS). Se define en gradle.properties: kesta.api.baseUrl.release
            buildConfigField("String", "API_BASE_URL", "\"$releaseApiBaseUrl\"")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
}