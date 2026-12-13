package app.hedgefundtips.data.portfolio

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
abstract class PositionDao {
    @Query("SELECT * FROM positions ORDER BY name COLLATE NOCASE")
    abstract fun observeAll(): Flow<List<PositionEntity>>

    @Query("SELECT * FROM positions WHERE ticker = :ticker AND exchange = :exchange")
    abstract suspend fun find(ticker: String, exchange: String): PositionEntity?

    @Insert
    abstract suspend fun insert(entity: PositionEntity): Long

    @Update
    abstract suspend fun update(entity: PositionEntity)

    @Query("DELETE FROM positions WHERE id = :id")
    abstract suspend fun delete(id: Long)

    @Query("DELETE FROM positions")
    abstract suspend fun deleteAll()

    /** Import "replace": everything is swapped for [entities] in one transaction. */
    @Transaction
    open suspend fun replaceAll(entities: List<PositionEntity>) {
        deleteAll()
        entities.forEach { insert(it.copy(id = 0)) }
    }

    /** Import "merge": a position with the same ticker and exchange is overwritten, others are added. */
    @Transaction
    open suspend fun merge(entities: List<PositionEntity>) {
        entities.forEach { incoming ->
            val existing = find(incoming.ticker, incoming.exchange)
            if (existing == null) insert(incoming.copy(id = 0)) else update(incoming.copy(id = existing.id))
        }
    }
}
