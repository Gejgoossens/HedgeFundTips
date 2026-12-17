package app.hedgefundtips.data.episodes

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Wire format of the `data` branch files. Unknown fields are ignored so the pipeline can add fields safely. */
internal val EpisodeJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
}

@Serializable
internal data class IndexDto(
    val updated: String? = null,
    val episodes: List<IndexEntryDto> = emptyList(),
)

@Serializable
internal data class IndexEntryDto(
    val episode: Int,
    val date: String? = null,
    val sha: String,
)

@Serializable
internal data class EpisodeDto(
    val episode: Int,
    val date: String,
    val url: String = "",
    @SerialName("title_nl") val titleNl: String = "",
    @SerialName("summary_nl") val summaryNl: List<String> = emptyList(),
    val tickers: List<TickerDto> = emptyList(),
    val sectors: List<SectorDto> = emptyList(),
    @SerialName("video_url") val videoUrl: String? = null,
)

/** `sentiment` is read as text so an unknown value never fails the whole episode. */
@Serializable
internal data class TickerDto(
    val ticker: String,
    val sentiment: String? = null,
    @SerialName("note_nl") val noteNl: String = "",
    val theme: String? = null,
    @SerialName("detail_nl") val detailNl: String? = null,
    val quote: String? = null,
    val timestamp: String? = null,
)

@Serializable
internal data class SectorDto(
    val sector: String,
    val sentiment: String? = null,
    val horizon: String? = null,
    @SerialName("note_nl") val noteNl: String = "",
)
