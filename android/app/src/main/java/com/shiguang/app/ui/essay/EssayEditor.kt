package com.shiguang.app.ui.essay

import androidx.compose.foundation.horizontalScroll
import com.shiguang.app.ui.components.*
import androidx.compose.foundation.layout.*
import com.shiguang.app.domain.time.today
import com.shiguang.app.ui.components.dateTimeText
import com.shiguang.app.ui.components.fullDateText
import com.shiguang.app.ui.components.monthDayText
import android.Manifest
import android.content.pm.PackageManager
import android.webkit.MimeTypeMap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.shiguang.app.R
import com.shiguang.app.data.attachments.AttachmentStore
import com.shiguang.app.domain.record.Attachments
import com.shiguang.app.domain.record.EssayRecord
import com.shiguang.app.domain.record.Essays
import com.shiguang.app.domain.record.RecordMeta
import com.shiguang.app.domain.record.RecordRepository
import com.shiguang.app.domain.time.AppClock
import com.shiguang.app.ui.components.AccentButton
import com.shiguang.app.ui.components.Chevron
import com.shiguang.app.ui.components.ChevronDirection
import com.shiguang.app.ui.components.Hairline
import com.shiguang.app.ui.components.QuietButton
import com.shiguang.app.ui.components.SoftCard
import com.shiguang.app.ui.components.clockTimeLabel
import com.shiguang.app.ui.theme.SerifFamily
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate

/** 停笔多久后自动保存。 */
internal const val AUTOSAVE_DELAY_MILLIS = 800L

private sealed interface SaveStatus {
    data object Idle : SaveStatus
    data object Saving : SaveStatus
    data class Saved(val at: Instant) : SaveStatus
    data object Failed : SaveStatus
}

/**
 * 随笔编辑器：停笔片刻自动保存；返回时先保存，保存成功才离开，失败则留在原处并提示。
 * [initial] 为空表示新随笔，首次有内容时才真正创建记录；[initialTitle] 是新随笔预先填好的标题（来自探索的写作主题），
 * 不改动就不算有内容，不会保存。
 * 可以拍照或从相册加照片：不限张数、原样保存；拍照交给系统相机，选图用系统照片选择器，都不需要申请权限。
 * 也可以录音：不限时长，第一次录时系统会询问麦克风权限；应用切到后台或离开编辑器时，正在录的这段自动停下并保存。
 */
@Composable
fun EssayEditor(
    initial: EssayRecord?,
    records: RecordRepository,
    clock: AppClock,
    attachments: AttachmentStore,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    initialTitle: String? = null,
    onDeleted: (EssayRecord) -> Unit = {},
) {
    var title by rememberSaveable { mutableStateOf(initial?.title ?: initialTitle.orEmpty()) }
    val undo = remember { androidx.compose.runtime.mutableStateListOf<Pair<String,String>>() }
    val redo = remember { androidx.compose.runtime.mutableStateListOf<Pair<String,String>>() }
    var body by rememberSaveable { mutableStateOf(initial?.body.orEmpty()) }
    var dirty by rememberSaveable { mutableStateOf(false) }
    fun revise(newTitle: String, newBody: String) {
        if (newTitle == title && newBody == body) return
        undo.add(title to body)
        if (undo.size > 40) undo.removeAt(0)
        redo.clear()
        title = newTitle
        body = newBody
        dirty = true
    }
    // 已保存记录的身份；旋转屏幕或进程恢复后沿用，避免重复创建
    var meta by rememberSaveable(stateSaver = MetaSaver) { mutableStateOf(initial?.meta) }
    // 从菜单「改日期」选的日子；为空表示不改（新随笔是今天，已有随笔保持原来那天）
    var chosenDay by rememberSaveable { mutableStateOf<String?>(null) }
    var showInfo by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    // 附件（照片与录音）文件名，一行一个，按加入先后（字符串便于随进程恢复）
    var filesText by rememberSaveable { mutableStateOf(initial?.attachments.orEmpty().joinToString("\n")) }
    fun currentFiles() = filesText.split('\n').filter { it.isNotEmpty() }
    fun setFiles(names: List<String>) {
        filesText = names.joinToString("\n")
        dirty = true
    }
    // 交给相机写入、还没拍完的照片；正在看的大图
    var pendingPhoto by rememberSaveable { mutableStateOf<String?>(null) }
    var viewing by rememberSaveable { mutableStateOf<String?>(null) }
    var problem by remember { mutableStateOf<Int?>(null) }
    var status by remember { mutableStateOf<SaveStatus>(SaveStatus.Idle) }
    val scope = rememberCoroutineScope()
    val mutex = remember { Mutex() } // 串行保存：新随笔的第一次保存只能分配一次 id
    val bodyFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) { if (initial == null) bodyFocus.requestFocus() }

    /** 按当前内容生成要保存的随笔；改过日期就算在那一天。全空时为 null。 */
    fun draftNow(): EssayRecord? = Essays.draft(meta, title, body, clock, currentFiles())?.let { d ->
        chosenDay?.let { d.copy(meta = d.meta.copy(day = LocalDate.parse(it))) } ?: d
    }

    suspend fun persist(): Boolean = mutex.withLock {
        if (!dirty) return@withLock true
        val draft = draftNow() ?: return@withLock true // 全空不保存
        status = SaveStatus.Saving
        runCatching { records.save(draft) }
            .onSuccess {
                meta = draft.meta
                dirty = false
                status = SaveStatus.Saved(draft.meta.updatedAt)
            }
            .onFailure { status = SaveStatus.Failed }
            .isSuccess
    }

    // 停笔片刻后保存；继续输入会取消上一次计时
    LaunchedEffect(title, body, filesText, chosenDay) {
        if (dirty) {
            delay(AUTOSAVE_DELAY_MILLIS)
            persist()
        }
    }

    val context = LocalContext.current
    val recorder = rememberVoiceRecorder()
    val player = rememberVoicePlayer()
    var recording by remember { mutableStateOf<String?>(null) }
    var recordingSince by remember { mutableLongStateOf(0L) }

    fun startRecording() {
        problem = null
        player.stop()
        var name: String? = null
        runCatching {
            val (n, file) = attachments.create(VOICE_EXTENSION)
            name = n
            recorder.start(file)
            recordingSince = System.currentTimeMillis()
            recording = n
        }.onFailure {
            name?.let(attachments::discard)
            problem = R.string.essay_voice_failed
        }
    }

    /** 停下正在录的这段：有内容就加进随笔并立即保存（可能正切到后台），没有内容就丢掉。 */
    fun stopRecording() {
        val name = recording ?: return
        recording = null
        if (recorder.stop() && attachments.file(name).length() > 0) {
            setFiles(currentFiles() + name)
            scope.launch { persist() }
        } else {
            attachments.discard(name)
        }
    }

    val microphone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecording() else problem = R.string.essay_voice_no_permission
    }

    fun record() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) startRecording() else microphone.launch(Manifest.permission.RECORD_AUDIO)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { stopRecording() }
    DisposableEffect(recorder) { onDispose { if (recorder.isRecording) recorder.stop() } }

    fun close() {
        stopRecording()
        scope.launch { if (persist()) onClose() }
    }

    BackHandler(onBack = ::close)

    /** 删除这篇：从没保存过就直接离开；否则删掉记录，把删前的样子交给列表，供撤销。 */
    fun delete() {
        stopRecording()
        scope.launch {
            val removed = mutex.withLock {
                val saved = meta ?: return@withLock null
                val latest = draftNow() ?: EssayRecord(saved, body, title.ifBlank { null }, currentFiles())
                runCatching { records.delete(saved.id) }.getOrNull() ?: return@withLock null
                dirty = false
                latest
            }
            if (removed != null) onDeleted(removed) else if (meta == null) onClose() else status = SaveStatus.Failed
        }
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val name = pendingPhoto ?: return@rememberLauncherForActivityResult
        pendingPhoto = null
        if (taken && attachments.file(name).length() > 0) setFiles(currentFiles() + name) else attachments.discard(name)
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        problem = null
        scope.launch {
            val resolver = context.contentResolver
            val added = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    runCatching {
                        val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(resolver.getType(uri))
                        resolver.openInputStream(uri)?.use { attachments.write(extension, it) }
                    }.getOrNull()
                }
            }
            if (added.size < uris.size) problem = R.string.essay_photo_add_failed
            if (added.isNotEmpty()) setFiles(currentFiles() + added)
        }
    }

    fun takePhoto() {
        problem = null
        runCatching {
            val (name, file) = attachments.create("jpg")
            pendingPhoto = name
            camera.launch(FileProvider.getUriForFile(context, "${context.packageName}.attachments", file))
        }.onFailure {
            pendingPhoto?.let(attachments::discard)
            pendingPhoto = null
            problem = R.string.essay_camera_unavailable
        }
    }

    viewing?.let { name ->
        PhotoViewer(
            file = attachments.file(name),
            onDismiss = { viewing = null },
            onRemove = {
                viewing = null
                setFiles(currentFiles() - name)
            },
        )
    }

    Column(
        modifier
            .fillMaxSize()
            .background(ShiguangColors.Paper)
            .safeDrawingPadding()
            .imePadding()
            .padding(horizontal = Spacing.md),
    ) {
        val closeLabel = stringResource(R.string.essay_close)
        val today = clock.today()
        val day = chosenDay?.let(LocalDate::parse) ?: meta?.day ?: today
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .offset(x = (-4).dp)
                    .size(48.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .clickable(role = Role.Button, onClick = ::close)
                    .semantics { contentDescription = closeLabel },
                contentAlignment = Alignment.Center,
            ) {
                Chevron(ChevronDirection.Left, size = 18.dp)
            }
            Text(words("写随笔","Write", "寫隨筆"), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            AccentButton(stringResource(R.string.essay_done), onClick = ::close)
            val chooser = stringResource(R.string.essay_share)
            EssayMenu(
                canShare = title.isNotBlank() || body.isNotBlank(),
                onInfo = { showInfo = true },
                onChangeDate = {
                    pickDay(context, day, clock.zone(), today) { picked ->
                        chosenDay = picked.toString()
                        dirty = true
                    }
                },
                onShare = { shareEssay(context, title, body, chooser) },
                onDelete = { confirmDelete = true },
            )
        }
        if (showInfo) {
            val files = currentFiles()
            val photos = files.count(Attachments::isImage)
            EssayInfoDialog(
                chars = charCount(body),
                photos = photos,
                voices = files.size - photos,
                day = fullDateText(chosenDay?.let(LocalDate::parse) ?: meta?.day ?: clock.today()),
                created = meta?.createdAt?.let { dateTimeText(it.atZone(clock.zone())) },
                updated = meta?.updatedAt?.let { dateTimeText(it.atZone(clock.zone())) },
                onDismiss = { showInfo = false },
            )
        }
        if (confirmDelete) {
            DeleteEssayDialog(onConfirm = { confirmDelete = false; delete() }, onDismiss = { confirmDelete = false })
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            // 一张纸：卡片里是标题与正文
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(fullDateText(day), Modifier.weight(1f), color = ShiguangColors.TextMuted, style = MaterialTheme.typography.labelMedium)
                StatusText(status, clock)
            }
            Column(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = Spacing.sm)) {
                    EssayField(
                        value = title,
                        onValueChange = { revise(it, body) },
                        placeholder = stringResource(R.string.essay_title_placeholder),
                        style = MaterialTheme.typography.headlineSmall,
                        singleLine = true,
                    )
                    Spacer(Modifier.height(18.dp))
                    EssayField(
                        value = body,
                        onValueChange = { revise(title, it) },
                        placeholder = stringResource(R.string.essay_body_placeholder),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = SerifFamily,
                            lineHeight = MaterialTheme.typography.bodyLarge.lineHeight * 1.15f,
                        ),
                        singleLine = false,
                        modifier = Modifier
                            .heightIn(min = 240.dp)
                            .focusRequester(bodyFocus),
                    )
                    val files = currentFiles()
                    val photos = files.filter(Attachments::isImage)
                    val voices = files.filterNot(Attachments::isImage)
                    if (photos.isNotEmpty()) {
                        PhotoGrid(photos, attachments, onOpen = { viewing = it }, modifier = Modifier.padding(top = Spacing.md))
                    }
                    if (voices.isNotEmpty()) {
                        VoiceList(
                            voices,
                            attachments,
                            player,
                            modifier = Modifier.padding(top = Spacing.md),
                            onRemove = { setFiles(currentFiles() - it) },
                        )
                    }
                }
            }
        }
        problem?.let {
            Text(
                stringResource(it),
                style = MaterialTheme.typography.labelSmall,
                color = ShiguangColors.Rust,
                modifier = Modifier
                    .padding(bottom = Spacing.xs)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (recording != null) {
            RecordingBar(recordingSince, onStop = ::stopRecording, modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.xs))
        }
        Row(
            Modifier.fillMaxWidth().padding(bottom = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EditorAction(stringResource(R.string.essay_photo_take), onClick = ::takePhoto, enabled = recording == null)
            EditorAction(
                stringResource(R.string.essay_photo_pick),
                onClick = {
                    gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                enabled = recording == null,
            )
            EditorAction(stringResource(R.string.essay_voice_record), onClick = ::record, enabled = recording == null)
            EditorAction("↶", {
                redo.add(title to body)
                val prior = undo.removeAt(undo.lastIndex)
                title = prior.first; body = prior.second; dirty = true
            }, Modifier.semantics { contentDescription = words("撤销","Undo", "撤銷") }, enabled = undo.isNotEmpty())
            EditorAction("↷", {
                undo.add(title to body)
                val next = redo.removeAt(redo.lastIndex)
                title = next.first; body = next.second; dirty = true
            }, Modifier.semantics { contentDescription = words("重做","Redo") }, enabled = redo.isNotEmpty())
        }
    }
}

@Composable
private fun StatusText(status: SaveStatus, clock: AppClock) {
    val (text, color) = when (status) {
        SaveStatus.Idle -> "" to ShiguangColors.TextMuted
        SaveStatus.Saving -> stringResource(R.string.essay_saving) to ShiguangColors.TextMuted
        is SaveStatus.Saved -> stringResource(R.string.essay_saved_at, clockTimeLabel(status.at, clock.zone())) to ShiguangColors.TextMuted
        SaveStatus.Failed -> stringResource(R.string.essay_save_failed) to ShiguangColors.Rust
    }
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** 没有下划线的书写区：随笔要的是一张纸，不是一个表单。 */
@Composable
private fun EssayField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    style: TextStyle,
    singleLine: Boolean,
    modifier: Modifier = Modifier,
) {
    val textStyle = style.copy(color = ShiguangColors.Umber)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        textStyle = textStyle,
        singleLine = singleLine,
        cursorBrush = SolidColor(ShiguangColors.Walnut),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(placeholder, style = textStyle, color = ShiguangColors.TextMuted.copy(alpha = 0.7f))
                inner()
            }
        },
    )
}

/** RecordMeta 的保存方式：id、创建 / 更新时间（毫秒）、日期。 */
private val MetaSaver: Saver<RecordMeta?, Any> = listSaver(
    save = { meta ->
        if (meta == null) emptyList()
        else listOf(meta.id, meta.createdAt.toEpochMilli().toString(), meta.updatedAt.toEpochMilli().toString(), meta.day.toString())
    },
    restore = { parts ->
        if (parts.size != 4) null
        else RecordMeta(parts[0], Instant.ofEpochMilli(parts[1].toLong()), Instant.ofEpochMilli(parts[2].toLong()), LocalDate.parse(parts[3]))
    },
)

@Composable
private fun RowScope.EditorAction(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean) {
    Box(modifier.weight(1f).heightIn(min = 48.dp).clip(MaterialTheme.shapes.medium)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, style = if (label == "↶" || label == "↷") MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelLarge,
            color = if (enabled) ShiguangColors.Walnut else ShiguangColors.TextMuted,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}
