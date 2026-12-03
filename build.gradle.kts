// Top-level build file where you can add configuration options common to all sub-projects/modules.
// 两个插件都在根工程声明一次（apply false），子模块只写 id、不再带版本，
// 避免 AGP 已经在 classpath 上时版本无法比对导致的 "unknown version" 解析失败。
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
}
