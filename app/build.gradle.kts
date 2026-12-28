import com.android.build.api.variant.BuildConfigField
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidx.room)
}

android {
    namespace = "com.project.inkling"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.project.inkling"
        minSdk = 34
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
    androidResources {
        // 대용량 글꼴은 압축하지 않아야 로드할 때 전체를 메모리에 풀지 않고 APK에서 바로 매핑할 수 있다.
        noCompress += "ttf"
    }
}

// 도서관 인증키. 공개 저장소에 남지 않게 환경 변수나 Git에서 뺀 local.properties에서만 읽는다.
// 없거나 비어 있어도 빌드되고 책 검색만 꺼진다. 환경 변수를 빈 값으로 두면 키 없이 빌드한다.
val libraryApiKey: Provider<String> = providers.environmentVariable("NL_API_KEY")
    .orElse(
        providers
            .fileContents(rootProject.layout.projectDirectory.file("local.properties"))
            .asText
            .map { text ->
                Properties().apply { load(text.reader()) }.getProperty("NL_API_KEY").orEmpty()
            },
    )
    .orElse("")
    .map { rawKey ->
        val key = rawKey.trim()
        // 그대로 두면 생성한 코드가 깨지고, 컴파일 오류에 키가 찍힌다.
        if (key.any(Char::isISOControl)) {
            throw GradleException("NL_API_KEY에 줄바꿈 같은 제어 문자가 있습니다. 값을 다시 넣어 주세요.")
        }
        key
    }

androidComponents {
    onVariants { variant ->
        val keyField = libraryApiKey.map { key ->
            val escapedKey = key.replace("\\", "\\\\").replace("\"", "\\\"")
            BuildConfigField("String", "\"$escapedKey\"", null)
        }
        variant.buildConfigFields?.put("NL_API_KEY", keyField)
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

// IconTest는 drawable XML을 파일로 직접 읽는다. 입력으로 선언해야 XML만 바뀌어도 테스트가 다시 실행된다.
tasks.withType<Test>().configureEach {
    inputs.dir("src/main/res/drawable").withPathSensitivity(PathSensitivity.RELATIVE)
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.compose)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.work.runtime)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.koin.androidx.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.mlkit.text.recognition.korean)
    implementation(libs.okhttp)
    constraints {
        implementation(libs.guava) {
            because("CameraX가 가져오는 33.2.1의 CVE-2026-102554")
        }
    }
    ksp(libs.androidx.room.compiler)
    testImplementation(libs.junit)
    testImplementation(libs.koin.test.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver3.junit4)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
