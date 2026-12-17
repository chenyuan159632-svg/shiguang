package com.shiguang.app.ui.essay

import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.shiguang.app.R
import com.shiguang.app.data.attachments.AttachmentStore
import com.shiguang.app.ui.components.QuietButton
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

/** 录音文件的扩展名：AAC 编码放在 MPEG-4 容器里，体积小，各处都能播放。 */
internal const val VOICE_EXTENSION = "m4a"

/** 「分:秒」，超过一小时是「时:分:秒」。 */
internal fun durationLabel(millis: Long): String {
    val s = (millis / 1000).coerceAtLeast(0)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

/** 在本机录一段音，写进 [file]。不限时长；只录不转文字。 */
internal class VoiceRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null

    val isRecording: Boolean get() = recorder != null

    fun start(file: File) {
        val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else legacyRecorder()
        try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(96_000)
            r.setAudioSamplingRate(44_100)
            r.setOutputFile(file.path)
            r.prepare()
            r.start()
            recorder = r
        } catch (e: Exception) {
            r.release()
            throw e
        }
    }

    /** 停止并收好文件；录得太短、没有内容时返回 false（文件交给调用方丢弃）。 */
    fun stop(): Boolean {
        val r = recorder ?: return false
        recorder = null
        return try {
            r.stop()
            true
        } catch (e: RuntimeException) {
            false // 刚开始就停下时 MediaRecorder 会抛出，这段录音没有内容
        } finally {
            r.release()
        }
    }

    @Suppress("DEPRECATION")
    private fun legacyRecorder() = MediaRecorder()
}

/** 一次只放一段：再点另一段会先停下正在放的。离开页面时自动释放。 */
internal class VoicePlayer {
    var playing by mutableStateOf<String?>(null)
        private set
    var position by mutableLongStateOf(0L)
        private set
    private var player: MediaPlayer? = null

    fun toggle(name: String, file: File) {
        val wasPlaying = playing == name
        stop()
        if (wasPlaying) return
        val p = MediaPlayer()
        try {
            p.setDataSource(file.path)
            p.setOnCompletionListener { stop() }
            p.prepare()
            p.start()
        } catch (e: Exception) {
            p.release()
            return
        }
        player = p
        playing = name
    }

    /** 播放时定期调用，刷新进度。 */
    fun tick() {
        position = player?.currentPosition?.toLong() ?: 0L
    }

    fun stop() {
        player?.release()
        player = null
        playing = null
        position = 0L
    }
}

@Composable
internal fun rememberVoicePlayer(): VoicePlayer {
    val player = remember { VoicePlayer() }
    DisposableEffect(player) { onDispose { player.stop() } }
    LaunchedEffect(player.playing) {
        while (player.playing != null) {
            player.tick()
            delay(250)
        }
    }
    return player
}

@Composable
private fun rememberDuration(file: File): Long? {
    val duration by produceState<Long?>(null, file) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val r = MediaMetadataRetriever()
                try {
                    r.setDataSource(file.path)
                    r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                } finally {
                    r.release()
                }
            }.getOrNull()
        }
    }
    return duration
}

/** 这篇随笔的录音，一段一行；[onRemove] 不为空时（编辑器里）每段后面可以移除。 */
@Composable
internal fun VoiceList(
    names: List<String>,
    store: AttachmentStore,
    player: VoicePlayer,
    modifier: Modifier = Modifier,
    onRemove: ((String) -> Unit)? = null,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        names.forEachIndexed { i, name ->
            VoiceRow(name, i, store.file(name), player, onRemove?.let { remove -> { remove(name) } })
        }
    }
}

@Composable
private fun VoiceRow(name: String, index: Int, file: File, player: VoicePlayer, onRemove: (() -> Unit)?) {
    val playing = player.playing == name
    val duration = rememberDuration(file)
    val label = stringResource(R.string.essay_voice_n, index + 1)
    val action = stringResource(if (playing) R.string.essay_voice_pause else R.string.essay_voice_play)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(ShiguangColors.Wall)
            .padding(start = Spacing.xs, end = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(enabled = file.isFile, role = Role.Button, onClick = { player.toggle(name, file) })
                .semantics { contentDescription = "$action $label" },
            contentAlignment = Alignment.Center,
        ) {
            PlayGlyph(playing)
        }
        Spacer(Modifier.width(Spacing.xs))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.Umber, modifier = Modifier.weight(1f))
        val time = when {
            !file.isFile -> stringResource(R.string.essay_voice_missing)
            playing && duration != null -> "${durationLabel(player.position)} / ${durationLabel(duration)}"
            duration != null -> durationLabel(duration)
            else -> ""
        }
        Text(time, style = MaterialTheme.typography.labelMedium, color = ShiguangColors.TextMuted)
        if (onRemove != null) {
            QuietButton(stringResource(R.string.essay_voice_remove), onClick = { if (playing) player.stop(); onRemove() })
        } else {
            Spacer(Modifier.width(Spacing.sm))
        }
    }
}

/** 焦糖色圆底上的播放三角，或暂停的两竖。 */
@Composable
private fun PlayGlyph(playing: Boolean) {
    Canvas(Modifier.size(32.dp)) {
        drawCircle(ShiguangColors.Caramel)
        val c = center
        val r = size.minDimension / 2
        if (playing) {
            val w = r * 0.22f
            val h = r * 0.9f
            listOf(-w * 1.2f, w * 1.2f).forEach { dx ->
                drawRoundRect(
                    ShiguangColors.Paper,
                    topLeft = Offset(c.x + dx - w / 2, c.y - h / 2),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(w / 3),
                )
            }
        } else {
            val path = Path().apply {
                moveTo(c.x - r * 0.3f, c.y - r * 0.45f)
                lineTo(c.x + r * 0.5f, c.y)
                lineTo(c.x - r * 0.3f, c.y + r * 0.45f)
                close()
            }
            drawPath(path, ShiguangColors.Paper)
        }
    }
}

/** 录音中：红点、已录时长与「停止」。 */
@Composable
internal fun RecordingBar(startedAtMillis: Long, onStop: () -> Unit, modifier: Modifier = Modifier) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(startedAtMillis) {
        while (true) {
            now = System.currentTimeMillis()
            delay(500)
        }
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(10.dp)) { drawCircle(ShiguangColors.Rust) }
        Spacer(Modifier.width(Spacing.sm))
        Text(
            stringResource(R.string.essay_voice_recording, durationLabel(now - startedAtMillis)),
            style = MaterialTheme.typography.bodyMedium,
            color = ShiguangColors.Umber,
        )
        Spacer(Modifier.weight(1f))
        QuietButton(stringResource(R.string.essay_voice_stop), onClick = onStop)
    }
}

/** 编辑器里的录音机：用应用级 Context，不随界面重建而泄漏。 */
@Composable
internal fun rememberVoiceRecorder(): VoiceRecorder {
    val context = LocalContext.current
    return remember(context) { VoiceRecorder(context.applicationContext) }
}
