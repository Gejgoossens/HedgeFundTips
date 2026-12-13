package app.hedgefundtips.ui.components

private const val MIDDLE = 0.5f

/** A point on the chart canvas, in pixels. */
data class ChartPoint(val x: Float, val y: Float)

/**
 * Maps [values] (oldest first) onto a canvas of [width] x [height]: x evenly spread, y inverted so higher values are
 * higher on screen. A flat series is drawn in the middle. Fewer than two values give no line.
 */
fun chartPoints(values: List<Float>, width: Float, height: Float): List<ChartPoint> {
    if (values.size < 2) return emptyList()
    val min = values.min()
    val range = values.max() - min
    val step = width / (values.size - 1)
    return values.mapIndexed { i, v ->
        val fraction = if (range == 0f) MIDDLE else (v - min) / range
        ChartPoint(x = i * step, y = height - fraction * height)
    }
}
