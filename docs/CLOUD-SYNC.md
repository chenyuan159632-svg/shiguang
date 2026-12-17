# 拾光 · 云同步架构

这份文档讲**代码是怎么组织的**：同步顺序、冲突规则、本地记账、后台任务。
云端需要在控制台点什么，见 [`SUPABASE.md`](SUPABASE.md)。

## 一句话

记录永远先在 Room 里；云同步是**另一个能连上 Supabase 的搬运工**，它不知道任何 UI，
UI 也不知道 Supabase。没登录、没网、后端没配，搬运工就不工作，应用照常可用。

## 分层

```
Compose（ui/settings/AccountCard.kt）
   │  只认识 SyncController：读状态、点按钮
   ▼
data/sync/SyncCenter.kt（CloudSyncCenter）
   │  登录态、进度、错误分类、串行化（Mutex）
   ▼
data/sync/SyncEngine.kt
   │  同步顺序、冲突处理、附件、记账；只认识三个接口
   ├── CloudAuth   （登录）
   ├── CloudStore  （记录：pull / push）
   └── CloudFiles  （附件：upload / download）
        ▲
        │  唯一知道后端的实现
   data/sync/supabase/*
```

没有配置时 `AppContainer` 组装的是 `UnconfiguredCloud`：每个方法都抛
`CloudFailure.NotConfigured`，界面据此显示「还没有接入」，**不会假装成功**。

## 一次同步的顺序

顺序是固定的，每一步都能单独测：

1. **换账号确认**：本机同步过账号 A，现在登录了 B，且用户没确认 → 抛
   `NeedsConfirmation`，一条数据都不动。用户确认后清空同步账本再按 B 重来。
2. **首次留底**：账号第一次同步前，先在 `files/sync-snapshots/` 拍一份完整备份
   （复用导出逻辑，`PrivateSnapshot`），保留最近 3 份。
3. **先拉后推**：`pull` 拿云端变化，逐条 `ConflictPolicy.decide` 应用。
   先拉是为了知道「两边都改过」；只推的话看不到云端那份，冲突就永远报不出来。
4. **推送**：本机改过的发上去，本机删掉的发墓碑。每批 200 条。
   云端更晚的会被拒绝并带回云端版本，本机采用它并记一条冲突。
5. **附件**：先补下本机缺的，再把没传过的传上去。
6. **设置**：外观、字号、每日提醒（一人一份，晚改的赢）。
7. **记账**：时间、条数、冲突分类写进 `sync-journal`（SharedPreferences），设置页读它。

## 冲突规则（`domain/sync/ConflictPolicy.kt`，纯函数）

以 `updatedAt` 为基础，删除用墓碑时间参与同一套比较：

| 本机 | 云端 | 结果 | 是否算冲突 |
|---|---|---|---|
| 没变化 | 没变化 | 不动 | 否 |
| 改过 | 没变化 | 上传 | 否 |
| 没变化 | 改过 | 采用云端 | 否 |
| 改过 | 改过，云端更晚 | 采用云端 | 是（采用云端） |
| 改过 | 改过，本机更晚 | 上传 | 是（保留本机） |
| 改过 | 改过，时间相同内容不同 | 保留本机；服务端按文本序收敛 | 是 |
| 没有这条 | 云端已删 | 不动 | 否 |
| 本机这条更晚 | 云端已删（更早） | 保留本机并重新上传 | 是（保留本机） |
| 本机这条更早或相同 | 云端已删（更晚） | 移进「最近删除」 | 本机改过才算 |

「用户能看到采用了什么结果」：设置页按四类结果分别显示条数
（保留本机 / 采用云端 / 云端删除 / 保留本机但覆盖了删除），只报条数，不显示内容。

## 删除为什么必须有墓碑

一条记录被 A 删掉后，B 若离线，B 手里还有旧副本。下次 B 同步时如果只是「B 有、云端没有 → 上传」，
删掉的记录就复活了。所以：

- 云端不真删行，只把 `doc.deletedAt` 写上（墓碑），`rev` 照样推进，B 拉得到；
- B 的本地账本记下「云端已删这个时间」，之后不会再把它当新记录上传；
- 本机删除的时间精确值没单独记，用「最后一次同步时间」当下限，偏保守但不会误删新改动。

## 游标为什么用服务端的 `rev`

设备时钟不可信：用户可以改系统时间，两台手机也可能差几分钟。
拿客户端 `updatedAt` 当游标，时钟慢的那台会漏掉别人的新记录（而且是静默漏）。
所以服务端每条记录有自增 `rev`（每次写入由触发器推进），客户端只记「拉到哪个 rev」。

## 本地记账（`sync_state` / `attachment_sync` / `sync-journal`）

数据库第 6 版加了两张表：

- `sync_state(id, synced_updated_at, remote_deleted_at, synced_at)`：每条记录「云端已知状态」；
- `attachment_sync(name, uid, bytes, uploaded_at)`：哪些附件已经传过。

外加 `shared_prefs/sync-journal.xml`：账号 uid、游标、上次同步时间、条数、错误分类。
**刻意不存手机号或邮箱之外的任何身份信息，也不存令牌**——令牌只在 Keystore 加密的
`sync-session` 里。

## 什么时候同步

- 登录成功后立刻一次；
- 点「立即同步」；
- 打开应用（`housekeeping()`）；
- WorkManager：网络可用时的一次性任务 + 12 小时定期任务兜底。

全部在 IO 线程，主线程只收状态。失败分类见 `CloudFailure`：离线、未授权、限流、
配额、服务不可用、需要确认…… 每种给不同的下一步，不一律说「失败了」。

## 测试

- 纯逻辑：`ConflictPolicyTest`（13 例）、`SyncEngineTest`（14 例，含删除不复活、
  两边都改、换账号确认、附件往返）、`CloudCodecTest`（10 例）、`EmailAddressTest`（7 例）、
  `SyncSettingsCodecTest`（5 例）。
- 网络约定：`SupabaseAuthTest`（8 例）、`SupabaseStoreTest`（5 例），用假传输层断言
  请求长什么样、错误怎么归类，不发真实请求。
- 迁移：`MigrationTest.v5To6_addsEmptySyncTables_andKeepsRecords`。
- 界面：`AccountCardTest`（假 `SyncController`，不碰网络）。

## 以后要换后端

只改两处：写一个实现 `CloudAuth` / `CloudStore` / `CloudFiles` 的类，改 `AppContainer`
里的组装。引擎、账本、界面、迁移都不动。
