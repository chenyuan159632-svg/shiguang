package com.shiguang.app.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import com.shiguang.app.R
import com.shiguang.app.data.sync.CloudAvailability
import com.shiguang.app.data.sync.SyncController
import com.shiguang.app.data.sync.SyncUiState
import com.shiguang.app.domain.record.AppClockForTest
import com.shiguang.app.domain.sync.Account
import com.shiguang.app.domain.sync.SyncSummary
import com.shiguang.app.ui.TestTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.Instant

/**
 * 设置页「账户与云同步」卡片：没接入、没登录、已登录三种样子，
 * 以及邮箱 + 密码登录、注册切换、退出登录确认。全部用假控制器，不碰网络，也不写任何真实账号。
 */
class AccountCardTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val clock = AppClockForTest()

    private fun text(id: Int): String = context.getString(id)
    private fun text(id: Int, vararg args: Any): String = context.getString(id, *args)

    private fun show(sync: SyncController) {
        compose.setContent {
            TestTheme {
                Column(androidx.compose.ui.Modifier.verticalScroll(rememberScrollState())) {
                    AccountCard(sync = sync, clock = clock)
                }
            }
        }
    }

    @Test
    fun codeLoginIsDefaultAndPreservesLeadingZero() {
        val sync = FakeSyncController(SyncUiState(availability = CloudAvailability.Ready))
        show(sync)
        compose.onNodeWithText(text(R.string.sync_login_open)).performClick()
        compose.onAllNodes(hasSetTextAction())[0].performTextInput("writer@qq.com")
        compose.onNodeWithText(text(R.string.sync_send)).performClick()
        compose.waitForIdle()
        compose.onAllNodes(hasSetTextAction())[1].performTextInput("012345")
        compose.onNodeWithText(text(R.string.sync_login_submit)).performClick()
        compose.waitForIdle()
        assertEquals("012345", sync.verifiedCode)
    }

    @Test
    fun withoutBackend_itSaysSo_andOffersNoLoginButton() {
        val sync = FakeSyncController(SyncUiState(availability = CloudAvailability.NotConfigured))
        show(sync)

        compose.onNodeWithText(text(R.string.sync_section)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.sync_intro)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.sync_not_configured)).assertIsDisplayed()
        compose.onAllNodesWithText(text(R.string.sync_login_open)).assertCountEquals(0)
    }

    @Test
    fun signedOut_needsAnEmailAndAPasswordBeforeItSignsIn() {
        val sync = FakeSyncController(SyncUiState(availability = CloudAvailability.Ready))
        show(sync)

        compose.onNodeWithText(text(R.string.sync_login_open)).assertIsDisplayed().performClick()
        compose.onNodeWithText(text(R.string.sync_use_password)).performClick()

        // 只有一个邮箱时登录按钮还是灰的：密码不能为空。
        compose.onAllNodes(hasSetTextAction())[0].performTextInput("writer@qq.com")
        compose.onNodeWithText(text(R.string.sync_login_submit)).assertIsNotEnabled()

        // 密码太短也拦住（本地就挡，不发请求）。
        compose.onAllNodes(hasSetTextAction())[1].performTextInput("short")
        compose.onNodeWithText(text(R.string.sync_login_submit)).assertIsNotEnabled()

        compose.onAllNodes(hasSetTextAction())[1].performTextInput("er1")
        compose.onNodeWithText(text(R.string.sync_login_submit)).assertIsEnabled().performClick()
        compose.waitForIdle()

        assertEquals(listOf("writer@qq.com" to "shorter1"), sync.signIns)
        compose.onNodeWithText(text(R.string.sync_signed_in)).assertIsDisplayed()
    }

    @Test
    fun thePasswordIsNeverShownInPlainText() {
        val sync = FakeSyncController(SyncUiState(availability = CloudAvailability.Ready))
        show(sync)

        compose.onNodeWithText(text(R.string.sync_login_open)).performClick()
        compose.onNodeWithText(text(R.string.sync_use_password)).performClick()
        compose.onAllNodes(hasSetTextAction())[1].performTextInput("correct horse")

        // 密码框是圆点：语义里也拿不到明文，截屏与无障碍朗读都不会漏。
        compose.onAllNodesWithText("correct horse").assertCountEquals(0)
    }

    @Test
    fun creatingAnAccount_switchesTheButtonAndRegisters() {
        val sync = FakeSyncController(SyncUiState(availability = CloudAvailability.Ready))
        show(sync)

        compose.onNodeWithText(text(R.string.sync_login_open)).performClick()
        compose.onNodeWithText(text(R.string.sync_use_password)).performClick()
        compose.onNodeWithText(text(R.string.sync_signup_switch)).performClick()

        compose.onAllNodes(hasSetTextAction())[0].performTextInput("writer@qq.com")
        compose.onAllNodes(hasSetTextAction())[1].performTextInput("shorter1")
        compose.onNodeWithText(text(R.string.sync_signup_submit)).assertIsEnabled().performClick()
        compose.waitForIdle()

        assertEquals(listOf("writer@qq.com" to "shorter1"), sync.signUps)
    }

    @Test
    fun signedIn_showsMaskedEmail_lastSync_andSyncNow() {
        val sync = FakeSyncController(
            SyncUiState(
                availability = CloudAvailability.Ready,
                account = Account("uid-1", "writer@qq.com"),
                lastSyncAt = Instant.parse("2026-10-25T01:00:00Z"),
            ),
        )
        show(sync)

        compose.onNodeWithText(text(R.string.sync_account_email, "wr***@qq.com")).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.sync_signed_in)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.sync_last_sync, "2026年10月25日 9:00")).assertIsDisplayed()

        compose.onNodeWithText(text(R.string.sync_now)).assertIsEnabled().performClick()
        compose.waitForIdle()
        assertEquals(1, sync.syncNowCalls)
    }

    @Test
    fun signOut_asksFirst_andOnlyWhenConfirmed() {
        val sync = FakeSyncController(
            SyncUiState(availability = CloudAvailability.Ready, account = Account("uid-1", "writer@qq.com")),
        )
        show(sync)

        compose.onNodeWithText(text(R.string.sync_sign_out)).performClick()
        compose.onNodeWithText(text(R.string.sync_sign_out_title)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.sync_sign_out_body)).assertIsDisplayed()
        assertEquals(0, sync.signOuts)

        compose.onNodeWithText(text(R.string.sync_sign_out_confirm)).performClick()
        compose.waitForIdle()
        assertEquals(1, sync.signOuts)
        // 退出后回到没登录的样子：邀请登录，而不是消失。
        compose.onNodeWithText(text(R.string.sync_login_open)).assertIsDisplayed()
    }

    @Test
    fun conflicts_showWhatWasDecided() {
        val sync = FakeSyncController(
            SyncUiState(
                availability = CloudAvailability.Ready,
                account = Account("uid-1", "writer@qq.com"),
                lastSyncAt = Instant.parse("2026-10-25T01:00:00Z"),
                conflicts = 3,
                keptLocal = 2,
                tookCloud = 1,
            ),
        )
        show(sync)

        compose.onNodeWithText(text(R.string.sync_conflicts_title, 3)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.sync_conflict_kept_local, 2)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.sync_conflict_took_cloud, 1)).assertIsDisplayed()
        compose.onAllNodesWithText(text(R.string.sync_conflict_deleted, 0)).assertCountEquals(0)
    }
}

/** 假控制器：只记调用，不改真状态、不发网络请求。 */
private class FakeSyncController(initial: SyncUiState) : SyncController {
    private val _state = MutableStateFlow(initial)
    override val state: StateFlow<SyncUiState> = _state.asStateFlow()

    var verifiedCode = ""
    override suspend fun requestCode(email: String) = Unit
    override suspend fun verifyCode(email: String, code: String) { verifiedCode = code }

    val signIns = mutableListOf<Pair<String, String>>()
    val signUps = mutableListOf<Pair<String, String>>()
    val resetEmails = mutableListOf<String>()
    var syncNowCalls = 0
    var signOuts = 0

    override fun refresh() = Unit

    override suspend fun signIn(email: String, password: String) {
        signIns += email to password
        _state.value = _state.value.copy(account = Account("uid-1", email))
    }

    override suspend fun signUp(email: String, password: String): Boolean {
        signUps += email to password
        _state.value = _state.value.copy(account = Account("uid-1", email))
        return true
    }

    override suspend fun sendResetEmail(email: String) {
        resetEmails += email
    }

    override suspend fun syncNow(confirmedNewAccount: Boolean): SyncSummary {
        syncNowCalls += 1
        return SyncSummary.Empty
    }

    override suspend fun signOut() {
        signOuts += 1
        _state.value = _state.value.copy(account = null)
    }

    override fun requestBackgroundSync() = Unit
}
