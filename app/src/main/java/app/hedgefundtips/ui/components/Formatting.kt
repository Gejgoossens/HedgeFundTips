package app.hedgefundtips.ui.components

import java.math.BigDecimal
import java.math.RoundingMode

private const val MINUS = '−'

/** Formats [value] with an explicit sign: "+1.25", "−0.40", "0.00" (a zero has no sign). Uses a real minus sign. */
fun formatSigned(value: BigDecimal, decimals: Int = 2, suffix: String = ""): String {
    val rounded = value.setScale(decimals, RoundingMode.HALF_UP)
    val sign = when (rounded.signum()) {
        1 -> "+"
        -1 -> MINUS.toString()
        else -> ""
    }
    return sign + rounded.abs().toPlainString() + suffix
}

/** Direction of a change, for colour and for the screen reader. */
enum class Direction { Up, Down, Flat }

fun directionOf(value: BigDecimal, decimals: Int = 2): Direction =
    when (value.setScale(decimals, RoundingMode.HALF_UP).signum()) {
        1 -> Direction.Up
        -1 -> Direction.Down
        else -> Direction.Flat
    }
