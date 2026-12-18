package com.shiguang.app.domain.sync

import com.shiguang.app.domain.record.Record
import java.time.Instant

/** 已登录的账号。[uid] 是云端给的用户标识，记录与附件都按它隔离；[email] 只用于显示与辨认。 */
data class Account(val uid: String, val email: String)

/**
 * 云端的一条记录，两种形态互斥：
 * - 有内容：[record] 不为空，[deletedAt] 为空；
 * - 删除标记（墓碑）：[record] 为空，[deletedAt] 是删除发生的时间。
 *
 * 删除必须留下墓碑：否则一台设备离线时留下的旧副本，会在下次同步时把已经删掉的记录「复活」。
 */
data class CloudRecord(
    val id: String,
    val record: Record? = null,
    val deletedAt: Instant? = null,
) {
    init {
        require((record == null) != (deletedAt == null)) { "云端记录要么有内容，要么是删除标记" }
        if (record != null) require(record.meta.id == id) { "云端记录的 id 与内容不一致" }
    }

    /** 这一条在云端最后一次变动的时间：改过是 updatedAt，删掉是 deletedAt。 */
    val changedAt: Instant get() = record?.meta?.updatedAt ?: deletedAt!!

    companion object {
        fun of(record: Record) = CloudRecord(record.meta.id, record, null)

        fun deleted(id: String, at: Instant) = CloudRecord(id, null, at)
    }
}

/** 一页云端变化。[cursor] 留给下一次拉取；为空表示已经到最新。 */
data class CloudPull(val records: List<CloudRecord>, val cursor: String? = null)

/** 被云端拒绝的一条：云端已有更新的版本，[cloud] 是那一条。把云端版本发回来，本机据此采用。 */
data class PushRejection(val id: String, val cloud: CloudRecord)

/** 一次推送的结果：写进去的 id，以及被拒绝的少数。 */
data class CloudPush(val accepted: List<String>, val rejected: List<PushRejection> = emptyList())

/**
 * 云同步可能失败的原因。界面按它给一句能看懂的话，不同原因给不同的下一步，
 * 不把一切都显示成「失败了」。认证与同步共用这一套取值。
 */
enum class CloudFailure {
    /** 还没有接入云服务（缺少配置或密钥）。 */
    NotConfigured,

    /** 没有网络，或请求超时；稍后自动重试。 */
    Offline,

    /** 登录已失效（换了账号、令牌过期），需要重新登录。 */
    Unauthorized,

    /** 邮箱格式不对。 */
    InvalidEmail,

    /** 邮箱或密码不对；不区分是哪一项，免得帮别人试出哪个邮箱注册过。 */
    InvalidCredentials,

    /** 注册了但还没点邮件里的确认链接。 */
    EmailNotConfirmed,

    /** 这个邮箱已经注册过，应该直接登录。 */
    EmailTaken,

    /** 密码太短。 */
    WeakPassword,

    /** 请求太频繁（连试密码、发信）。 */
    RateLimited,

    /** 云服务暂时不可用；稍后自动重试。 */
    Unavailable,

    /** 云端拒绝写入（例如超出配额）。 */
    QuotaExceeded,

    /** 本机已有别的账号同步过，需要用户确认是否上传到新账号。 */
    NeedsConfirmation,

    /** 云端缺少同步表或接口。 */
    MissingSchema,

    /** 其它没有分类的错误。 */
    Unknown,
}

/** 云同步失败。[failure] 给界面判断，[message] 只进日志，不直接显示给用户。 */
class CloudException(val failure: CloudFailure, message: String = "", cause: Throwable? = null) :
    Exception(message, cause)

/** 同一记录两边都动过时最终采用的结果；界面据此告诉用户发生了什么。 */
enum class ConflictResolution {
    /** 保留本机这一份，并上传覆盖云端。 */
    KeptLocal,

    /** 采用云端这一份，本机被覆盖。 */
    TookCloud,

    /** 云端已经删除，本机这一份也移进「最近删除」。 */
    DeletedLocal,

    /** 另一台设备删掉了，但本机改动更晚：保留本机并重新上传。 */
    KeptLocalOverDeletion,
}

/** 一次冲突：哪条记录、采用了谁。只带 id 与结果，不带记录内容。 */
data class Conflict(val id: String, val resolution: ConflictResolution)

fun List<Conflict>.countOf(resolution: ConflictResolution): Int = count { it.resolution == resolution }

/** 一次同步做完的结果。界面显示条数与冲突，日志与测试看全部字段。 */
data class SyncSummary(
    val at: Instant? = null,
    val pushed: Int = 0,
    val pulled: Int = 0,
    val deleted: Int = 0,
    val attachments: Int = 0,
    val conflicts: List<Conflict> = emptyList(),
) {
    val keptLocal: Int get() = conflicts.countOf(ConflictResolution.KeptLocal)
    val tookCloud: Int get() = conflicts.countOf(ConflictResolution.TookCloud)
    val deletedLocal: Int get() = conflicts.countOf(ConflictResolution.DeletedLocal)
    val keptOverDeletion: Int get() = conflicts.countOf(ConflictResolution.KeptLocalOverDeletion)
    val conflictCount: Int get() = conflicts.size
    val changed: Boolean get() = pushed > 0 || pulled > 0 || deleted > 0 || attachments > 0

    companion object {
        val Empty = SyncSummary()
    }
}

/**
 * 本机为某条记录记下的「云端已知状态」。两个字段互斥，都为空表示云端没有这一条。
 * - [syncedUpdatedAt]：云端那份内容的 updatedAt；
 * - [remoteDeletedAt]：云端那份删除标记的时间；
 * - [syncedAt]：最后一次成功确认的时间（本机删除的时间猜不出时，用它做墓碑时间的下限）。
 */
data class RecordMark(
    val syncedUpdatedAt: Instant? = null,
    val remoteDeletedAt: Instant? = null,
    val syncedAt: Instant? = null,
) {
    val known: Boolean get() = syncedUpdatedAt != null || remoteDeletedAt != null
}

/** 同步时对一条记录要做的动作。 */
enum class SyncAction {
    /** 两边已经一致，不用动。 */
    InSync,

    /** 把本机这一份传上去。 */
    Upload,

    /** 把「本机已删除」传上去（墓碑）。 */
    UploadDeletion,

    /** 采用云端这一份，覆盖本机。 */
    TakeCloud,

    /** 云端已删除，本机这一份移进「最近删除」。 */
    DeleteLocal,
}

/** 一次判断的结果：动作，以及两边都改过时要告诉用户的结果（没有冲突时为空）。 */
data class SyncOutcome(val action: SyncAction, val conflict: ConflictResolution? = null)
