package com.shiguang.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

// 间距以 4dp 为基准
object Spacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
    val xxl = 48.dp
}

// 新设计的圆角：先用于首页与 SoftCard；其他页面改造前仍沿用下方 4dp 的 Material 圆角
object Radius {
    val md = 12.dp
    val lg = 20.dp
    val xl = 28.dp
}

// 线宽：以细线分隔，优先于阴影和色块
object Stroke {
    val hairline = 1.dp
}

private fun colorScheme(p: Palette, dark: Boolean) = (if (dark) darkColorScheme() else lightColorScheme()).copy(
    primary = p.caramel,
    onPrimary = p.paper,
    secondary = p.umber,
    onSecondary = p.paper,
    background = p.paper,
    onBackground = p.umber,
    surface = p.paper,
    onSurface = p.umber,
    surfaceVariant = p.sand,
    onSurfaceVariant = p.textMuted,
    outline = p.umber.copy(alpha = 0.32f),
    outlineVariant = p.umber.copy(alpha = 0.14f),
)

private val LightScheme = colorScheme(LightPalette, dark = false)
private val DarkScheme = colorScheme(DarkPalette, dark = true)

// 圆角上限 4dp
private val ShiguangShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(2.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

/**
 * [dark] 选用深色色板；[textScale] 是设置里选的文字大小，乘在系统字号之上，只放大文字，不改变图片与间距。
 * 色板在子界面组合之前切换，用到 [ShiguangColors] 的地方随之重画。
 */
@Composable
fun ShiguangTheme(dark: Boolean = false, textScale: Float = 1f, content: @Composable () -> Unit) {
    val palette = if (dark) DarkPalette else LightPalette
    if (ShiguangColors.palette !== palette) ShiguangColors.palette = palette
    val density = LocalDensity.current
    val typography = ShiguangTypography.copy(
        displaySmall = ShiguangTypography.displaySmall.copy(color = palette.charcoal),
        headlineSmall = ShiguangTypography.headlineSmall.copy(color = palette.charcoal),
    )
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale * textScale),
        // 没写颜色的文字用正文色，而不是默认的黑色
        LocalContentColor provides palette.umber,
    ) {
        MaterialTheme(
            colorScheme = if (dark) DarkScheme else LightScheme,
            typography = typography,
            shapes = ShiguangShapes,
            content = content,
        )
    }
}
