package com.shiguang.app.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** 一套色板。浅色与深色各一套，名字按用途而不是按颜色起，深色里「纸面」就是暗底。 */
class Palette(
    val paper: Color,        // 主背景
    val paperRaised: Color,  // 略亮的纸面，用于浮层
    val sand: Color,         // 分隔区域、按下底色
    val sandDeep: Color,     // 边线、刻度
    val walnut: Color,       // 次要强调
    val umber: Color,        // 正文、指针
    val charcoal: Color,     // 标题、极少量重点
    val rust: Color,         // 低饱和强调色：秒针、错误提示等极少数细节
    val daylight: Color,     // 窗边自然光
    val woodSurface: Color,  // 木桌桌面
    val woodEdge: Color,     // 木桌前沿
    val caramel: Color,      // 焦糖棕：唯一的强调色（＋按钮、今日数量）
    val caramelDeep: Color,  // 焦糖棕按下
    val card: Color,         // 卡片：比纸面略亮
    val wall: Color,         // 房间墙面、选中底色：比纸面略暖
    val woodLight: Color,    // 浅木桌面
    val woodLightEdge: Color,// 浅木桌沿
    val pot: Color,          // 陶盆
    val leaf: Color,         // 植物：低饱和鼠尾草绿
    val leafDeep: Color,
    val leafLight: Color,
    val blush: Color,        // 柔和的红：只用于心形
    val textMuted: Color,
)

// 浅色：暖米白 / 浅砂 / 深棕 / 少量炭黑
val LightPalette = Palette(
    paper = Color(0xFFFCF9F2),
    paperRaised = Color(0xFFFFFEFA),
    sand = Color(0xFFEEE5D8),
    sandDeep = Color(0xFFCCB599),
    walnut = Color(0xFF5A4232),
    umber = Color(0xFF49362D),
    charcoal = Color(0xFF422F27),
    rust = Color(0xFFA0623E),
    daylight = Color(0xFFFFFAF0),
    woodSurface = Color(0xFF6E5241),
    woodEdge = Color(0xFF4A372B),
    caramel = Color(0xFF416858),
    caramelDeep = Color(0xFF2E5044),
    card = Color(0xFFFFFEFA),
    wall = Color(0xFFE6ECDF),
    woodLight = Color(0xFFDDC29E),
    woodLightEdge = Color(0xFFBF9C73),
    pot = Color(0xFFC89E78),
    leaf = Color(0xFF8C9C74),
    leafDeep = Color(0xFF6B7B57),
    leafLight = Color(0xFFADB892),
    blush = Color(0xFFDC7B6B),
    textMuted = Color(0xFF807063),
)

// 深色：夜里的书房——暖褐色的暗底，米色文字，焦糖色略提亮以保持对比
val DarkPalette = Palette(
    paper = Color(0xFF1B1713),
    paperRaised = Color(0xFF25201B),
    sand = Color(0xFF3A3229),
    sandDeep = Color(0xFF5C5043),
    walnut = Color(0xFFD9C6B0),
    umber = Color(0xFFE9DDCE),
    charcoal = Color(0xFFF6EDE1),
    rust = Color(0xFFDD9068),
    daylight = Color(0xFF3B3229),
    woodSurface = Color(0xFF4E3B2F),
    woodEdge = Color(0xFF35281F),
    caramel = Color(0xFFCB9056),
    caramelDeep = Color(0xFFA97339),
    card = Color(0xFF26201A),
    wall = Color(0xFF332A22),
    woodLight = Color(0xFF6B5641),
    woodLightEdge = Color(0xFF86694D),
    pot = Color(0xFF8C6C50),
    leaf = Color(0xFF7D8D67),
    leafDeep = Color(0xFF5F6E4D),
    leafLight = Color(0xFF97A47F),
    blush = Color(0xFFD47767),
    textMuted = Color(0xFFA89887),
)

/**
 * 界面里只引用这里的颜色，不写裸色值。取到的是当前色板（浅色或深色）的颜色。
 * 当前色板是快照状态：在组合或绘制时读取，切换深浅色后用到它的地方会自动重画。由 [ShiguangTheme] 设置。
 */
object ShiguangColors {
    var palette by mutableStateOf(LightPalette)
        internal set

    val isDark: Boolean get() = palette === DarkPalette

    val Honey get() = if (isDark) palette.wall else Color(0xFFF7E6CA)
    val Paper get() = palette.paper
    val PaperRaised get() = palette.paperRaised
    val Sand get() = palette.sand
    val SandDeep get() = palette.sandDeep
    val Walnut get() = palette.walnut
    val Umber get() = palette.umber
    val Charcoal get() = palette.charcoal
    val Rust get() = palette.rust
    val Daylight get() = palette.daylight
    val WoodSurface get() = palette.woodSurface
    val WoodEdge get() = palette.woodEdge
    val Caramel get() = palette.caramel
    val CaramelDeep get() = palette.caramelDeep
    val Card get() = palette.card
    val Wall get() = palette.wall
    val WoodLight get() = palette.woodLight
    val WoodLightEdge get() = palette.woodLightEdge
    val Pot get() = palette.pot
    val Leaf get() = palette.leaf
    val LeafDeep get() = palette.leafDeep
    val LeafLight get() = palette.leafLight
    val Blush get() = palette.blush
    val TextMuted get() = palette.textMuted
    val Line get() = palette.umber.copy(alpha = 0.14f)
    val LineStrong get() = palette.umber.copy(alpha = 0.32f)
}
