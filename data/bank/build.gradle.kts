plugins {
    id("com.android.library")
}

// 老王负责的模块：题库 JSON 解析、词典、音频清单。
// 只依赖契约层；素材放在本模块 src/main/assets 下，Android 会在打包时自动合并。
android {
    namespace = "cn.edu.sicnu.cs.stu.baixinyuan.cet4.bank"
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
    // 音频不压缩，保证 assets 中 mp3 可以按偏移量直接读取
    androidResources {
        noCompress += listOf("mp3", "json")
    }
}

dependencies {
    api(project(":core:contract"))
}
