package com.shiguang.app.data.sync

import com.shiguang.app.data.attachments.AttachmentStore
import com.shiguang.app.domain.record.RecordMeta
import com.shiguang.app.domain.record.SparkRecord
import com.shiguang.app.domain.sync.Account
import com.shiguang.app.domain.sync.CloudException
import com.shiguang.app.domain.sync.CloudFailure
import com.shiguang.app.domain.sync.maskedEmail
import com.shiguang.app.domain.time.FixedClock
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Instant
import java.time.LocalDate

/**
 * 账户层的约定：没登录不发请求、登录后才同步、同步失败不影响登录、
 * 退出登录一条本机记录都不动（验收标准里明确要求的一条）。
 */
class SyncCenterTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val instant = Instant.parse("2026-10-26T10:00:00Z")
    private val clock = FixedClock(instant)
    private val account = Account("uid-1", "writer@qq.com")

    private fun spark(id: String = "s1") = SparkRecord(
        RecordMeta(id, instant, instant, LocalDate.of(2026, 10, 26)),
        "一句话",
    )

    private class Rig(
        val records: MemoryRecords,
        val journal: MemoryJournal,
        val cloud: MemoryCloud,
        val auth: MemoryAuth,
        val scheduler: RecordingScheduler,
        val center: CloudSyncCenter,
    )

    private fun rig(signedIn: Boolean = true): Rig {
        val records = MemoryRecords(listOf(spark()))
        val journal = MemoryJournal()
        val cloud = MemoryCloud()
        val auth = MemoryAuth(if (signedIn) account else null)
        val scheduler = RecordingScheduler()
        val store = AttachmentStore(File(temp.root, "attachments"), File(temp.root, "staging"))
        val engine = SyncEngine(records, journal, cloud, MemoryFiles(), store, clock, NoSnapshot)
        return Rig(records, journal, cloud, auth, scheduler, CloudSyncCenter(auth, engine, journal, scheduler))
    }

    @Test
    fun signOutKeepsEveryLocalRecordAndTheSyncBookkeeping() = runBlocking {
        val rig = rig()
        rig.center.syncNow()
        assertEquals(1, rig.cloud.items.size)

        rig.center.signOut()

        assertEquals(listOf("s1"), rig.records.snapshot.map { it.meta.id })
        assertTrue(rig.records.trashedRecords.isEmpty())
        // 账本留着，重新登录同一账号可以接着同步（也保住了删除墓碑的知识）。
        assertEquals("uid-1", rig.journal.meta().uid)
        assertEquals(1, rig.scheduler.cancelled)
        assertNull(rig.center.state.value.account)
        assertFalse(rig.center.state.value.running)
    }

    @Test
    fun syncWithoutLoginAsksToSignInFirst() = runBlocking {
        val rig = rig(signedIn = false)
        try {
            rig.center.syncNow()
            throw AssertionError("没有登录时不该同步")
        } catch (e: CloudException) {
            assertEquals(CloudFailure.Unauthorized, e.failure)
        }
        assertTrue(rig.cloud.items.isEmpty())
    }

    @Test
    fun signInLowercasesTheAddressAndRejectsWhatIsNotAnEmail() = runBlocking {
        val rig = rig(signedIn = false)
        rig.center.signIn("  Writer@QQ.com ", MemoryAuth.PASSWORD)
        assertEquals(listOf("writer@qq.com"), rig.auth.attempted)

        try {
            rig.center.signIn("12345", MemoryAuth.PASSWORD)
            throw AssertionError("没有 @ 不是邮箱")
        } catch (e: CloudException) {
            assertEquals(CloudFailure.InvalidEmail, e.failure)
        }
        // 密码为空在本地就拦下，不发请求。
        try {
            rig.center.signIn("writer@qq.com", "")
            throw AssertionError("空密码不该发出去")
        } catch (e: CloudException) {
            assertEquals(CloudFailure.WeakPassword, e.failure)
        }
        assertEquals(1, rig.auth.attempted.size)
    }

    @Test
    fun signingUpWithATooShortPasswordNeverLeavesThePhone() = runBlocking {
        val rig = rig(signedIn = false)
        try {
            rig.center.signUp("writer@qq.com", "1234")
            throw AssertionError("密码太短不该发出去")
        } catch (e: CloudException) {
            assertEquals(CloudFailure.WeakPassword, e.failure)
        }
        assertTrue(rig.auth.attempted.isEmpty())
        assertNull(rig.center.state.value.account)
    }

    @Test
    fun signingUpWithoutConfirmationSignsInAndSyncsRightAway() = runBlocking {
        val rig = rig(signedIn = false)
        val started = rig.center.signUp("writer@qq.com", MemoryAuth.PASSWORD)

        assertTrue(started)
        assertEquals("wr***@qq.com", maskedEmail(rig.center.state.value.account?.email.orEmpty()))
        assertEquals(listOf("s1"), rig.cloud.items.keys.toList())
    }

    @Test
    fun signingUpWithConfirmationLeavesNoSessionUntilTheEmailIsOpened() = runBlocking {
        val rig = rig(signedIn = false)
        rig.auth.signUpNeedsConfirmation = true

        val started = rig.center.signUp("writer@qq.com", MemoryAuth.PASSWORD)

        assertFalse(started)
        assertNull(rig.center.state.value.account)
        assertTrue(rig.cloud.items.isEmpty())
    }

    @Test
    fun aPasswordResetOnlyAsksForTheMailAndStaysSignedOut() = runBlocking {
        val rig = rig(signedIn = false)
        rig.center.sendResetEmail("  Writer@QQ.com ")

        assertEquals(listOf("writer@qq.com"), rig.auth.resetSent)
        assertNull(rig.center.state.value.account)
        assertTrue(rig.cloud.items.isEmpty())
    }

    @Test
    fun signingInSyncsRightAway() = runBlocking {
        val rig = rig(signedIn = false)
        rig.center.signIn("writer@qq.com", MemoryAuth.PASSWORD)

        // 界面上只显示脱敏后的地址，用户仍能认出是自己的邮箱。
        assertEquals("wr***@qq.com", maskedEmail(rig.center.state.value.account?.email.orEmpty()))
        assertEquals(listOf("s1"), rig.cloud.items.keys.toList())
        assertNotNull(rig.center.state.value.lastSyncAt)
        assertNull(rig.center.state.value.failure)
    }

    @Test
    fun aFailedSyncStillCountsAsSignedInAndSaysWhy() = runBlocking {
        val rig = rig(signedIn = false)
        rig.cloud.failWith = CloudException(CloudFailure.Offline, "没网")

        rig.center.signIn("writer@qq.com", MemoryAuth.PASSWORD)

        assertNotNull(rig.center.state.value.account)
        assertEquals(CloudFailure.Offline, rig.center.state.value.failure)
        assertEquals(listOf("s1"), rig.records.snapshot.map { it.meta.id })
    }
}
