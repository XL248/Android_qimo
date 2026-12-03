plugins {
    id("com.android.library")
}

// 契约层：纯 Java 模型 + 接口 + 规则常量。
// 不放任何实现、资源、UI 依赖，保证三个人都能独立引用它。
android {
    namespace = "cn.edu.sicnu.cs.stu.baixinyuan.cet4.contract"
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
}
