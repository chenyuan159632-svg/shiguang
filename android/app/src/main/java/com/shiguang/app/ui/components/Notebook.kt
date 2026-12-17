package com.shiguang.app.ui.components
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shiguang.app.R
import com.shiguang.app.ui.theme.*
import com.shiguang.app.ui.components.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

fun words(zh: String, en: String, hant: String = zh): String = when {
    UiLanguage.english -> en
    UiLanguage.traditional -> hant
    else -> zh
}

@Composable
fun NotebookPage(title: String, close: () -> Unit, footer: (@Composable () -> Unit)? = null,
                 content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = true)) {
        Column(Modifier.fillMaxSize().background(ShiguangColors.Paper).safeDrawingPadding().imePadding().padding(horizontal = 18.dp)) {
            ArtHeader(PageArt.Book, title, "", close)
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                content()
                if (footer != null) {
                    Box(Modifier.fillMaxWidth()) { footer() }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
fun NotebookRow(title: String, glyph: Glyph, detail: String = "", onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 54.dp).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GlyphIcon(glyph, size = 18.dp, color = ShiguangColors.Caramel)
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.Charcoal)
        if (detail.isNotBlank()) Text(detail, Modifier.widthIn(max = 130.dp), style = MaterialTheme.typography.labelMedium, color = ShiguangColors.TextMuted)
        Chevron(ChevronDirection.Right, size = 10.dp, color = ShiguangColors.TextMuted)
    }
}

@Composable
fun IllustratedNote(title: String, caption: String, image: Int, warm: Boolean = false) {
    SoftCard(Modifier.fillMaxWidth(), tint = if (warm) ShiguangColors.Honey else ShiguangColors.Wall) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge.copy(fontFamily = SerifFamily), color = ShiguangColors.Charcoal)
                if (caption.isNotBlank()) Text(caption, style = MaterialTheme.typography.bodyMedium, color = ShiguangColors.TextMuted)
            }
            Image(painterResource(image), null, Modifier.size(96.dp, 76.dp))
        }
    }
}

@Composable
fun ActionGroup(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    EqualRows(modifier, gap = 6.dp, content = content)
}
