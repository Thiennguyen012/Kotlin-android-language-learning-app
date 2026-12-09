import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Đọc local.properties để lấy API_BASE_URL
val localProperties = Properties()
val localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localProperties.load(localPropertiesFile.inputStream())
}

// URL backend cho bản release: lấy từ local.properties, -PRELEASE_API_BASE_URL=... hoặc biến môi trường.
val releaseApiBaseUrl: String = (
    localProperties.getProperty("RELEASE_API_BASE_URL")
        ?: providers.gradleProperty("RELEASE_API_BASE_URL").orNull
        ?: providers.environmentVariable("RELEASE_API_BASE_URL").orNull
        ?: ""
    ).trim()

// Chỉ kiểm tra khi thực sự build release, để không làm hỏng build debug khi chưa cấu hình.
val isReleaseBuildRequested = gradle.startParameter.taskNames.any {
    it.contains("Release", ignoreCase = true)
}
if (isReleaseBuildRequested) {
    require(releaseApiBaseUrl.startsWith("https://")) {
        "RELEASE_API_BASE_URL phải là URL HTTPS (hiện tại: '$releaseApiBaseUrl'). " +
            "Khai báo trong local.properties, ví dụ: RELEASE_API_BASE_URL=https://api.example.com/"
    }
    require(releaseApiBaseUrl.endsWith("/")) {
        "RELEASE_API_BASE_URL phải kết thúc bằng '/' (Retrofit yêu cầu)."
    }
}

android {
    namespace = "com.englishlearningapp"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.englishlearningapp"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Đọc API_BASE_URL từ local.properties, mặc định là 10.0.2.2 (cho emulator)
        buildConfigField(
            "String",
            "API_BASE_URL",
            "\"${localProperties.getProperty("API_BASE_URL", "http://10.0.2.2:8000/")}\""
        )
    }

    buildTypes {
        release {
            // Bản release dùng URL riêng và BẮT BUỘC là HTTPS (kiểm tra ở đầu file).
            buildConfigField("String", "API_BASE_URL", "\"$releaseApiBaseUrl\"")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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

    // Navigation Compose
    implementation(libs.androidx.navigation.compose)

    // ViewModel Compose
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // Retrofit + OkHttp + Gson
    implementation(libs.retrofit.core)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.gson)

    // DataStore Preferences
    implementation(libs.androidx.datastore.preferences)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)

    // Image loading
    implementation(libs.coil.compose)

    // Material Icons Extended (for icons like Visibility, Email, etc.)
    implementation(libs.androidx.compose.material.icons.extended)

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

// In tên từng test case và kết quả ra console khi chạy unit test.
tasks.withType<Test>().configureEach {
    testLogging {
        events("passed", "skipped", "failed")
        showStandardStreams = false
    }
}
