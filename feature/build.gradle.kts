plugins {
    id("com.android.library")
}

// 老白负责的模块：页面、交互、播放器封装、点词与翻译。
// 只依赖契约层，不依赖 :data:bank 与 :data:store，因此可以单独编译、单独运行 UI。
android {
    namespace = "cn.edu.sicnu.cs.stu.baixinyuan.cet4.feature"
    compileSdk {
        version = release(37)
    }
    defaultConfig {
        minSdk = 24
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        buildConfig = false
    }
}

dependencies {
    api(project(":core:contract"))
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.constraintlayout)
    implementation(libs.activity.ktx)
}
