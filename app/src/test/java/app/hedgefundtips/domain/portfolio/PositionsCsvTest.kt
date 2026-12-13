package app.hedgefundtips.domain.portfolio

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

// Made-up positions only: this repo is public.
class PositionsCsvTest {
    @Test
    fun readsEveryColumnWithSemicolons() {
        val result = PositionsCsv.parse(
            """
            ticker;name;exchange;type;quantity;average_price;currency
            AAA;Demo One;NASDAQ;STOCK;12.5;40.25;EUR
            DEMW.DE;Demo World;XETRA;ETF;3;101,5;eur
            """.trimIndent(),
        )
        assertEquals(emptyList<Int>(), result.skippedLines)
        assertEquals(
            listOf(
                Position(
                    0,
                    "AAA",
                    "NASDAQ",
                    "Demo One",
                    PositionType.STOCK,
                    BigDecimal("12.5"),
                    BigDecimal("40.25"),
                    "EUR",
                ),
                Position(
                    0,
                    "DEMW.DE",
                    "XETRA",
                    "Demo World",
                    PositionType.ETF,
                    BigDecimal("3"),
                    BigDecimal("101.5"),
                    "EUR",
                ),
            ),
            result.positions,
        )
    }

    @Test
    fun commasOptionalColumnsAndAnyColumnOrder() {
        val result = PositionsCsv.parse("currency,quantity,ticker,average_price\nUSD,2,bbb,0\n\n")
        val position = result.positions.single()
        assertEquals("BBB", position.ticker)
        assertEquals("BBB", position.name)
        assertEquals("", position.exchange)
        assertEquals(PositionType.STOCK, position.type)
        assertEquals(BigDecimal("0"), position.averageBuyPrice)
    }

    @Test
    fun badLinesAreSkippedAndReportedTheRestImports() {
        val result = PositionsCsv.parse(
            """
            ticker;quantity;average_price;currency
            AAA;1;10;EUR
            BBB;0;10;EUR
            ;1;10;EUR
            CCC;1;ten;EUR
            DDD;1;10;EURO
            EEE;1;10
            """.trimIndent(),
        )
        assertEquals(listOf("AAA"), result.positions.map { it.ticker })
        assertEquals(listOf(3, 4, 5, 6, 7), result.skippedLines)
    }

    @Test
    fun noQuotingExtraCellsAreSkippedAndCommaFilesNeedDecimalPoints() {
        val result = PositionsCsv.parse(
            "ticker,name,quantity,average_price,currency\nAAA,\"Demo, Inc\",1,1,EUR\nBBB,B,1,1,5,EUR",
        )
        assertEquals(listOf(2, 3), result.skippedLines)
        val semicolons = PositionsCsv.parse("ticker;quantity;average_price;currency\nCCC;1;1,5;EUR")
        assertEquals(BigDecimal("1.5"), semicolons.positions.single().averageBuyPrice)
    }

    @Test
    fun aMissingNameOrTypeIsMarkedAsNotGiven() {
        val row = PositionsCsv.parse("ticker;name;type;quantity;average_price;currency\nAAA;;;1;1;EUR").rows.single()
        assertFalse(row.nameGiven)
        assertFalse(row.typeGiven)
    }

    @Test
    fun anUnknownTypeIsSkipped() {
        val result = PositionsCsv.parse("ticker;type;quantity;average_price;currency\nAAA;BOND;1;1;EUR")
        assertEquals(listOf(2), result.skippedLines)
    }

    @Test
    fun aFileWithoutTheRequiredColumnsImportsNothing() {
        val result = PositionsCsv.parse("symbol;amount\nAAA;1")
        assertFalse(result.headerOk)
        assertEquals(emptyList<Position>(), result.positions)
        assertEquals(listOf(2), result.skippedLines)
        assertFalse(PositionsCsv.parse("").headerOk)
    }
}
