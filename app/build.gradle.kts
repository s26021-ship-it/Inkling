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

// 배포 주소와 서명 값은 공개 저장소에 남기지 않고 환경 변수나 Git에서 뺀 local.properties에서만 읽는다.
// 환경 변수가 있으면 빈 값이어도 그 값을 쓴다.
val localPropertiesText: Provider<String> = providers
    .fileContents(rootProject.layout.projectDirectory.file("local.properties"))
    .asText

fun localSetting(name: String): Provider<String> = providers.environmentVariable(name)
    .orElse(
        localPropertiesText.map { text ->
            Properties().apply { load(text.reader()) }.getProperty(name).orEmpty()
        },
    )
    .orElse("")

// 생성한 코드에 그대로 들어가는 값. 비어 있어도 빌드되고 그 기능만 꺼진다.
fun buildSetting(name: String): Provider<String> = localSetting(name).map { rawValue ->
    val value = rawValue.trim()
    // 그대로 두면 생성한 코드가 깨지고, 컴파일 오류에 값이 찍힌다.
    if (value.any(Char::isISOControl)) {
        throw GradleException("$name 값에 줄바꿈 같은 제어 문자가 있습니다. 값을 다시 넣어 주세요.")
    }
    value
}

// 검색, 표지, 약관 페이지가 있는 프록시의 기준 주소.
val proxyUrl = buildSetting("PROXY_URL")

// Play Integrity에 쓰는 Google Cloud 프로젝트 번호. 없으면 앱 인증을 건너뛴다.
val playCloudProjectNumber: Provider<Long> = buildSetting("PLAY_CLOUD_PROJECT_NUMBER").map { number ->
    if (number.isEmpty()) {
        0L
    } else {
        number.toLongOrNull()
            ?: throw GradleException("PLAY_CLOUD_PROJECT_NUMBER에는 숫자만 넣어 주세요.")
    }
}
val proxyDebugToken = buildSetting("PROXY_DEBUG_TOKEN")

// 네 값이 모두 있을 때만 release를 서명한다. 없으면 서명 없이 빌드한다.
val releaseSigning = listOf(
    "RELEASE_STORE_FILE",
    "RELEASE_STORE_PASSWORD",
    "RELEASE_KEY_ALIAS",
    "RELEASE_KEY_PASSWORD",
).map { name -> localSetting(name).get() }
if (releaseSigning.none(String::isBlank)) {
    val (storePath, storeSecret, alias, keySecret) = releaseSigning
    android {
        val releaseConfig = signingConfigs.create("release") {
            storeFile = rootProject.file(storePath.trim())
            storePassword = storeSecret
            keyAlias = alias
            keyPassword = keySecret
        }
        buildTypes.getByName("release").signingConfig = releaseConfig
    }
}

androidComponents {
    onVariants { variant ->
        // 구성 캐시에 담기도록 스크립트의 함수를 쓰지 않는다.
        val stringField = { value: String ->
            val escapedValue = value.replace("\\", "\\\\").replace("\"", "\\\"")
            BuildConfigField("String", "\"$escapedValue\"", null)
        }

        // debug가 아닌 빌드는 평문 주소를 쓰지 않는다.
        val isHttpsOnly = variant.buildType != "debug"
        val proxyField = proxyUrl.map { url ->
            stringField(url.takeUnless { isHttpsOnly && !url.startsWith("https://") }.orEmpty())
        }
        variant.buildConfigFields?.put("PROXY_URL", proxyField)
        variant.buildConfigFields?.put(
            "PLAY_CLOUD_PROJECT_NUMBER",
            playCloudProjectNumber.map { BuildConfigField("long", "${it}L", null) },
        )
        // 출시 APK에는 debug 통과 값을 넣지 않는다.
        if (variant.buildType == "debug") {
            variant.buildConfigFields?.put("PROXY_DEBUG_TOKEN", proxyDebugToken.map(stringField))
        }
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
    implementation(libs.play.integrity)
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
