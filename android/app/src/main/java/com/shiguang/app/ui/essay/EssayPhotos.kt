package com.shiguang.app.ui.essay

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shiguang.app.R
import com.shiguang.app.data.attachments.AttachmentStore
import com.shiguang.app.ui.components.QuietButton
import com.shiguang.app.ui.theme.ShiguangColors
import com.shiguang.app.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** 一行几张缩略图。 */
private const val PER_ROW = 3

/** 照片读出来的结果：还在读、读好了、读不出来（文件丢了或格式不认识）。 */
private sealed interface Loaded {
    data object Loading : Loaded
    class Ready(val image: ImageBitmap) : Loaded
    data object Missing : Loaded
}

/**
 * 按显示需要的大小读一张照片：长边不超过 [maxPx]，原文件不动。
 * Android 9 起用 ImageDecoder（自动按拍摄方向摆正，认得 HEIC）；更早的系统退回 BitmapFactory。
 */
@Composable
private fun rememberPhoto(file: File, maxPx: Int): Loaded {
    val state by produceState<Loaded>(Loaded.Loading, file, maxPx) {
        value = withContext(Dispatchers.IO) {
            runCatching { decode(file, maxPx) }.getOrNull()?.let { Loaded.Ready(it.asImageBitmap()) } ?: Loaded.Missing
        }
    }
    return state
}

private fun decode(file: File, maxPx: Int): Bitmap? {
    if (!file.isFile) return null
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            val longest = maxOf(info.size.width, info.size.height)
            if (longest > maxPx) decoder.setTargetSampleSize(Integer.highestOneBit(longest / maxPx).coerceAtLeast(1))
        }
    }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    val longest = maxOf(bounds.outWidth, bounds.outHeight)
    val sample = if (longest > maxPx) Integer.highestOneBit(longest / maxPx) else 1
    return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
}

@Composable
internal fun FeedPhoto(file: File, modifier: Modifier) {
    when (val photo = rememberPhoto(file, 960)) {
        is Loaded.Ready -> Image(photo.image,contentDescription = stringResource(R.string.essay_photo_n,1),
            contentScale = ContentScale.Crop, modifier = modifier.clip(MaterialTheme.shapes.medium))
        Loaded.Loading -> Box(modifier.clip(MaterialTheme.shapes.medium).background(ShiguangColors.Wall))
        Loaded.Missing -> Unit
    }
}

/** 一张方形缩略图；点按打开大图。 */
@Composable
internal fun PhotoThumb(file: File, index: Int, onOpen: () -> Unit, modifier: Modifier = Modifier, size: Dp? = null) {
    val px = with(LocalDensity.current) { (size ?: 120.dp).roundToPx() } * 2
    val description = stringResource(R.string.essay_photo_n, index + 1)
    Box(
        modifier
            .then(if (size != null) Modifier.size(size) else Modifier.aspectRatio(1f))
            .clip(MaterialTheme.shapes.medium)
            .background(ShiguangColors.Wall)
            .clickable(role = Role.Image, onClickLabel = stringResource(R.string.essay_photo_open), onClick = onOpen)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        when (val photo = rememberPhoto(file, px)) {
            is Loaded.Ready -> Image(photo.image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Loaded.Missing -> Text(stringResource(R.string.essay_photo_missing), style = MaterialTheme.typography.labelSmall, color = ShiguangColors.TextMuted)
            Loaded.Loading -> Unit
        }
    }
}

/** 编辑器里的照片：每行三张，按加入先后。 */
@Composable
internal fun PhotoGrid(names: List<String>, store: AttachmentStore, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        names.chunked(PER_ROW).forEachIndexed { row, chunk ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                chunk.forEachIndexed { i, name ->
                    PhotoThumb(store.file(name), row * PER_ROW + i, onOpen = { onOpen(name) }, modifier = Modifier.weight(1f))
                }
                repeat(PER_ROW - chunk.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** 列表卡片里的一排小缩略图：最多三张，多出的显示「+N」。 */
@Composable
internal fun PhotoStrip(names: List<String>, store: AttachmentStore, onOpen: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        names.take(PER_ROW).forEachIndexed { i, name ->
            PhotoThumb(store.file(name), i, onOpen = { onOpen(name) }, size = 64.dp)
        }
        if (names.size > PER_ROW) {
            Text(
                stringResource(R.string.essay_photo_more, names.size - PER_ROW),
                style = MaterialTheme.typography.labelMedium,
                color = ShiguangColors.TextMuted,
                modifier = Modifier.padding(start = Spacing.xs),
            )
        }
    }
}

/** 全屏看一张照片；[onRemove] 不为空时（编辑器里）可以把它从这篇随笔里移除。 */
@Composable
internal fun PhotoViewer(file: File, onDismiss: () -> Unit, onRemove: (() -> Unit)? = null) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .safeDrawingPadding(),
        ) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val px = with(LocalDensity.current) { maxOf(maxWidth, maxHeight).roundToPx() }
                when (val photo = rememberPhoto(file, px)) {
                    is Loaded.Ready -> Image(
                        photo.image,
                        contentDescription = stringResource(R.string.essay_photo),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Loaded.Missing -> Text(stringResource(R.string.essay_photo_missing), color = Color.White)
                    Loaded.Loading -> Unit
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(ShiguangColors.Paper)
                    .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                horizontalArrangement = Arrangement.End,
            ) {
                if (onRemove != null) QuietButton(stringResource(R.string.essay_photo_remove), onClick = onRemove)
                QuietButton(stringResource(R.string.essay_photo_close), onClick = onDismiss)
            }
        }
    }
}
