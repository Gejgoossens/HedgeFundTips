package app.hedgefundtips.data.portfolio

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import app.hedgefundtips.domain.portfolio.Position
import app.hedgefundtips.domain.portfolio.PositionType
import java.math.BigDecimal

@Entity(tableName = "positions", indices = [Index(value = ["ticker", "exchange"], unique = true)])
data class PositionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ticker: String,
    val exchange: String,
    val name: String,
    val type: PositionType,
    /** Stored as exact decimal text, see [Converters]. */
    val quantity: BigDecimal,
    val averageBuyPrice: BigDecimal,
    val currency: String,
)

internal fun PositionEntity.toDomain() = Position(id, ticker, exchange, name, type, quantity, averageBuyPrice, currency)

internal fun Position.toEntity() = PositionEntity(id, ticker, exchange, name, type, quantity, averageBuyPrice, currency)
