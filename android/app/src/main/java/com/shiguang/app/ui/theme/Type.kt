package com.shiguang.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// 颜色不写在这里（这里只算一次）：大标题的炭黑色由 ShiguangTheme 按当前色板加上
// 标题与引文用系统衬线（中文回落到思源宋体 / Noto Serif CJK），界面文字用系统无衬线；不打包字体。
val SerifFamily = FontFamily.Serif
val SansFamily = FontFamily.SansSerif

val ShiguangTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = SerifFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 40.sp,
        lineHeight = 50.sp,
        letterSpacing = 0.2.em,
    ),
    headlineSmall = TextStyle(
        fontFamily = SerifFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 26.sp,
        lineHeight = 34.sp,
        letterSpacing = 0.06.em,
    ),
    titleLarge = TextStyle(
        fontFamily = SerifFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 22.sp,
        lineHeight = 30.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = SerifFamily,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.04.em,
    ),
    labelLarge = TextStyle(
        fontFamily = SansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.04.em,
    ),
    bodyLarge = TextStyle(
        fontFamily = SansFamily,
        fontSize = 16.sp,
        lineHeight = 27.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = SansFamily,
        fontSize = 14.sp,
        lineHeight = 24.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = SansFamily,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.12.em,
    ),
)
