package app.hedgefundtips.domain.market

/**
 * The one place that decides whether two ticker symbols mean the same holding.
 *
 * - Case and spacing don't matter, and share classes match in any spelling: `BRK.B`, `BRK-B`, `brk/b`.
 * - A Yahoo exchange suffix is ignored, so Tom's `ASML` (US listing) matches a holding `ASML.AS`, and
 *   `SAP.DE` matches `SAP`. Rarely two different companies share a root on different exchanges
 *   (e.g. `AI` and `AI.PA`); the app accepts that over missing a holding Tom talked about.
 * - Only suffixes in [EXCHANGE_SUFFIXES] are exchanges; any other `.X` is a share class and kept. The single
 *   letters `L` (London), `F` (Frankfurt), `T` (Tokyo) and `V` (TSX Venture) count as exchanges; US share classes
 *   are `A`, `B`, `C` in practice. Prague (`PR`) is left out so a preferred share (`XYZ.PR`) is never dropped.
 * - Because of this, two positions such as `AI` and `AI.PA` count as one holding when matching episodes.
 */
object SymbolMatcher {
    /** Yahoo's exchange suffixes for the markets the owner may hold (Europe, North America, Asia-Pacific). */
    private val EXCHANGE_SUFFIXES = setOf(
        "AS", "BR", "PA", "LS", "DE", "F", "MU", "SG", "BE", "DU", "HM", "HA", "L", "IL", "MI", "MC", "SW",
        "VI", "IR", "CO", "ST", "OL", "HE", "WA", "AT", "TO", "V", "NE", "CN", "AX", "NZ", "HK", "T",
        "SI", "KS", "KQ", "TW", "SS", "SZ",
    )

    /** The comparable form of [symbol]: upper case, share class with a dot, exchange suffix dropped. */
    fun key(symbol: String): String {
        val clean = symbol.trim().uppercase().replace('-', '.').replace('/', '.')
        val suffix = clean.substringAfterLast('.', missingDelimiterValue = "")
        val root = clean.substringBeforeLast('.')
        return if (suffix in EXCHANGE_SUFFIXES && root.isNotEmpty()) root else clean
    }

    fun matches(a: String, b: String): Boolean = key(a) == key(b)
}
