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
    testOptions {
        // Robolectric 需要能读 android 资源与 manifest
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
            all {
                it.jvmArgs(
                    "--add-opens=java.base/java.lang=ALL-UNNAMED",
                    "--add-opens=java.base/java.util=ALL-UNNAMED",
                    "--add-opens=java.base/java.io=ALL-UNNAMED"
                )
            }
        }
    }
}

afterEvaluate {
    // Robolectric 的 ASM 只认到 class 文件 v67（Java 23），所以单测进程不要跑在 21+ 上。
    // AGP 会把 Test 任务的 javaLauncher 设成不可改，脚本里改不动；
    // 正确姿势是用 JDK 17 启动 Gradle：-Dorg.gradle.java.home 指向 jdk-17。
    tasks.withType<Test>().configureEach {
        jvmArgs(
            "--add-opens=java.base/java.lang=ALL-UNNAMED",
            "--add-opens=java.base/java.util=ALL-UNNAMED",
            "--add-opens=java.base/java.io=ALL-UNNAMED"
        )
    }
}

dependencies {
    api(project(":core:contract"))

    // 本地单测：Robolectric 提供真 SQLite，不用真机/模拟器
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
