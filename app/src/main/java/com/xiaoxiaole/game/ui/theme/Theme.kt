package com.xiaoxiaole.game.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.xiaoxiaole.game.model.TileType

object GamePalette {
    val BgTop = Color(0xFF141B38)
    val BgMid = Color(0xFF213166)
    val BgBottom = Color(0xFF342C6A)

    val CardGlass = Color(0x33FFFFFF)
    val CardSurface = Color(0xFF1D2852)
    val CardSurfaceLight = Color(0xFF28366B)
    val BoardFrameOuter = Color(0xFF513825)
    val BoardFrameRim = Color(0xFFF6C25B)
    val BoardInnerBg = Color(0xFF172245)
    val CellLight = Color(0xFF223163)
    val CellDark = Color(0xFF1D2A55)

    val Gold = Color(0xFFFBBF24)
    val GoldDeep = Color(0xFFD97706)
    val Mint = Color(0xFF34D399)
    val Coral = Color(0xFFFB7185)
    val SkyIce = Color(0xFF7DD3FC)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextMuted = Color(0xFFCBD5E1)
}

data class TileColorSpec(
    val primary: Color,
    val highlight: Color,
    val shadow: Color
)

fun TileType.colorSpec(): TileColorSpec = when (this) {
    TileType.RED_HEART -> TileColorSpec(
        primary = Color(0xFFF43F5E),
        highlight = Color(0xFFFDA4AF),
        shadow = Color(0xFF9F1239)
    )
    TileType.GOLD_STAR -> TileColorSpec(
        primary = Color(0xFFF59E0B),
        highlight = Color(0xFFFDE047),
        shadow = Color(0xFFB45309)
    )
    TileType.GREEN_LEAF -> TileColorSpec(
        primary = Color(0xFF10B981),
        highlight = Color(0xFF6EE7B7),
        shadow = Color(0xFF047857)
    )
    TileType.BLUE_DIAMOND -> TileColorSpec(
        primary = Color(0xFF38BDF8),
        highlight = Color(0xFFBAE6FD),
        shadow = Color(0xFF0369A1)
    )
    TileType.PURPLE_HEX -> TileColorSpec(
        primary = Color(0xFFA855F7),
        highlight = Color(0xFFE9D5FF),
        shadow = Color(0xFF6B21A8)
    )
    TileType.COCOA_BEAR -> TileColorSpec(
        primary = Color(0xFFD97706),
        highlight = Color(0xFFFDE68A),
        shadow = Color(0xFF78350F)
    )
}

private val AppColorScheme = darkColorScheme(
    primary = GamePalette.Gold,
    onPrimary = Color(0xFF1F1600),
    secondary = GamePalette.Mint,
    background = GamePalette.BgTop,
    surface = GamePalette.CardSurface,
    onBackground = GamePalette.TextPrimary,
    onSurface = GamePalette.TextPrimary
)

@Composable
fun XiaoXiaoLeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AppColorScheme,
        content = content
    )
}
