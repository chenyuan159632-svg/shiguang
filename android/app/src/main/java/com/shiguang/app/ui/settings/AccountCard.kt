package com.shiguang.app.ui.settings

import com.shiguang.app.ui.components.ActionGroup
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import com.shiguang.app.R
import com.shiguang.app.data.sync.CloudAvailability
import com.shiguang.app.data.sync.SyncController
import com.shiguang.app.data.sync.SyncUiState
import com.shiguang.app.domain.sync.Account
import com.shiguang.app.domain.sync.CloudException
import com.shiguang.app.domain.sync.CloudFailure
import com.shiguang.app.domain.sync.Credentials
import com.shiguang.app.domain.sync.EmailAddress
import com.shiguang.app.domain.sync.maskedEmail
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.ui.components.AccentButton
import com.shiguang.app.ui.components.Hairline
import com.shiguang.app.ui.components.QuietButton
import com.shiguang.app.ui.components.SoftCard
import com.shiguang.app.ui.components.SoftTextField
import com.shiguang.app.ui.components.dateTimeText
import com.shiguang.app.ui.theme.Radius
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 账户与云同步：没登录时邀请登录，登录后显示邮箱（脱敏）、最近同步时间、同步状态，
 * 以及「立即同步」「退出登录」。整个卡片只有一个目的——让用户知道记录有没有在云端留一份。
 *
 * 默认使用邮箱验证码，密码登录保留为备用方式。
 * 密码只交给 Supabase 校验，界面不显示、不保存；失败原因按 [CloudFailure] 分别解释。
 */
@Composable
fun AccountCard(sync: SyncController, clock: AppClock, modifier: Modifier = Modifier, standalone: Boolean = false, onClose: () -> Unit = {}) {
    val state by sync.state.collectAsState()
    LaunchedEffect(sync) { sync.refresh() }

    if (standalone && state.account == null) {
        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.spark_box), null, Modifier.fillMaxWidth().size(140.dp))
    }
    SoftCard(modifier.fillMaxWidth(), tint = if (standalone && state.account == null) ShiguangColors.Card else ShiguangColors.Wall) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (!standalone) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(if (state.account == null) R.drawable.spark_box else R.drawable.mood_touched), null, Modifier.size(60.dp))
                Text(stringResource(R.string.sync_section), style = MaterialTheme.typography.titleMedium, color = ShiguangColors.Charcoal)
            }
            when {
                state.availability == CloudAvailability.NotConfigured -> NotConfiguredBlock()
                state.account == null -> SignedOutBlock(sync, standalone, onClose)
                else -> SignedInBlock(sync, state, state.account!!, clock)
            }
        }
    }
}

/** 后端还没接上：说明现状，不给出会失败的登录按钮。 */
@Composable
private fun NotConfiguredBlock() {
    Text(
        stringResource(R.string.sync_not_configured),
        style = MaterialTheme.typography.bodyMedium,
        color = ShiguangColors.Walnut,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(ShiguangColors.Wall)
            .padding(Spacing.sm),
    )
}

/** 没登录：一句邀请，加一个折叠的邮箱 + 密码表单（同一处以「创建账号」切换注册）。 */
@Composable
private fun SignedOutBlock(sync: SyncController, standalone: Boolean, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(standalone) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var useCode by remember { mutableStateOf(true) }
    var code by remember { mutableStateOf("") }
    var sentTo by remember { mutableStateOf<String?>(null) }
    var remaining by remember { mutableStateOf(0) }
    LaunchedEffect(remaining) {
        if (remaining > 0) {
            kotlinx.coroutines.delay(1000)
            remaining--
        }
    }
    var creating by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<CloudFailure?>(null) }
    // 发出邮件后的说明：哪一句文案、发到了哪个邮箱。
    var noticeText by remember { mutableStateOf<Int?>(null) }
    var noticeEmail by remember { mutableStateOf("") }

    fun close() {
        if (standalone) onClose()
        open = false
        useCode = true
        sentTo = null
        code = ""
        email = ""
        password = ""
        creating = false
        failure = null
        noticeText = null
    }

    /** 统一处理「按钮禁用 + 一句结果」：失败原因按 [CloudFailure] 显示，不吞掉。 */
    fun run(block: suspend () -> Unit) {
        working = true
        failure = null
        noticeText = null
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: CloudException) {
                failure = e.failure
            } catch (_: Exception) {
                failure = CloudFailure.Unknown
            } finally {
                working = false
            }
        }
    }


    if (!open) {
        ActionGroup {
            AccentButton(stringResource(R.string.sync_login_open), onClick = { open = true; failure = null })
        }
    } else {
        Text(stringResource(R.string.sync_login_title), style = MaterialTheme.typography.titleSmall, color = ShiguangColors.Charcoal)
        SoftTextField(
            value = email,
            onValueChange = { text ->
                if (!working) {
                    email = text.trim().take(254)
                    code = ""
                    failure = null
                    noticeText = null
                }
            },
            placeholder = stringResource(R.string.sync_email_placeholder),
            keyboardType = KeyboardType.Email,
        )
        QuietButton(
            text = stringResource(if (useCode) R.string.sync_use_password else R.string.sync_use_code),
            enabled = !working,
            onClick = {
                useCode = !useCode
                creating = false
                code = ""
                password = ""
                failure = null
                noticeText = null
            },
        )
        if (useCode) {
            val address = EmailAddress.normalize(email)
            val sent = address != null && sentTo == address
            if (sent) {
                Text(stringResource(R.string.sync_code_hint), style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.Walnut)
                SoftTextField(
                    value = code,
                    onValueChange = { text ->
                        if (!working) {
                            code = text.filter { it in '0'..'9' }.take(10)
                            failure = null
                        }
                    },
                    placeholder = stringResource(R.string.sync_code),
                    keyboardType = KeyboardType.NumberPassword,
                )
            }
            failure?.let {
                Text(stringResource(if (it == CloudFailure.InvalidCredentials) R.string.sync_code_invalid else it.message()),
                    color = ShiguangColors.Rust, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            val send = {
                run {
                    if (address != null) {
                        sync.requestCode(address)
                        sentTo = address
                        code = ""
                        remaining = 60
                    }
                }
            }
            val label = if (remaining > 0) stringResource(R.string.sync_code_wait, remaining)
                else stringResource(if (sent) R.string.sync_resend else R.string.sync_send)
            if (sent) {
                AccentButton(
                    text = stringResource(R.string.sync_login_submit),
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !working && code.length in 6..10,
                    onClick = { run { sync.verifyCode(email, code); close() } },
                )
                QuietButton(label, enabled = !working && remaining == 0, onClick = send)
            } else {
                AccentButton(label, modifier = Modifier.fillMaxWidth(),
                    enabled = !working && address != null && remaining == 0, onClick = send)
            }
            QuietButton(stringResource(R.string.sync_login_cancel), onClick = ::close, enabled = !working)
            return
        }
        SoftTextField(
            value = password,
            onValueChange = { text -> password = text.take(Credentials.MAX_PASSWORD) },
            placeholder = stringResource(R.string.sync_password_placeholder),
            keyboardType = KeyboardType.Password,
            masked = true,
        )
        if (creating) {
            Text(stringResource(R.string.sync_password_hint), style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.TextMuted)
        }

        val shownNotice = noticeText
        if (shownNotice != null) {
            Text(
                stringResource(shownNotice, noticeEmail),
                style = MaterialTheme.typography.bodyMedium,
                color = ShiguangColors.Caramel,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        val shown = failure
        if (shown != null) {
            Text(
                stringResource(shown.message()),
                style = MaterialTheme.typography.bodyMedium,
                color = ShiguangColors.Rust,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        val ready = EmailAddress.normalize(email) != null && password.length >= Credentials.MIN_PASSWORD

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QuietButton(stringResource(R.string.sync_login_cancel), onClick = ::close, enabled = !working)
            AccentButton(
                modifier = Modifier.weight(1f),
                text = stringResource(if (creating) R.string.sync_signup_submit else R.string.sync_login_submit),
                onClick = {
                    run {
                        if (creating) {
                            val started = sync.signUp(email, password)
                            if (started) {
                                close()
                            } else {
                                // 云端先发确认邮件，确认之后才建立会话。
                                noticeText = R.string.sync_confirm_sent
                                noticeEmail = email.trim()
                                creating = false
                                password = ""
                            }
                        } else {
                            sync.signIn(email, password)
                            close()
                        }
                    }
                },
                enabled = !working && ready,
            )
        }

        ActionGroup {
            QuietButton(
                text = stringResource(if (creating) R.string.sync_login_switch else R.string.sync_signup_switch),
                onClick = {
                    creating = !creating
                    failure = null
                    noticeText = null
                },
                enabled = !working,
            )
            if (!creating) {
                QuietButton(
                    text = stringResource(R.string.sync_forgot),
                    onClick = {
                        run {
                            sync.sendResetEmail(email)
                            noticeText = R.string.sync_forgot_sent
                            noticeEmail = email.trim()
                        }
                    },
                    enabled = !working && EmailAddress.normalize(email) != null,
                )
            }
        }
    }
}

/** 已登录：邮箱、最近同步、这次同步做了什么、冲突结果，以及两个按钮。 */
@Composable
private fun SignedInBlock(sync: SyncController, state: SyncUiState, account: Account, clock: AppClock) {
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }
    // 「先不上传」只在这一页里收起提示，下次打开应用或再点立即同步时还会问。
    var ignoreConfirm by remember { mutableStateOf(false) }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.sync_account_email, maskedEmail(account.email)),
            style = MaterialTheme.typography.titleSmall,
            color = ShiguangColors.Charcoal,
            modifier = Modifier.weight(1f),
        )
        Text(stringResource(R.string.sync_signed_in), style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.Caramel)
    }

    Text(
        text = state.lastSyncAt
            ?.let { stringResource(R.string.sync_last_sync, dateTimeText(it.atZone(clock.zone()))) }
            ?: stringResource(R.string.sync_never_synced),
        style = MaterialTheme.typography.bodyMedium,
        color = ShiguangColors.TextMuted,
    )

    val statusText = when {
        state.running || working -> stringResource(R.string.sync_running)
        state.failure != null && state.failure != CloudFailure.NeedsConfirmation -> stringResource(state.failure!!.message())
        state.pushed > 0 || state.pulled > 0 || state.deleted > 0 || state.attachments > 0 ->
            stringResource(R.string.sync_result_changed, state.pushed, state.pulled)
        state.lastSyncAt != null -> stringResource(R.string.sync_result_none)
        else -> null
    }
    val statusError = state.failure != null && state.failure != CloudFailure.NeedsConfirmation && !state.running
    if (statusText != null) {
        Text(
            statusText,
            style = MaterialTheme.typography.bodyMedium,
            color = if (statusError) ShiguangColors.Rust else ShiguangColors.Caramel,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }

    if (state.conflicts > 0) {
        ConflictBlock(state)
    }

    if (state.needsConfirmation && !ignoreConfirm) {
        Hairline(Modifier.padding(vertical = Spacing.xs))
        Text(stringResource(R.string.sync_confirm_title), style = MaterialTheme.typography.titleSmall, color = ShiguangColors.Charcoal)
        Text(stringResource(R.string.sync_confirm_body), style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.Umber)
        ActionGroup {
            QuietButton(stringResource(R.string.sync_confirm_cancel), onClick = { ignoreConfirm = true }, enabled = !working)
            AccentButton(
                text = stringResource(R.string.sync_confirm_ok),
                onClick = {
                    working = true
                    scope.launch {
                        try {
                            sync.syncNow(confirmedNewAccount = true)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            // 失败原因由控制器记进状态，这里不再重复显示
                        } finally {
                            working = false
                        }
                    }
                },
                enabled = !working,
            )
        }
    }

    ActionGroup(Modifier.padding(top = Spacing.xs)) {
        QuietButton(stringResource(R.string.sync_sign_out), onClick = { confirmSignOut = true }, enabled = !working && !state.running)
        AccentButton(
            text = stringResource(R.string.sync_now),
            onClick = {
                working = true
                scope.launch {
                    try {
                        sync.syncNow()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // 同上：原因已经在状态里
                    } finally {
                        working = false
                    }
                }
            },
            enabled = !working && !state.running,
        )
    }

    if (confirmSignOut) {
        Hairline(Modifier.padding(vertical = Spacing.xs))
        Text(stringResource(R.string.sync_sign_out_title), style = MaterialTheme.typography.titleSmall, color = ShiguangColors.Charcoal)
        Text(stringResource(R.string.sync_sign_out_body), style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.Umber)
        ActionGroup {
            QuietButton(stringResource(R.string.sync_login_cancel), onClick = { confirmSignOut = false })
            AccentButton(
                text = stringResource(R.string.sync_sign_out_confirm),
                onClick = {
                    confirmSignOut = false
                    scope.launch {
                        working = true
                        try {
                            sync.signOut()
                        } finally {
                            working = false
                        }
                    }
                },
            )
        }
    }
}

/** 上一次同步里两边都改过的记录，最终按哪一种结果处理。只报条数，不显示内容。 */
@Composable
private fun ConflictBlock(state: SyncUiState) {
    Text(stringResource(R.string.sync_conflicts_title, state.conflicts), style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.Umber)
    val lines = listOf(
        state.keptLocal to R.string.sync_conflict_kept_local,
        state.tookCloud to R.string.sync_conflict_took_cloud,
        state.deletedLocal to R.string.sync_conflict_deleted,
        state.keptOverDeletion to R.string.sync_conflict_kept_over_deletion,
    )
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        lines.forEach { (count, text) ->
            if (count > 0) {
                Text(
                    stringResource(text, count),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ShiguangColors.TextMuted,
                    modifier = Modifier.padding(start = Spacing.sm),
                )
            }
        }
    }
}

/** 失败原因对应的说明；每种原因给出不同的下一步，不一律显示「失败了」。 */
private fun CloudFailure.message(): Int = when (this) {
    CloudFailure.NotConfigured -> R.string.sync_failure_not_configured
    CloudFailure.Offline -> R.string.sync_failure_offline
    CloudFailure.Unauthorized -> R.string.sync_failure_unauthorized
    CloudFailure.InvalidEmail -> R.string.sync_failure_invalid_email
    CloudFailure.InvalidCredentials -> R.string.sync_failure_invalid_credentials
    CloudFailure.EmailNotConfirmed -> R.string.sync_failure_email_not_confirmed
    CloudFailure.EmailTaken -> R.string.sync_failure_email_taken
    CloudFailure.WeakPassword -> R.string.sync_failure_weak_password
    CloudFailure.RateLimited -> R.string.sync_failure_rate_limited
    CloudFailure.Unavailable -> R.string.sync_failure_unavailable
    CloudFailure.QuotaExceeded -> R.string.sync_failure_quota
    CloudFailure.NeedsConfirmation -> R.string.sync_failure_needs_confirmation
    CloudFailure.MissingSchema -> R.string.sync_missing_schema
    CloudFailure.Unknown -> R.string.sync_failure_unknown
}
