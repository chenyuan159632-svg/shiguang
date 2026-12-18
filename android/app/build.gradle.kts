import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

// 云同步的两个公开配置，从本机的 local.properties 读（不入库）：supabase.url 与 supabase.anon.key。
// 都填了才会登录；缺失时构建仍然成功，应用照常离线可用。说明见 docs/SUPABASE.md。
val supabaseProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) file.inputStream().use { load(it) }
}
fun supabaseValue(key: String): String = (supabaseProperties.getProperty(key) ?: "").trim()

// Room 导出每个版本的数据库结构（入库），作为日后编写和校验迁移的依据
room {
    schemaDirectory("$projectDir/schemas")
}

android {
    namespace = "com.shiguang.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.shiguang.app"
        // 26 起 java.time 原生可用，时钟与「本地日期」都依赖它
        minSdk = 26
        targetSdk = 36
        versionCode = 3
        versionName = "1.2.0"

        // 自定义运行器：测试期间禁止打开正式数据库，并核对正式数据库文件前后未变
        testInstrumentationRunner = "com.shiguang.app.ShiguangTestRunner"

        // 只有这两项是云端配置，都是可以公开的值：项目 URL 与 anon key（权限由 RLS 决定）。
        // service_role key 之类能绕过 RLS 的密钥绝不能写进这里。
        buildConfigField("String", "SUPABASE_URL", "\"${supabaseValue("supabase.url")}\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"${supabaseValue("supabase.anon.key")}\"")
    }

    // A missing production key must never fall back to the debug certificate.
    val releaseStore = providers.environmentVariable("SHIGUANG_KEYSTORE").orNull
    if (!releaseStore.isNullOrBlank()) {
        signingConfigs.create("production") {
            storeFile = file(releaseStore)
            storeType = "PKCS12"
            keyAlias = "shiguang"
            storePassword = providers.environmentVariable("SHIGUANG_STORE_PASSWORD").get()
            keyPassword = storePassword
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("production")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        // 导出文件将记录应用版本（BuildConfig.VERSION_NAME）
        buildConfig = true
    }
    lint {
        abortOnError = true
        warningsAsErrors = true
        // 版本过旧提示属于升级节奏问题，不应让日常检查失败
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    }
    // 迁移测试（MigrationTestHelper）从测试资源里读取导出的各版本结构
    sourceSets.getByName("androidTest").assets.srcDir("$projectDir/schemas")
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    // 随笔录音：应用切到后台时停止录音并保存（LifecycleEventEffect）
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    // 有网时的后台同步：系统调度，应用被划掉后仍然有效
    implementation(libs.androidx.work.runtime)

    testImplementation(libs.junit)
    // 电脑上的单元测试没有 Android 自带的 org.json 实现，测试时用同一套 API 的独立包
    testImplementation(libs.org.json)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
