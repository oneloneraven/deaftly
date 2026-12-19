package com.oneloneraven.deaftly.ui.theme

import androidx.compose.ui.graphics.Color

val BrandPurple = Color(0xFF6A4596)
val BrandYellow = Color(0xFFFFE15C)
val BrandInk = Color(0xFF15151A)
val BrandMist = Color(0xFFEFE7F7)
val BrandLavender = Color(0xFFC7A8E6)
val BrandWhite = Color(0xFFFFFFFF)

val OnPurpleColors: DeaftlyColors =
    LightDeaftlyColors.copy(
        ground = BrandPurple,
        ink = BrandWhite,
        inkSecondary = BrandMist,
        inkMuted = BrandMist,
        line = BrandLavender,
        lineStrong = BrandLavender,
        outline = BrandLavender,
        accent = BrandYellow,
        accentStrong = BrandYellow,
        onAccent = BrandInk,
    )
