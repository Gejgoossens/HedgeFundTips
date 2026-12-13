package app.hedgefundtips.data.portfolio

import androidx.room.TypeConverter
import app.hedgefundtips.domain.portfolio.PositionType
import java.math.BigDecimal

/** BigDecimal is stored as its exact text, never as a floating point number. */
class Converters {
    @TypeConverter
    fun bigDecimalToString(value: BigDecimal): String = value.toPlainString()

    @TypeConverter
    fun stringToBigDecimal(value: String): BigDecimal = BigDecimal(value)

    @TypeConverter
    fun typeToString(value: PositionType): String = value.name

    @TypeConverter
    fun stringToType(value: String): PositionType = PositionType.valueOf(value)
}
