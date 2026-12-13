package app.hedgefundtips.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val HftShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** Design v3 border and hard shadow, shared by cards, tiles and the floating navigation. */
object HftOutline {
    val Width = 2.dp
    val ShadowX = 3.dp
    val ShadowY = 4.dp
}

/** The app always uses the light design v3 palette, also when the phone is in dark mode. */
@Composable
fun HedgeFundTipsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = HftTypography,
        shapes = HftShapes,
        content = content,
    )
}
