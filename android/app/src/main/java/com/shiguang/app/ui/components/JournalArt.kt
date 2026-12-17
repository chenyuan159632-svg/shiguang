package com.shiguang.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.shiguang.app.R
import kotlin.math.roundToInt

/** Draw the selected cell of the two illustration sheets without allocating sub-bitmaps. */
@Composable
internal fun JournalArt(index: Int, modifier: Modifier, scene: Boolean = false) {
    val sheet = ImageBitmap.imageResource(if (scene) R.drawable.journal_scenes else R.drawable.journal_dogs)
    Canvas(modifier) {
        val columns = if (scene) 1 else 3
        val w = sheet.width / columns
        val h = sheet.height / 2
        val margin = if (scene) 2 else 26
        val side = minOf(size.width, size.height).roundToInt()
        val dst = if (scene) IntSize(size.width.roundToInt(),size.height.roundToInt()) else IntSize(side,side)
        drawImage(sheet,srcOffset = IntOffset(index % columns * w + margin,index / columns * h + margin),
            srcSize = IntSize(w - 2 * margin,h - 2 * margin),
            dstOffset = IntOffset((size.width.toInt()-dst.width)/2,(size.height.toInt()-dst.height)/2),dstSize = dst)
    }
}
