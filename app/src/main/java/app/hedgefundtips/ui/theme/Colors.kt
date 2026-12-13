package app.hedgefundtips.ui.theme

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Design v3 tokens (docs/plan.md, Design; mockups on the design canvas). Playful but clean: an orange header block,
 * white cards with a 2px black border and a hard offset shadow, coloured tiles, a soft blue-to-peach background.
 * Design v3 is confirmed (2026-12-13); the screens issue refines these against the canvas.
 */
object HftColors {
    val Ink = Color(0xFF111111)
    val InkSoft = Color(0xFF4A4A4A)
    val Paper = Color(0xFFFFFFFF)
    val Divider = Color(0xFFE5E0D8)

    /** Brand orange: header block, active tab pill, the add button, "TOM" badges. */
    val Orange = Color(0xFFF07A1A)
    val OrangeLight = Color(0xFFFFB067)
    val OrangeInk = Color(0xFF3B1D06)

    /** Tile colours (gradient pairs, light to strong). */
    val PurpleLight = Color(0xFFE9C6FF)
    val Purple = Color(0xFFB46CF2)
    val TealLight = Color(0xFF9DF3E4)
    val Teal = Color(0xFF22C3AE)

    /** Blue: links, selected chart range, the start of the blue-to-orange gradients. */
    val Blue = Color(0xFF2563EB)
    val BlueInk = Color(0xFF1D4ED8)
    val BlueSoft = Color(0xFFEEF3FF)

    /** The dark "new episode" card (with an orange outline). */
    val Night = Color(0xFF141414)

    /** Gains and losses. Never the only signal: always with a + or − sign. */
    val Up = Color(0xFF15803D)
    val Down = Color(0xFFDC2626)
    val UpSoft = Color(0xFFD7F5E1)
    val DownSoft = Color(0xFFFFDAD6)

    /** Background gradient stops, top to bottom. */
    val SkyTop = Color(0xFFDCE5FF)
    val PeachMid = Color(0xFFF9E4D6)
    val CreamBottom = Color(0xFFFBF7F2)
}

object HftBrushes {
    val Background = Brush.verticalGradient(
        0f to HftColors.SkyTop,
        0.42f to HftColors.PeachMid,
        1f to HftColors.CreamBottom,
    )

    /** Chart line and the "read summary" button. */
    val BlueToOrange = Brush.horizontalGradient(listOf(HftColors.Blue, HftColors.Orange))

    val OrangeTile = Brush.linearGradient(listOf(HftColors.OrangeLight, HftColors.Orange))
    val PurpleTile = Brush.linearGradient(listOf(HftColors.PurpleLight, HftColors.Purple))
    val TealTile = Brush.linearGradient(listOf(HftColors.TealLight, HftColors.Teal))
}

internal val LightColors = lightColorScheme(
    primary = HftColors.Orange,
    onPrimary = HftColors.Ink,
    secondary = HftColors.Blue,
    onSecondary = HftColors.Paper,
    tertiary = HftColors.Teal,
    onTertiary = HftColors.Ink,
    background = HftColors.CreamBottom,
    onBackground = HftColors.Ink,
    surface = HftColors.Paper,
    onSurface = HftColors.Ink,
    onSurfaceVariant = HftColors.InkSoft,
    outline = HftColors.Ink,
    outlineVariant = HftColors.Divider,
    error = HftColors.Down,
)
