# 拾光 · Supabase 接入说明

这份文档只讲一件事：**你要在 Supabase 控制台点哪些地方**，以及客户端已经替你做好了什么。
代码已经写完并通过编译与单元测试；缺的只有你控制台里的一个项目、两条配置值和一次 SQL 执行。

方案的范围（按需求固定）：

- 云端只有 Supabase：Auth（邮箱 + 密码）+ Postgres（记录与设置）+ Storage（附件）。
- 不自建服务器、不写独立后端、没有微信／QQ／手机号登录、没有应用锁。
- 客户端只保存 **Project URL** 与 **anon key**。`service_role` key 永远不进客户端。
- 默认用邮箱验证码登录，首次验证后创建账号。已有账号仍可选择密码登录。

---

## 一、控制台要做的事（约 10 分钟）

### 1. 建项目

1. 打开 <https://supabase.com/dashboard>，新建项目。
2. 区域建议选 **Southeast Asia (Singapore)** 或 **Northeast Asia (Tokyo)**：离中国大陆最近，握手延迟最低。
3. 记下数据库密码（客户端用不到，但重置要它）。

### 2. 打开邮箱 + 密码登录

1. **Authentication → Providers → Email**：确认 Email 已启用。
2. **Authentication → Providers → Email → Confirm email**：**保持开启**。这是「邮箱是不是本人的」
   唯一的验证；关掉就等于谁都能用别人的邮箱注册。
3. **Authentication → Emails** 的 Confirm signup 和 Magic link or OTP 都需要 `{{ .Token }}`。
   注册使用 [email-code.html](supabase/email-code.html)，保留确认链接兼容旧版本。登录使用 [login-code.html](supabase/login-code.html)，仅显示验证码。Recovery 单独配置。
4. **Authentication → URL Configuration**：把 **Site URL** 设成 `https://你的项目.supabase.co`
   （默认值即可），客户端不做深链接，所以不需要自定义 scheme。
5. （可选）**Authentication → Providers → Email → Minimum password length**：客户端按 8 位检查，
   这里也设 8 保持一致。

### 3. 配置发信方式（重要）

默认使用的是 Supabase 的共享 SMTP：

- 有速率限制（免费项目大约每小时几封，超了接口返回 429，注册与重置密码的信都发不出）；
- 发给 QQ 邮箱／163 邮箱时常进垃圾箱。

**建议**改成自己的 SMTP（Authentication → Emails → SMTP Settings）：

| 服务 | 适用 | 备注 |
|---|---|---|
| Resend（免费 3000 封/月） | 海外收件为主 | 配置 5 分钟，需验证发信域名 |
| Amazon SES | 量大、便宜 | 需申请出沙箱 |
| 阿里云邮件推送 / 腾讯云 SES | 国内收件为主 | 要备案域名，但 QQ/163 送达率最好 |

发信域名记得配好 **SPF + DKIM + DMARC**，否则 Gmail 会直接拒收。

### 4. 执行 SQL（建表、策略、函数、附件桶）

打开 **SQL Editor**，把仓库里的 [`docs/supabase/schema.sql`](supabase/schema.sql) 整段粘贴执行。

它会一次做完这些事（可重复执行）：

- `public.records`：一人一条记录一行，`doc` 是客户端生成的 JSON；
- `public.settings`：外观与每日提醒，一人一行；
- `rev` 序列 + 触发器：**服务端自增的同步游标**（不用设备时间，设备时钟可以随便改）；
- `sync_push(jsonb)`：一次判完一批写入的冲突，返回 `accepted` / `rejected`；
- 两张表的 RLS 策略：`user_id = auth.uid()`，跨用户读写直接被数据库拒绝；
- Storage 私有桶 `attachments`（单文件上限 20MB）与四条策略：
  只能读写 `attachments/{自己的 uid}/…`。

### 5. 把两条配置写进本机

**Project Settings → API** 复制两个值：

- `Project URL`，形如 `https://abcdefghijkl.supabase.co`
- `anon` / `public` key（一长串 JWT）

写进 `android/local.properties`（这个文件不进 git）：

```properties
supabase.url=https://abcdefghijkl.supabase.co
supabase.anon.key=eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...
```

然后重新构建安装：

```powershell
cd D:\shiguang-cc\android
.\gradlew.bat assembleDebug
adb install -r -t app\build\outputs\apk\debug\app-debug.apk
```

没有填这两行时，设置页会显示「云同步还没有接入（缺少后端配置）」，登录按钮不出现——
**不会出现「点了登录但什么也没发生」的假成功**。

### 6. 千万不要做的事

- 不要把 `service_role` key 写进客户端、`local.properties`、日志或导出备份：它能绕过全部 RLS。
- 不要在 SQL Editor 里 `disable row level security`：那会让所有登录用户看到彼此的数据。
- 不要把桶改成 public：附件是私人照片与录音。

---

## 二、客户端已经做好了什么

### 分层（Compose 页面不认识 Supabase）

```
ui/settings/AccountCard.kt        ← 只认识 SyncController
        │
data/sync/SyncCenter.kt           ← 登录状态、进度、错误分类（CloudSyncCenter）
        │
data/sync/SyncEngine.kt           ← 同步顺序与冲突处理，只认识三个接口
        │
   CloudAuth / CloudStore / CloudFiles
        │
data/sync/supabase/               ← 唯一知道 Supabase 的一层
   SupabaseAuth      /auth/v1/signup、/auth/v1/token（password / refresh_token）、/auth/v1/logout、/auth/v1/recover
   SupabaseStore     /rest/v1/records（GET，游标 rev）、/rest/v1/rpc/sync_push
   SupabaseFiles     /storage/v1/object/attachments/{uid}/{name}
   SupabaseSettings  /rest/v1/settings
```

换后端时只改 `AppContainer` 里的组装，界面与引擎一行不动。

### 邮箱验证码
向 `POST /auth/v1/otp` 提交 email、create_user=true，收到验证码后向 `POST /auth/v1/verify` 提交 email、token 和 type=email。登录验证码按字符串处理，不写入备份或日志。

### 备用登录（邮箱 + 密码）

1. 注册：`POST /auth/v1/signup`（`email` / `password`）。项目开了「Confirm email」时这次不返回令牌，
   客户端会提示「注册成功，去邮箱点一下确认链接」。
2. 登录：`POST /auth/v1/token?grant_type=password`。
3. 忘了密码：`POST /auth/v1/recover`，Supabase 发重置邮件（点链接在网页上改密码，客户端不碰）。
4. 返回的 access / refresh token **只**写进 Android Keystore 加密的 `sync-session` 偏好文件；
   过期前 60 秒自动刷新，刷新失败就当作未登录并清空。
5. 退出登录：调 `/auth/v1/logout` 后清空本地会话；**本机记录一条都不删**。

密码由 Supabase Auth 存储与哈希（bcrypt），客户端只在登录那一瞬把明文放进请求体：
不写 Room、不写偏好、不打日志、不进备份、不在界面回显（输入框是圆点）。
密码长度在本地先按 8–72 位检查（72 是 bcrypt 的上限，超了会被静默截断）。

### 同步（一次完整往返）

1. 换了账号且用户没确认 → 抛 `NeedsConfirmation`，一条数据都不动。
2. 首次登录 → 先在本机 `files/sync-snapshots/` 留一份完整备份，再开始合并。
3. **先拉后推**：`GET /rest/v1/records?rev=gt.{cursor}`，逐条按冲突策略应用。
   先拉才知道「两边都改过」；只推的话看不到云端那份，报不出冲突。
4. 本机改过的推送（每批 200 条）；云端更晚的会被 `sync_push` 拒绝并带回云端版本，本机采用它。
5. 附件：先补下本机缺的，再把没传过的传上去（`attachments/{uid}/{name}`）。
6. 设置：云端更晚则采用云端，否则本机改过就上传。
7. 记账：时间、条数、冲突分类写进 `sync-journal`，设置页据此显示。

### 冲突与删除

| 情形 | 结果 | 设置页怎么说 |
|---|---|---|
| 只有本机改过 | 上传 | 不报冲突 |
| 只有云端改过 | 采用云端 | 不报冲突 |
| 两边都改过 | `updatedAt` 晚的赢 | 「保留本机 N 条」/「采用云端 N 条」 |
| 时间完全相同、内容不同 | 保留本机，并靠服务端文本序裁决保证收敛 | 记一条冲突 |
| 云端删了、本机没改 | 本机移进「最近删除」 | 「云端删除 N 条」 |
| 云端删了、本机之后又改 | 保留本机并重新上传 | 「本机改动晚于删除 N 条」 |
| 本机删了、云端后来改了 | 恢复云端版本 | 「采用云端 N 条」 |

删除永远以墓碑（`doc.deletedAt`）同步，行不真删——否则离线设备下次同步会把旧副本传回来，
删掉的记录就复活了。

### 后台同步

WorkManager（`SyncWorker`）在网络可用时运行，12 小时一次的定期任务兜底；
登录成功、点「立即同步」、打开应用各触发一次。网络与磁盘都在 IO 线程，主线程只更新状态。

---

## 三、验收怎么做

1. **未登录**：飞行模式下照常记录、编辑、删除、导出、导入。
2. **登录**：设置页 → 账户与云同步 → 输入邮箱 → 收码 → 登录；显示 `wr***@qq.com` 与「刚刚同步」。
3. **卸载重装**：`adb uninstall com.shiguang.app`（只在测试机上）→ 重装 → 同一邮箱登录 → 记录、计划、附件全部回来。
4. **断网写入**：飞行模式新建一条随笔 → 关飞行模式 → 等几秒或点「立即同步」→ 云端出现这一条。
5. **两台设备**：A 改一条、B 也改同一条 → 各自同步 → 后改的赢，设置页显示冲突条数。
6. **删除同步**：A 删一条 → 同步 → B 同步 → B 上也消失（进「最近删除」，可找回）。
7. **退出登录**：确认对话框里说明「只清除登录状态」；退出后本机记录仍在，未登录状态完全可用。

### 已知限制

- Supabase 在中国大陆的可达性一般（域名未备案、跨境链路），首次握手可能要几秒；
  这是选择托管方案的代价，不是客户端缺陷。离线优先保证「不通也能记」。
- 免费项目的 Auth 发信速率很低，真实使用请配自己的 SMTP。
- 附件目前单文件上限 20MB（桶限制），与录音长度相关。

---

## 四、排错

| 现象 | 原因 | 处理 |
|---|---|---|
| 设置页一直显示「云同步还没有接入」 | `local.properties` 没写或没重新构建 | 填两条值后 `assembleDebug` 重装 |
| 点「登录」报 400 / `Invalid login credentials` | 邮箱没注册、密码错，或邮箱还没点确认链接 | 先「创建账号」，或去邮箱点确认；再不行点「忘记密码」 |
| 注册后立刻登录报 `Email not confirmed` | 项目开着 Confirm email，用户没点邮件里的链接 | 去邮箱点确认；或临时关掉 Confirm email（不推荐） |
| 重置密码的邮件也不来 | SMTP 限额或被判垃圾邮件 | 配自定义 SMTP（见第三节） |
| 登录成功但同步报 `401` | anon key 写错，或 token 过期刷新失败 | 核对 key；重新登录 |
| 同步报 `403` / `new row violates row-level security` | `schema.sql` 没执行完整 | 重跑一遍 SQL |
| 附件上传 403 | Storage 策略没建，或桶不是 private | 重跑 SQL 的 Storage 段 |
| 附件上传 413 | 单文件超 20MB | 调大桶的 `file_size_limit` |

---

## 五、文件清单（这次新增或改动的）

| 文件 | 作用 |
|---|---|
| `docs/supabase/schema.sql` | 建表、`sync_push`、RLS、Storage 策略 |
| `data/sync/supabase/SupabaseConfig.kt` | 读 `BuildConfig` 里的 URL 与 anon key |
| `data/sync/supabase/SupabaseHttp.kt` | `HttpURLConnection` 传输层与错误归类 |
| `data/sync/supabase/TokenVault.kt` | 会话模型与加密存取（只有它碰令牌） |
| `data/sync/supabase/KeystoreSecretStore.kt` | Android Keystore AES/GCM 实现 |
| `data/sync/supabase/SupabaseAuth.kt` | 邮箱密码登录、注册、找回密码、刷新、退出 |
| `data/sync/supabase/SupabaseStore.kt` | 记录拉取与 `sync_push` |
| `data/sync/supabase/SupabaseFiles.kt` | 附件上传下载 |
| `data/sync/supabase/SupabaseCloud.kt` | 三者的组装入口 + 设置读写 |
| `data/sync/SyncSettings.kt` | 「必要设置」的文档格式与合并规则 |
| `domain/sync/EmailAddress.kt` | 邮箱规范化与脱敏 |
| `ui/settings/AccountCard.kt` | 设置页的账户卡片 |
