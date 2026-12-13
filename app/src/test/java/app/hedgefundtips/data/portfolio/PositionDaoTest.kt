package app.hedgefundtips.data.portfolio

import app.hedgefundtips.domain.portfolio.PositionType
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

private class FakeDao : PositionDao() {
    val rows = mutableListOf<PositionEntity>()
    private var nextId = 1L

    override fun observeAll(): Flow<List<PositionEntity>> = flowOf(rows.toList())

    override suspend fun find(ticker: String, exchange: String) =
        rows.firstOrNull { it.ticker == ticker && it.exchange == exchange }

    override suspend fun insert(entity: PositionEntity): Long {
        rows += entity.copy(id = nextId)
        return nextId++
    }

    override suspend fun update(entity: PositionEntity) {
        rows[rows.indexOfFirst { it.id == entity.id }] = entity
    }

    override suspend fun delete(id: Long) {
        rows.removeAll { it.id == id }
    }

    override suspend fun deleteAll() = rows.clear()
}

class PositionDaoTest {
    private fun e(ticker: String, qty: String) =
        PositionEntity(0, ticker, "X", "Demo", PositionType.ETF, BigDecimal(qty), BigDecimal("1.5"), "EUR")

    @Test
    fun mergeOverwritesSameTickerAndAddsNew() = runTest {
        val dao = FakeDao()
        dao.insert(e("AAA", "1"))
        dao.merge(listOf(e("AAA", "5"), e("BBB", "2")))
        assertEquals(listOf("AAA" to "5", "BBB" to "2"), dao.rows.map { it.ticker to it.quantity.toPlainString() })
        assertEquals(1L, dao.rows[0].id)
    }

    @Test
    fun replaceAllDropsOldRows() = runTest {
        val dao = FakeDao()
        dao.insert(e("AAA", "1"))
        dao.replaceAll(listOf(e("BBB", "2")))
        assertEquals(listOf("BBB"), dao.rows.map { it.ticker })
    }

    @Test
    fun repositoryAddUpdateDelete() = runTest {
        val repo = RoomPositionRepository(FakeDao())
        val id = repo.add(e("AAA", "1").toDomain())
        repo.update(e("AAA", "3").toDomain().copy(id = id))
        val list = repo.observePositions().first()
        assertEquals(BigDecimal("3"), list.single().quantity)
        repo.delete(id)
        assertEquals(0, repo.observePositions().first().size)
    }
}
