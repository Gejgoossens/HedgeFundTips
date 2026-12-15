package app.hedgefundtips.data.episodes

import app.hedgefundtips.domain.episodes.Episode
import app.hedgefundtips.domain.episodes.SectorSignal
import app.hedgefundtips.domain.episodes.Sentiment
import app.hedgefundtips.domain.episodes.TickerMention
import java.time.LocalDate
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

private val summarySerializer = ListSerializer(String.serializer())

internal data class EpisodeRows(
    val episode: EpisodeEntity,
    val tickers: List<EpisodeTickerEntity>,
    val sectors: List<EpisodeSectorEntity>,
)

/** Throws [java.time.format.DateTimeParseException] for a bad date, so a broken file is never stored. */
internal fun EpisodeDto.toRows(sha: String): EpisodeRows {
    LocalDate.parse(date)
    return EpisodeRows(
        episode = EpisodeEntity(
            number = episode,
            date = date,
            url = url,
            titleNl = titleNl,
            summaryNlJson = EpisodeJson.encodeToString(summarySerializer, summaryNl),
            sha = sha,
            videoUrl = videoUrl?.takeIf { it.startsWith("https://www.youtube.com/") },
        ),
        tickers = tickers.mapIndexed { i, t ->
            EpisodeTickerEntity(
                episodeNumber = episode,
                position = i,
                ticker = t.ticker.trim().uppercase(),
                sentiment = Sentiment.parse(t.sentiment).name,
                noteNl = t.noteNl,
                theme = t.theme,
                detailNl = t.detailNl?.takeIf { it.isNotBlank() },
                quote = t.quote?.takeIf { it.isNotBlank() },
                timestamp = t.timestamp?.takeIf { it.isNotBlank() },
            )
        },
        sectors = sectors.mapIndexed { i, s ->
            EpisodeSectorEntity(
                episodeNumber = episode,
                position = i,
                sector = s.sector,
                sentiment = Sentiment.parse(s.sentiment).name,
                horizon = s.horizon,
                noteNl = s.noteNl,
            )
        },
    )
}

internal fun EpisodeWithDetails.toDomain() = Episode(
    number = episode.number,
    date = LocalDate.parse(episode.date),
    url = episode.url,
    titleNl = episode.titleNl,
    summaryNl = EpisodeJson.decodeFromString(summarySerializer, episode.summaryNlJson),
    tickers = tickers.sortedBy { it.position }.map {
        TickerMention(
            ticker = it.ticker,
            sentiment = Sentiment.parse(it.sentiment),
            noteNl = it.noteNl,
            theme = it.theme,
            detailNl = it.detailNl,
            quote = it.quote,
            timestamp = it.timestamp,
        )
    },
    sectors = sectors.sortedBy { it.position }.map {
        SectorSignal(it.sector, Sentiment.parse(it.sentiment), it.noteNl, it.horizon)
    },
    videoUrl = episode.videoUrl,
)
