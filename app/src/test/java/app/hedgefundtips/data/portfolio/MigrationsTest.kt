package app.hedgefundtips.data.portfolio

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File
import java.lang.reflect.Proxy
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The hand-written migrations must create exactly the tables and indices Room exported for the new version.
 * Room checks this again on the phone when the database opens; this catches a mistake before that.
 */
class MigrationsTest {
    private fun schema(version: Int): JsonObject {
        val file = File("schemas/app.hedgefundtips.data.portfolio.AppDatabase/$version.json")
        return Json.parseToJsonElement(file.readText()).jsonObject.getValue("database").jsonObject
    }

    /** CREATE statements for the tables in [to] that are not in [from], as Room writes them. */
    private fun expectedStatements(from: Int, to: Int): List<String> {
        val old = schema(
            from,
        ).getValue("entities").jsonArray.map { it.jsonObject.getValue("tableName").jsonPrimitive.content }
        return schema(to).getValue("entities").jsonArray.map { it.jsonObject }
            .filter { it.getValue("tableName").jsonPrimitive.content !in old }
            .flatMap { entity ->
                val table = entity.getValue("tableName").jsonPrimitive.content
                val indices = entity["indices"]?.jsonArray.orEmpty().map { it.jsonObject.getValue("createSql") }
                (listOf(entity.getValue("createSql")) + indices).map {
                    it.jsonPrimitive.content.replace("\${TABLE_NAME}", table)
                }
            }
    }

    private fun recordedStatements(migration: Migration): List<String> {
        val statements = mutableListOf<String>()
        val db = Proxy.newProxyInstance(
            javaClass.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java),
        ) { _, method, args ->
            if (method.name == "execSQL") statements += args[0] as String
            null
        } as SupportSQLiteDatabase
        migration.migrate(db)
        return statements
    }

    @Test
    fun migration1To2CreatesTheEpisodeTables() {
        assertEquals(expectedStatements(1, 2).sorted(), recordedStatements(Migrations.MIGRATION_1_2).sorted())
    }

    @Test
    fun migration2To3CreatesTheMarketCacheTables() {
        assertEquals(expectedStatements(2, 3).sorted(), recordedStatements(Migrations.MIGRATION_2_3).sorted())
    }

    @Test
    fun migration3To4CreatesTheKeyStatsAndNewsCache() {
        assertEquals(expectedStatements(3, 4).sorted(), recordedStatements(Migrations.MIGRATION_3_4).sorted())
    }
}
