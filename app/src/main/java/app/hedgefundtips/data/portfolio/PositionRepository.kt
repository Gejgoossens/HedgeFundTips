package app.hedgefundtips.data.portfolio

import app.hedgefundtips.domain.portfolio.Position
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface PositionRepository {
    fun observePositions(): Flow<List<Position>>

    suspend fun add(position: Position): Long

    suspend fun update(position: Position)

    suspend fun delete(id: Long)

    /** Importer: swap all positions for [positions]. */
    suspend fun replaceAll(positions: List<Position>)

    /** Importer: add new positions, overwrite those with the same ticker and exchange. */
    suspend fun merge(positions: List<Position>)
}

class RoomPositionRepository @Inject constructor(private val dao: PositionDao) : PositionRepository {
    override fun observePositions(): Flow<List<Position>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun add(position: Position): Long = dao.insert(position.toEntity().copy(id = 0))

    override suspend fun update(position: Position) = dao.update(position.toEntity())

    override suspend fun delete(id: Long) = dao.delete(id)

    override suspend fun replaceAll(positions: List<Position>) = dao.replaceAll(positions.map { it.toEntity() })

    override suspend fun merge(positions: List<Position>) = dao.merge(positions.map { it.toEntity() })
}
