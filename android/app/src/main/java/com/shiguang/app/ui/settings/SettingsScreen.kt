package com.shiguang.app.ui.settings

import androidx.compose.foundation.layout.*
import com.shiguang.app.ui.components.*
import androidx.compose.runtime.saveable.rememberSaveable
import java.time.temporal.ChronoUnit
import java.time.Instant
import com.shiguang.app.ui.components.dayLabel
import com.shiguang.app.domain.time.localDay
import com.shiguang.app.domain.time.today
import com.shiguang.app.domain.time.SystemClock
import com.shiguang.app.domain.time.AppClock
import androidx.compose.ui.unit.dp
import com.shiguang.app.ui.components.ChevronDirection
import com.shiguang.app.ui.components.Chevron
import androidx.compose.foundation.clickable
import com.shiguang.app.ui.components.dateTimeText
import com.shiguang.app.data.settings.ThemeMode
import com.shiguang.app.reminder.DailyReminder
import com.shiguang.app.data.settings.Reminder
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Switch
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import android.os.Build
import android.app.TimePickerDialog
import androidx.activity.compose.LocalActivity
import com.shiguang.app.AppLanguage
import android.Manifest
import androidx.compose.runtime.collectAsState
import com.shiguang.app.ui.components.SoftTabs
import com.shiguang.app.data.settings.TextSize
import com.shiguang.app.data.settings.AppSettings
import com.shiguang.app.data.sync.SyncController
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.shiguang.app.BuildConfig
import com.shiguang.app.R
import com.shiguang.app.data.backup.BackupException
import com.shiguang.app.data.backup.BackupProblem
import com.shiguang.app.data.backup.BackupService
import com.shiguang.app.data.backup.ImportPreview
import com.shiguang.app.ui.components.AccentButton
import com.shiguang.app.ui.components.ArtHeader
import com.shiguang.app.ui.components.Hairline
import com.shiguang.app.ui.components.PageArt
import com.shiguang.app.ui.components.QuietButton
import com.shiguang.app.ui.components.SoftCard
import com.shiguang.app.ui.theme.Radius
import com.shiguang.app.ui.theme.SerifFamily
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val FileStamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm", Locale.ROOT)

/** 一句状态说明；[isError] 时用强调色。 */
private class Status(val text: String, val isError: Boolean = false)

/**
 * 设置：外观、隐私、提醒、账户与云同步、数据与备份（导出、导入）与关于拾光。
 * 文件位置一律由系统文件选择器（SAF）交给用户决定，应用不申请存储权限。
 * 导入先校验并预览影响，用户确认后才在一个事务里写入；写入后可撤销这一次导入。
 */
@Composable
fun SettingsScreen(
    backup: BackupService,
    settings: AppSettings,
    sync: SyncController,
    onReminderChange: (Reminder) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trashCount: Int = 0,
    onOpenTrash: () -> Unit = {},
    clock: AppClock = SystemClock,
) {
    var accountPage by rememberSaveable { mutableStateOf(false) }
    var backupPage by rememberSaveable { mutableStateOf(false) }
    val syncState by sync.state.collectAsState()
    androidx.compose.runtime.LaunchedEffect(sync) { sync.refresh() }
    val lastExportAt by settings.lastExportAt.collectAsState()
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<Status?>(null) }
    var preview by remember { mutableStateOf<ImportPreview?>(null) }
    var lastImport by remember { mutableStateOf<List<String>?>(null) }

    val exportedText = stringResource(R.string.backup_exported)
    val exportedWithFilesText = stringResource(R.string.backup_exported_with_files)
    val exportFailed = stringResource(R.string.backup_export_failed)
    val importedText = stringResource(R.string.backup_imported)
    val importFailed = stringResource(R.string.backup_import_failed)
    val undoneText = stringResource(R.string.backup_undone)
    val undoFailed = stringResource(R.string.backup_undo_failed)
    val problems = BackupProblem.entries.associateWith { stringResource(it.message()) }
    val unreadable = stringResource(R.string.backup_problem_unreadable)
    val fileName = stringResource(R.string.backup_file_name, LocalDateTime.now().format(FileStamp))

    /** 后台执行一件事，期间按钮不可用；结束后给出一句状态（null 表示不需要）。 */
    fun run(block: suspend () -> Status?) {
        working = true
        status = null
        scope.launch {
            status = block()
            working = false
        }
    }

    fun problemText(e: Throwable): String = when (e) {
        is BackupException -> problems.getValue(e.problem)
        else -> unreadable
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        preview = null
        lastImport = null
        run {
            runCatching {
                withContext(Dispatchers.IO) {
                    val count = resolver.openOutputStream(uri, "wt")?.use { backup.export(it) } ?: throw IOException("无法写入")
                    resolver.openInputStream(uri)?.use { backup.verifyExport(it, count) } ?: throw IOException("无法读回")
                }
            }.fold(
                onSuccess = {
                    settings.setLastExportAt(clock.now())
                    Status(if (it.attachments > 0) exportedWithFilesText.format(it.count, it.attachments) else exportedText.format(it.count))
                },
                onFailure = { Status(exportFailed, isError = true) },
            )
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        preview = null
        lastImport = null
        run {
            runCatching {
                withContext(Dispatchers.IO) {
                    resolver.openInputStream(uri)?.use { backup.preview(it) } ?: throw IOException("无法读取")
                }
            }.fold(
                onSuccess = { preview = it; null },
                onFailure = { Status(problemText(it), isError = true) },
            )
        }
    }

    fun confirmImport(p: ImportPreview) = run {
        runCatching { withContext(Dispatchers.IO) { backup.apply(p) } }.fold(
            onSuccess = { ids ->
                preview = null
                lastImport = ids
                Status(importedText.format(ids.size))
            },
            onFailure = { Status(importFailed, isError = true) },
        )
    }

    fun undoImport(ids: List<String>) = run {
        runCatching { withContext(Dispatchers.IO) { backup.undo(ids) } }.fold(
            onSuccess = {
                lastImport = null
                Status(undoneText.format(ids.size))
            },
            onFailure = { Status(undoFailed, isError = true) },
        )
    }

    Column(
        modifier
            .fillMaxSize()
            .background(ShiguangColors.Paper)
            .safeDrawingPadding()
            .padding(horizontal = Spacing.md)
            .verticalScroll(rememberScrollState()),
    ) {
        ArtHeader(
            art = PageArt.Box,
            title = stringResource(R.string.dest_settings),
            description = "",
            onBack = onBack,
            modifier = Modifier.padding(horizontal = Spacing.sm),
        )

        Box(Modifier.fillMaxWidth().clickable { accountPage = true }) {
            IllustratedNote(stringResource(R.string.sync_section),
                if (syncState.account == null) words("未登录 · 仅本机保存","Signed out · Local only", "未登入 · 僅本機儲存") else stringResource(R.string.sync_signed_in),
                R.drawable.mood_touched)
        }
        if (accountPage) NotebookPage(stringResource(R.string.sync_section), { accountPage = false }) {
            AccountCard(sync, clock, standalone = true, onClose = { accountPage = false })
        }
        AppearanceCard(settings, Modifier.padding(top = Spacing.md))
        SoftCard(Modifier.padding(top = Spacing.sm)) {
            ReminderCard(settings, onReminderChange)
            Hairline(Modifier.padding(horizontal = Spacing.md))
            PrivacyCard(settings)
        }
        Text(stringResource(R.string.backup_title), Modifier.padding(vertical = Spacing.md), style = MaterialTheme.typography.titleMedium)
        SoftCard {
            NotebookRow(stringResource(R.string.backup_export), Glyph.Records) { backupPage = true }
            Hairline(Modifier.padding(horizontal = Spacing.md))
            NotebookRow(stringResource(R.string.backup_import), Glyph.Review) { backupPage = true }
            Column(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm)) { LastExportLine(lastExportAt, clock) }
        }
        if (backupPage) NotebookPage(stringResource(R.string.backup_title), { backupPage = false }) {
            SoftCard {
            Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                LastExportLine(lastExportAt, clock)
                Text(
                    stringResource(R.string.backup_privacy),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ShiguangColors.Walnut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Radius.md))
                        .background(ShiguangColors.Wall)
                        .padding(Spacing.sm),
                )
                AccentButton(stringResource(R.string.backup_export), onClick = { exportLauncher.launch(fileName) }, enabled = !working, modifier = Modifier.fillMaxWidth())
                Hairline(Modifier.padding(vertical = Spacing.sm))
                Text(stringResource(R.string.backup_import), style = MaterialTheme.typography.titleMedium)
                AccentButton(words("选择备份文件", "Choose backup", "選擇備份檔案"), {
                    importLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
                }, enabled = !working, modifier = Modifier.fillMaxWidth())

                val shownStatus = if (working) Status(stringResource(R.string.backup_working)) else status
                if (shownStatus != null) {
                    Text(
                        shownStatus.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (shownStatus.isError) ShiguangColors.Rust else ShiguangColors.Caramel,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                val undoIds = lastImport
                if (undoIds != null && undoIds.isNotEmpty() && !working) {
                    QuietButton(stringResource(R.string.backup_undo_import), onClick = { undoImport(undoIds) })
                }

                preview?.let { p ->
                    Hairline(Modifier.padding(vertical = Spacing.xs))
                    ImportPreviewPanel(
                        preview = p,
                        working = working,
                        onCancel = { preview = null },
                        onConfirm = { confirmImport(p) },
                    )
                }
            }
        }

        }
        SoftCard(
            Modifier
                .padding(top = Spacing.md)
                .fillMaxWidth(),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onOpenTrash)
                    .padding(Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(Modifier.weight(1f).padding(end=8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.dest_trash), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = ShiguangColors.Charcoal)
                    Text(
                        if (trashCount > 0) stringResource(R.string.trash_entry_count, trashCount) else stringResource(R.string.trash_entry_none),
                        style = MaterialTheme.typography.labelMedium,
                        color = ShiguangColors.TextMuted,
                    )
                }
                Chevron(ChevronDirection.Right, size = 12.dp, color = ShiguangColors.TextMuted)
            }
        }

        SoftCard(
            Modifier
                .padding(top = Spacing.md)
                .fillMaxWidth(),
        ) {
            Row(Modifier.fillMaxWidth().padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.about_title), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = ShiguangColors.Charcoal)
                Text(
                    stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ShiguangColors.Umber,
                )
            }
        }
        Spacer(Modifier.height(Spacing.xl))
    }
}

/** 外观与体验：深浅色与文字大小（改了立刻生效）。 */
@Composable
private fun AppearanceCard(settings: AppSettings, modifier: Modifier = Modifier) {
    val textSize by settings.textSize.collectAsState()
    val themeMode by settings.themeMode.collectAsState()
    SoftCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(stringResource(R.string.appearance_title), style = MaterialTheme.typography.titleMedium, color = ShiguangColors.Charcoal)
            LanguagePicker()
            Text(stringResource(R.string.theme_title), style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.Umber)
            SoftTabs(
                tabs = ThemeMode.entries.map { stringResource(it.label()) },
                selected = themeMode.ordinal,
                onSelect = { settings.setThemeMode(ThemeMode.entries[it]) },
            )
            Text(stringResource(R.string.text_size_title), style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.Umber)
            SoftTabs(
                tabs = TextSize.entries.map { stringResource(it.label()) },
                selected = textSize.ordinal,
                onSelect = { settings.setTextSize(TextSize.entries[it]) },
            )
        }
    }
}

@Composable
private fun LanguagePicker() {
    val activity = LocalActivity.current ?: return
    val selected = AppLanguage.current(activity)
    val labels = listOf(stringResource(R.string.theme_system), "简体中文", "繁體中文", "English")
    var open by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.language_title)
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { open = true }.heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.Umber)
        Text(labels[selected.ordinal], style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.LeafDeep)
        Chevron(ChevronDirection.Right, size = 10.dp, color = ShiguangColors.TextMuted)
    }
    if (open) androidx.compose.material3.AlertDialog(
        onDismissRequest = { open = false },
        containerColor = ShiguangColors.Card,
        title = { Text(title, color = ShiguangColors.Charcoal) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                AppLanguage.entries.forEach { choice ->
                    Row(Modifier.fillMaxWidth().selectable(choice == selected, role = Role.RadioButton) {
                        open = false
                        choice.applyTo(activity)
                    }.heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.RadioButton(selected = choice == selected, onClick = null,
                            colors = androidx.compose.material3.RadioButtonDefaults.colors(selectedColor = ShiguangColors.LeafDeep))
                        Text(labels[choice.ordinal], Modifier.weight(1f).padding(start = 12.dp), color = ShiguangColors.Charcoal)
                    }
                }
            }
        },
        confirmButton = { QuietButton(stringResource(R.string.action_cancel), { open = false }) },
    )
}

/** 一行开关：左边说明，右边开关；整行都可以点。 */
@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.Umber, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ShiguangColors.Paper,
                checkedTrackColor = ShiguangColors.Caramel,
                uncheckedThumbColor = ShiguangColors.TextMuted,
                uncheckedTrackColor = ShiguangColors.Wall,
                uncheckedBorderColor = ShiguangColors.Line,
            ),
        )
    }
}

/** 隐私与安全：在最近任务里隐藏内容（同时不能截屏）。 */
@Composable
private fun PrivacyCard(settings: AppSettings, modifier: Modifier = Modifier) {
    val hide by settings.hideInRecents.collectAsState()
    Box(modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs)) {
            SettingSwitch(stringResource(R.string.privacy_hide_in_recents), hide, onChange = settings::setHideInRecents)
            Text(stringResource(R.string.privacy_hide_hint), style = MaterialTheme.typography.labelSmall, color = ShiguangColors.TextMuted)
        }
    }
}

/**
 * 提醒与通知：每日提醒的开关与时间。打开时（Android 13 起）先向系统要通知权限，
 * 不给就不打开并说明原因。改动立即交给 [onReminderChange] 去排或取消闹钟。
 */
@Composable
private fun ReminderCard(settings: AppSettings, onReminderChange: (Reminder) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val reminder by settings.reminder.collectAsState()
    var denied by remember { mutableStateOf(false) }

    fun update(r: Reminder) {
        settings.setReminder(r)
        onReminderChange(r)
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        denied = !granted
        if (granted) update(settings.reminder.value.copy(enabled = true))
    }

    fun toggle(on: Boolean) {
        denied = false
        when {
            !on -> update(reminder.copy(enabled = false))
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !DailyReminder.canNotify(context) ->
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> update(reminder.copy(enabled = true))
        }
    }

    fun pickTime() {
        TimePickerDialog(
            context,
            { _, hour, minute -> update(reminder.copy(minuteOfDay = hour * 60 + minute)) },
            reminder.minuteOfDay / 60,
            reminder.minuteOfDay % 60,
            true,
        ).show()
    }

    Box(modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs)) {
            Text(stringResource(R.string.reminder_section), style = MaterialTheme.typography.titleMedium)
            PlanAlertSettings()
            Hairline()
            SettingSwitch(words("记录提醒","Journal reminder", "記錄提醒"), reminder.enabled, onChange = ::toggle)
            if (reminder.enabled) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.reminder_time, "%02d:%02d".format(reminder.minuteOfDay / 60, reminder.minuteOfDay % 60)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ShiguangColors.Umber,
                        modifier = Modifier.weight(1f),
                    )
                    QuietButton(stringResource(R.string.reminder_change_time), onClick = ::pickTime)
                }
            }
            if (denied) {
                Text(
                    stringResource(R.string.reminder_no_permission),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ShiguangColors.Rust,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }
}

private fun ThemeMode.label(): Int = when (this) {
    ThemeMode.System -> R.string.theme_system
    ThemeMode.Light -> R.string.theme_light
    ThemeMode.Dark -> R.string.theme_dark
}

private fun TextSize.label(): Int = when (this) {
    TextSize.Standard -> R.string.text_size_standard
    TextSize.Large -> R.string.text_size_large
    TextSize.Larger -> R.string.text_size_larger
}

/**
 * 备份提醒：显示上次导出是哪天；超过 [BACKUP_OVERDUE_DAYS] 天用强调色提醒再导出一次。
 * 只在设置页里，不发通知。正式版里 adb 读不到数据，应用内导出是唯一的备份方式。
 */
@Composable
private fun LastExportLine(lastExportAt: Instant?, clock: AppClock) {
    val today = clock.today()
    val (text, color) = when {
        lastExportAt == null -> stringResource(R.string.backup_last_unknown) to ShiguangColors.TextMuted
        ChronoUnit.DAYS.between(lastExportAt, clock.now()) >= BACKUP_OVERDUE_DAYS ->
            stringResource(R.string.backup_overdue, dayLabel(lastExportAt.localDay(clock.zone()), today)) to ShiguangColors.Rust
        else -> stringResource(R.string.backup_last, dayLabel(lastExportAt.localDay(clock.zone()), today)) to ShiguangColors.TextMuted
    }
    Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
}

private const val BACKUP_OVERDUE_DAYS = 30L

/** 导入预览：来源、三类数量，确认或取消。 */
@Composable
private fun ImportPreviewPanel(preview: ImportPreview, working: Boolean, onCancel: () -> Unit, onConfirm: () -> Unit) {
    val exportedAt = dateTimeText(preview.exportedAt.atZone(ZoneId.systemDefault()))
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(stringResource(R.string.backup_preview_title), style = MaterialTheme.typography.titleSmall, color = ShiguangColors.Charcoal)
        Text(
            stringResource(R.string.backup_preview_source, exportedAt, preview.total),
            style = MaterialTheme.typography.bodyMedium,
            color = ShiguangColors.Umber,
        )
        if (preview.toAdd.isEmpty()) {
            Text(
                stringResource(R.string.backup_preview_nothing),
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = SerifFamily),
                color = ShiguangColors.TextMuted,
            )
        } else {
            Text(stringResource(R.string.backup_preview_add, preview.toAdd.size), style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.Caramel)
        }
        if (preview.same > 0) {
            Text(stringResource(R.string.backup_preview_same, preview.same), style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.TextMuted)
        }
        if (preview.conflicts > 0) {
            Text(stringResource(R.string.backup_preview_conflicts, preview.conflicts), style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.TextMuted)
        }
        ActionGroup(Modifier.padding(top = Spacing.xs)) {
            QuietButton(stringResource(R.string.action_cancel), onClick = onCancel, enabled = !working)
            if (preview.toAdd.isNotEmpty()) {
                AccentButton(stringResource(R.string.backup_confirm_import), onClick = onConfirm, enabled = !working)
            }
        }
    }
}

private fun BackupProblem.message(): Int = when (this) {
    BackupProblem.NotABackup -> R.string.backup_problem_not_backup
    BackupProblem.TooNew -> R.string.backup_problem_too_new
    BackupProblem.Corrupted -> R.string.backup_problem_corrupted
    BackupProblem.BadRecord -> R.string.backup_problem_bad_record
    BackupProblem.Unsafe -> R.string.backup_problem_unsafe
    BackupProblem.TooLarge -> R.string.backup_problem_too_large
}

@Composable
private fun PlanAlertSettings() {
    val context = LocalContext.current
    var options by remember { mutableStateOf(com.shiguang.app.reminder.PlanAlert.read(context)) }
    var denied by remember { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    fun update(next: com.shiguang.app.reminder.PlanAlert) {
        options = if (!next.daily && !next.due && !next.longTerm) next.copy(enabled = false) else next
        options.save(context)
    }
    fun enable() {
        update(if (!options.daily && !options.due && !options.longTerm)
            options.copy(enabled = true,daily = true,due = true,longTerm = true) else options.copy(enabled = true))
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        denied = !it
        if (it) enable()
    }
    SettingSwitch(words("计划提醒","Plan reminder", "計畫提醒"), options.enabled) { on ->
        denied = false
        if (!on) update(options.copy(enabled = false))
        else if (Build.VERSION.SDK_INT >= 33 && !DailyReminder.canNotify(context))
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        else enable()
    }
    if (denied || options.enabled && !DailyReminder.canNotify(context))
        Text(stringResource(R.string.reminder_no_permission), color = ShiguangColors.Rust)
    if (!options.enabled) return
    val h = options.minute / 60
    val m = options.minute % 60
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.reminder_time, "%02d:%02d".format(h,m)), Modifier.weight(1f))
        QuietButton(stringResource(R.string.reminder_change_time), {
            TimePickerDialog(context,{ _, hour, minute -> update(options.copy(minute = hour * 60 + minute)) },h,m,true).show()
        })
    }
    val daily = words("今日待办","Today's tasks", "今日待辦")
    val due = words("临近到期","Due soon", "臨近到期")
    val long = words("长期目标","Long-term goals", "長期目標")
    Text(listOfNotNull(daily.takeIf { options.daily },due.takeIf { options.due },long.takeIf { options.longTerm })
        .joinToString(" · ") + if (expanded) "  −" else "  ＋",
        Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(vertical = 14.dp),
        style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.LeafDeep)
    if (expanded) {
        SettingSwitch(daily,options.daily) { update(options.copy(daily = it)) }
        SettingSwitch(words("今天至后天截止","Due today or within 2 days", "今天至後天截止"),options.due) { update(options.copy(due = it)) }
        SettingSwitch(long,options.longTerm) { update(options.copy(longTerm = it)) }
        SettingSwitch(words("通知显示计划名称","Show names in notifications", "通知顯示計畫名稱"),options.names) { update(options.copy(names = it)) }
    }
}
