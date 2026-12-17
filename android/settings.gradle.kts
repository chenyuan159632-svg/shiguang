pluginManagement {
    repositories {
        // 国内网络下 dl.google.com 的 TLS 经常被重置；有同样内容的阿里云镜像排前面，
        // 后面的官方源作为兜底（顺序不影响版本解析，只影响下载来源）。
        maven("https://maven.aliyun.com/repository/google") { content { includeGroupByRegex("androidx\\..*") } }
        maven("https://maven.aliyun.com/repository/gradle-plugin")
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven("https://maven.aliyun.com/repository/google") { content { includeGroupByRegex("androidx\\..*") } }
        google()
        mavenCentral()
    }
}

rootProject.name = "Shiguang"
include(":app")
