package app.hedgefundtips.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.hedgefundtips.ui.theme.HedgeFundTipsTheme
import app.hedgefundtips.ui.theme.HftBrushes

/** Line chart of [values] (oldest first) in the design v3 blue-to-orange gradient, drawn with Canvas. */
@Composable
fun GradientLineChart(
    values: List<Float>,
    contentDescription: String,
    modifier: Modifier = Modifier,
    lineBrush: Brush = HftBrushes.BlueToOrange,
) {
    Canvas(
        modifier
            .fillMaxWidth()
            .height(160.dp)
            .padding(vertical = 4.dp)
            .semantics { this.contentDescription = contentDescription },
    ) {
        val strokeWidth = 3.dp.toPx()
        val inset = strokeWidth / 2
        val points = chartPoints(values, size.width, size.height - strokeWidth)
        if (points.isNotEmpty()) {
            val path = Path()
            points.forEachIndexed { i, p ->
                val offset = Offset(p.x, p.y + inset)
                if (i == 0) path.moveTo(offset.x, offset.y) else path.lineTo(offset.x, offset.y)
            }
            drawPath(
                path,
                brush = lineBrush,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun GradientLineChartPreview() {
    HedgeFundTipsTheme {
        GradientLineChart(listOf(10f, 12f, 11f, 15f, 14f, 18f, 17f, 21f), contentDescription = "Example chart")
    }
}
