package app.hedgefundtips.domain.episodes

import java.time.LocalDate

/** What Tom said about a ticker or sector. [UNKNOWN] is the fallback for values this app version doesn't know. */
enum class Sentiment {
    POSITIVE,
    NEUTRAL,
    NEGATIVE,
    UNKNOWN,
    ;

    companion object {
        fun parse(value: String?): Sentiment = entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) }
            ?: UNKNOWN
    }
}

/**
 * What Tom said about one ticker in one episode. [detailNl], [quote] and [timestamp] are the fuller story for the
 * mention screen (#38); older episodes may not have them. [quote] and [timestamp] are copied from the source.
 */
data class TickerMention(
    val ticker: String,
    val sentiment: Sentiment,
    val noteNl: String,
    val theme: String? = null,
    val detailNl: String? = null,
    val quote: String? = null,
    val timestamp: String? = null,
)

data class SectorSignal(
    val sector: String,
    val sentiment: Sentiment,
    val noteNl: String,
    val horizon: String? = null,
)

/** One *Hedge Fund Tips* episode as published by the pipeline (docs/spec.md, Episode JSON). */
data class Episode(
    val number: Int,
    val date: LocalDate,
    val url: String,
    val titleNl: String,
    val summaryNl: List<String>,
    val tickers: List<TickerMention>,
    val sectors: List<SectorSignal>,
    /** The episode on YouTube (#40), when the pipeline found it. */
    val videoUrl: String? = null,
)
