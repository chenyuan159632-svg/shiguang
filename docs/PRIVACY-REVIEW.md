# 拾光隐私审查

> 2026-11-14，阶段 10。对象：`main` 上的 `f3b7a63` 之后的代码与合并后的 debug 清单（`processDebugMainManifest`）。
> 原则：记录默认只在这台手机上；离开手机只有两条路——用户自己导出备份，或用户主动登录云同步。

## 结论

不登录时仍然没有把记录送出手机的路径（网络权限在，但不发起任何请求）。登录后会上传全部记录与随笔附件，走的是用户自己的账号；见「云同步」。有三处值得留意，见文末「建议」。

## 逐项

### 网络
- 清单里有 `INTERNET` 与 `ACCESS_NETWORK_STATE`，**只为云同步**。代码里唯一的网络实现在 `data/sync/supabase/`（`SupabaseAuth` / `SupabaseStore` / `SupabaseFiles`，都用 `HttpURLConnection`），目标只有一个主机：用户自己的 Supabase 项目；没有第三方统计、广告或推送 SDK。
- 没有配置 Supabase（`local.properties` 里没有 `supabase.url` / `supabase.anon.key`）时，`AppContainer` 组装的是 `UnconfiguredCloud`，所有调用直接抛「未配置」，界面不显示登录按钮，一个请求都不会发。
- 没有登录时：不发请求、不用流量、不碰网络状态。后台同步任务在没登录时立即返回 success，不重试。
- `androidx.work` 会在系统里登记一个带「有网」约束的任务，这是系统调度，不是网络请求。
- 唯一与外部相关的是依赖库自带的 `androidx.emoji2` 初始化器：手机上有 Google Play 服务时，它可能向 Play 服务请求表情字体。请求里没有任何记录内容，由 Play 服务去下载，不是拾光联网。见建议 1。

### 权限（共 8 个，都是功能本身需要的）
| 权限 | 用在哪里 | 何时询问 |
|---|---|---|
| `RECORD_AUDIO` | 随笔录音 | 第一次点「录音」时由系统询问；拒绝后不能录 |
| `POST_NOTIFICATIONS` | 每日提醒 | 第一次打开提醒时（Android 13 起）；拒绝则提醒保持关闭 |
| `RECEIVE_BOOT_COMPLETED` | 开机后重新排好提醒 | 不询问（普通权限） |
| `INTERNET` | 云同步（登录后才用） | 不询问（普通权限） |
| `ACCESS_NETWORK_STATE` | 判断有没有网、联网后自动同步 | 不询问（普通权限） |
| `WAKE_LOCK` | 后台同步任务执行时短暂持有（`androidx.work` 自带） | 不询问（普通权限） |
| `FOREGROUND_SERVICE` | 后台同步在系统严格限制时以短时前台服务完成（`androidx.work` 自带） | 不询问（普通权限） |
| `com.shiguang.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | Android 13 起运行时注册广播的内部保护（构建工具自动生成） | 不询问；只授予本应用自己 |

没有相机、存储、位置、通讯录等权限：拍照交给系统相机，选图用系统照片选择器，备份位置用系统文件选择器（SAF），都由用户逐次决定。后三个权限是引入 `androidx.work` 后台同步时由依赖库并进清单的，记在这里以免下次审查时被当成「偷偷加的权限」。

### 对外公开的组件
- `MainActivity`：桌面图标入口。
- `ReminderRescheduleReceiver`：接收开机、改时间、改时区的系统广播，只做一件事——按设置重排提醒；别的应用即使发来也只会让提醒重排一次。
- `ProfileInstallReceiver`（依赖库）：需要 `DUMP` 权限，只有系统能调用。
- 只在 debug 包里出现：`PreviewActivity`、`ComponentActivity`（界面预览与测试用），正式包里没有。
- 不公开：附件的 `FileProvider`、提醒闹钟的 `ReminderReceiver`、Room 的内部服务。

### 数据存放
| 内容 | 位置 | 系统备份 / 换机迁移 |
|---|---|---|
| 记录 | 私有目录 `databases/shiguang.db` | 排除 |
| 照片与录音 | 私有目录 `files/attachments/`，文件名为随机 UUID | 排除 |
| 偏好设置（字号、深浅色、提醒、上次导出、隐藏最近任务） | 私有 `shared_prefs/settings.xml` | 排除 |
| 同步记账（上次同步时间、游标、冲突条数、每条记录同步到哪一版） | Room 的 `sync_state` / `attachment_sync` + 私有 `shared_prefs/sync-journal.xml` | 排除 |
| 首次同步前的本机快照 | 私有目录 `files/sync-snapshots/`（ZIP，保留最近 3 份） | 排除 |
| 导入时暂放的附件 | 私有缓存 `cache/import-attachments/`，确认或下次导入时清空 | 排除 |

`allowBackup="false"`，`data_extraction_rules` 与 `backup_rules` 把 root / file / database / sharedpref / external 全部排除。

### 云同步
- 后端是 Supabase（Auth + Postgres + Storage），由 Supabase 托管；用户需要自己建一个项目并把 URL 与 anon key 填进 `android/local.properties`。不需要自建服务器，也没有第三方统计。
- 只有用户主动登录后才上传。上传范围：全部记录（计划、灵光、情绪、随笔、金句及其父子关联、感想、备注）、随笔附件，以及同步所需的版本时间戳。
- 路径按用户隔离：记录在 `records` 表里以 `(user_id, id)` 为主键，附件在 Storage 的 `attachments/{uid}/{文件名}`。行级安全策略要求 `user_id = auth.uid()`，附件策略要求路径第一段等于 `auth.uid()`，别人读不到也写不进。
- 密码、令牌、私钥、服务端密钥一律不进 Room、不进普通 SharedPreferences、不进日志、不进导出备份、不进界面（密码只在登录的那一次请求里，用完即丢）。**会话令牌只存在 Android Keystore 加密的 `shared_prefs/sync-session.xml` 里**；`service_role` key 只属于服务端，客户端只有公开的 anon key。界面只显示脱敏邮箱（`wr***@qq.com`）。
- 退出登录只清登录态，**本机记录一条不删**（界面上先确认再退出）；云端记录保留，同一邮箱重新登录可取回。
- 换账号时不会自动把本机记录传到新账号，要先在设置页确认。
- 导出备份的语义没有变：仍是本地明文 ZIP，与云端无关，不包含任何登录信息。
- 删除同步用墓碑（只记 id、日期、时间），不保留被删内容。
- 数据出境：Supabase 项目默认托管在中国大陆以外（新加坡 / 东京等），登录后记录与附件会存到境外服务器。这一点必须让用户知道——设置页的登录入口写明了「登录会把记录同步到云端」，文档与隐私说明都按此表述。
- 导出备份的语义没有变：仍是本地明文 ZIP，与云端无关，不包含任何登录信息。
- 删除同步用墓碑（只记 id、日期、时间），不保留被删内容。

### 与其他应用的交接
- 拍照：`FileProvider` 只开放 `attachments/` 目录，而且只把**这一张新建的空文件**按次授权给相机写入；相机拿不到其他照片和记录。
- 选图：系统照片选择器只把用户选中的照片交给拾光，拾光复制一份原图后不再持有原图权限。
- 导出：用户在系统文件选择器里选位置；备份是**明文** ZIP，设置页明确提示「没有加密」。
- 分享随笔（2026-11-05 加入，用户确认）：随笔编辑器 ⋯ →「分享这篇」，用系统分享面板发出标题与正文的**纯文字**，不带照片与录音；只在用户点了之后发生，去向由用户在系统面板里选。这是除导出与云同步外唯一让内容离开手机的入口。

### 会显示在应用外的内容
- 每日提醒的通知只有固定文字「今天过得怎么样？来拾光记一笔吧。」，不含任何记录，锁屏上也一样。
- 「最近任务」里的拾光缩略图会显示当时的页面内容（没有设置 `FLAG_SECURE`）。见建议 2。

### 日志
代码里没有 `Log`、`println`、`printStackTrace`；出错时界面只显示一句说明，不把记录写进系统日志。同步失败也只在设置页显示一句原因（离线 / 未配置 / 登录失效…），不打印请求内容或记录内容。

### 测试
设备测试只用内存数据库与临时目录；测试运行器禁止打开正式数据库，并在每次运行前后核对它的三个文件，输出「正式数据库检查」一行。

## 建议

1. **去掉 emoji2 初始化器**（已做）：清单里用 `tools:node="remove"` 移除了 `EmojiCompatInitializer`，合并后的清单里已经没有它，不再碰 Play 服务；表情用系统自带字体显示。
2. **「最近任务」里隐藏内容**（已做）：设置 →「隐私与安全」里的开关，默认关；打开后窗口带 `FLAG_SECURE`，缩略图为空白，也不能截屏、录屏。
3. **正式包不可调试**（发布时自动生效，需要知道）：签名的 release 包不是 debuggable，`adb run-as` 读不到私有数据。这对隐私更好，但从那以后**只能用应用里的「导出备份」备份**，之前那种用 adb 拉取数据库副本的方法不再可用。
