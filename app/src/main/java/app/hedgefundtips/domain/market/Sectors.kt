package app.hedgefundtips.domain.market

/**
 * The one mapping between market data sectors (Yahoo's sector and industry) and the sector names the episode
 * pipeline writes (English, lower case, e.g. `semiconductors`). A holding gets its broad sector and, where the
 * industry is more specific, that name too, so a signal on either one touches it.
 */
object Sectors {
    /** Yahoo sector -> pipeline name. */
    private val BROAD = mapOf(
        "technology" to "technology",
        "financial services" to "financials",
        "financial" to "financials",
        "healthcare" to "healthcare",
        "energy" to "energy",
        "industrials" to "industrials",
        "consumer cyclical" to "consumer discretionary",
        "consumer defensive" to "consumer staples",
        "basic materials" to "materials",
        "real estate" to "real estate",
        "utilities" to "utilities",
        "communication services" to "communication services",
    )

    /** Start of a Yahoo industry -> pipeline name. First match wins. */
    private val INDUSTRY_PREFIXES = listOf(
        "semiconductor" to "semiconductors",
        "software" to "software",
        "banks" to "banks",
        "insurance" to "insurance",
        "biotechnology" to "biotech",
        "drug manufacturers" to "pharma",
        "aerospace & defense" to "defense",
        "auto manufacturers" to "autos",
        "auto parts" to "autos",
        "gold" to "gold",
        "oil & gas" to "oil & gas",
        "uranium" to "uranium",
        "reit" to "real estate",
        "airlines" to "airlines",
        "internet retail" to "retail",
        "specialty retail" to "retail",
        "discount stores" to "retail",
    )

    /** Words a summary may use for the same sector -> the canonical pipeline name. */
    private val ALIASES = mapOf(
        "semis" to "semiconductors",
        "semiconductor" to "semiconductors",
        "chips" to "semiconductors",
        "chipmakers" to "semiconductors",
        "tech" to "technology",
        "bank" to "banks",
        "financial" to "financials",
        "financial services" to "financials",
        "biotechnology" to "biotech",
        "pharmaceuticals" to "pharma",
        "health care" to "healthcare",
        "defence" to "defense",
        "aerospace & defense" to "defense",
        "oil" to "oil & gas",
        "oil and gas" to "oil & gas",
        "auto" to "autos",
        "automakers" to "autos",
        "reits" to "real estate",
        "consumer cyclical" to "consumer discretionary",
        "consumer defensive" to "consumer staples",
        "basic materials" to "materials",
        "communication" to "communication services",
    )

    /** A pipeline (or alias) sector name in canonical form, e.g. "Semis " -> "semiconductors". */
    fun normalize(name: String): String {
        val clean = name.trim().lowercase().replace(Regex("\\s+"), " ")
        return ALIASES[clean] ?: clean
    }

    /** The pipeline names a holding with this market data sector and industry belongs to; empty when unknown. */
    fun forHolding(sector: String?, industry: String?): Set<String> {
        val names = mutableSetOf<String>()
        sector?.trim()?.lowercase()?.let { s -> BROAD[s]?.let(names::add) }
        industry?.trim()?.lowercase()?.let { i ->
            INDUSTRY_PREFIXES.firstOrNull { (prefix, _) -> i.startsWith(prefix) }?.let { names += it.second }
        }
        return names
    }

    /** True when a sector signal named [signal] touches a holding with this sector and industry. */
    fun touches(signal: String, sector: String?, industry: String?): Boolean =
        normalize(signal) in forHolding(sector, industry)
}
