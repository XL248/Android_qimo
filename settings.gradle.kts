pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Android_qimo"

// 契约层：三个人的公共语言，只增不改
include(":core:contract")
// 老白：Android 前端（页面、交互、播放器封装、点词与翻译）
include(":feature")
// 老王：题库素材与数据（JSON 解析、词典、音频清单）
include(":data:bank")
// 老何：业务逻辑与本地存储（判分、积分、错题、进度、统计）
include(":data:store")
// 壳工程：唯一装配点
include(":app")
