plugins {
    id("com.android.library")
}

// 老何负责的模块：判分、积分、错题、进度、统计 + SQLite 持久化。
// 只依赖契约层，不依赖题库模块：判分所需的正确答案由调用方通过契约模型传入。
android {
    namespace = "cn.edu.sicnu.cs.stu.baixinyuan.cet4.store"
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
}
