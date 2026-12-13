package app.hedgefundtips.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import app.hedgefundtips.ui.theme.HftColors
import app.hedgefundtips.ui.theme.HftOutline

/** A design v3 block: a 2dp black border and a hard black offset shadow, filled with [fill]. */
@Composable
fun OutlinedBlock(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.medium,
    fill: Brush = SolidColor(HftColors.Paper),
    content: @Composable BoxScope.() -> Unit,
) {
    // The outer padding leaves room for the shadow, which is the card's own size shifted down and right.
    Box(modifier.padding(end = HftOutline.ShadowX, bottom = HftOutline.ShadowY)) {
        Box(
            Modifier
                .matchParentSize()
                .offset(x = HftOutline.ShadowX, y = HftOutline.ShadowY)
                .background(HftColors.Ink, shape),
        )
        Box(
            Modifier
                .background(fill, shape)
                .border(HftOutline.Width, HftColors.Ink, shape)
                .padding(16.dp),
            content = content,
        )
    }
}
