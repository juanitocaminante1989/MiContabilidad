plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKmpLibrary)
}

/*
 * Motor LiteRT-LM para Android y escritorio. Google publica la misma API Kotlin en dos artefactos
 * (litertlm-android y litertlm-jvm) que no son multiplataforma, así que el código que los usa vive en
 * src/litertMain y se compila dos veces: una para Android y otra para JVM. No hay objetivo iOS: allí
 * se usará Apple Foundation Models.
 */
kotlin {
    android {
        namespace = "com.micontabilidad.core.assistant.litert"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()
    }
    jvm()

    sourceSets {
        commonMain.dependencies {
            api(projects.core.assistant)
            implementation(libs.koin.core)
        }
        androidMain {
            kotlin.srcDir("src/litertMain/kotlin")
            dependencies {
                implementation(libs.litertlm.android)
                implementation(libs.koin.android)
            }
        }
        jvmMain {
            kotlin.srcDir("src/litertMain/kotlin")
            dependencies {
                implementation(libs.litertlm.jvm)
            }
        }
        jvmTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
