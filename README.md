# 拾光 · Shiguang

收藏此刻，也遇见新的自己。

拾光是一款本地优先的 Android 生活记录应用。无需登录即可记录生活、安排计划、查看回顾和导出备份。界面支持简体中文、繁體中文和 English。

## 下载与安装

[直接下载拾光 1.2.0 安卓安装包](https://github.com/chenyuan159632-svg/shiguang/releases/download/v1.2.0/shiguang-1.2.0.apk)

在 [Releases](https://github.com/chenyuan159632-svg/shiguang/releases) 下载 APK。AAB 供应用商店分发，不能在手机上直接安装。公开证书和 SHA-256 校验文件随版本提供。

**旧调试版用户请先保留原应用。** 该版本使用独立的正式签名，无法直接覆盖调试版。换签前先导出并验证备份，确认记录、附件和设置的迁移范围。请勿为安装新版直接卸载旧版。

## 功能

- 独立的今日、周、月和长期计划，支持自定义日期和本地提醒
- 随笔、照片、录音、心情、灵光与金句
- 日、周、月、年回顾，记录日历与搜索
- 备份导入导出、最近删除和可选的云同步
- 邮箱验证码登录，首次验证自动创建账号，已有账号也可用密码登录

登录后会同步记录、设置和附件。换机前请在「设置 → 账户与云同步」中确认最近同步时间，并保留一份本地备份。QQ 邮箱可接收验证码，暂未接入 QQ 一键授权。

## 本地开发

用 Android Studio 打开 [android](android/) 目录。项目使用 Kotlin、Jetpack Compose 和 Room，最低 Android 8.0，编译 SDK 36。使用 JDK 17 或兼容版本。

```powershell
cd android
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

本地配置文件不会提交。不配置云服务时可以离线使用。部署自己的云服务请参考 [Supabase 配置](docs/SUPABASE.md) 和 [数据库脚本](docs/supabase/schema.sql)。云端恢复仅限已成功同步的数据。

## 构建正式版本

在本机为当前进程设置环境变量 `SHIGUANG_KEYSTORE`（PKCS12 密钥库的绝对路径）和 `SHIGUANG_STORE_PASSWORD`（密钥库密码）。签名别名为 `shiguang`。未提供密钥库时只生成未签名的发布包。后续更新必须保管并沿用原签名。

```powershell
cd android
.\gradlew.bat --no-daemon --no-configuration-cache :app:assembleRelease :app:bundleRelease
```

请勿提交签名私钥、密码、用户数据或本机配置。根目录的 React/Vite 文件为[早期网页原型](README.web-prototype.md)，安卓应用不依赖该原型。
