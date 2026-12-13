package app.hedgefundtips.data.market

import java.math.BigDecimal
import kotlinx.serialization.Serializable

/** Yahoo's v10 quoteSummary response. Every module and field is optional: ETFs leave many of them out. */
@Serializable
internal data class QuoteSummaryResponseDto(val quoteSummary: QuoteSummaryEnvelopeDto)

@Serializable
internal data class QuoteSummaryEnvelopeDto(
    val result: List<QuoteSummaryResultDto>? = null,
    val error: YahooErrorDto? = null,
)

@Serializable
internal data class QuoteSummaryResultDto(
    val summaryDetail: SummaryDetailDto? = null,
    val assetProfile: AssetProfileDto? = null,
    val calendarEvents: CalendarEventsDto? = null,
    val price: SummaryPriceDto? = null,
)

/** Yahoo wraps numbers as {"raw": 1.23, "fmt": "1.23"}; an empty object means "not available". */
@Serializable
internal data class RawNumberDto(@Serializable(with = JsonBigDecimalSerializer::class) val raw: BigDecimal? = null)

@Serializable
internal data class RawTimeDto(val raw: Long? = null)

@Serializable
internal data class SummaryDetailDto(
    val currency: String? = null,
    val marketCap: RawNumberDto? = null,
    val trailingPE: RawNumberDto? = null,
    val dividendYield: RawNumberDto? = null,
    /** ETFs report their distribution yield here instead of [dividendYield]. */
    val yield: RawNumberDto? = null,
    val fiftyTwoWeekLow: RawNumberDto? = null,
    val fiftyTwoWeekHigh: RawNumberDto? = null,
)

@Serializable
internal data class AssetProfileDto(val sector: String? = null, val industry: String? = null)

@Serializable
internal data class CalendarEventsDto(val earnings: EarningsDto? = null)

@Serializable
internal data class EarningsDto(val earningsDate: List<RawTimeDto>? = null)

@Serializable
internal data class SummaryPriceDto(val currency: String? = null, val marketCap: RawNumberDto? = null)

/** The news part of the v1 search response. */
@Serializable
internal data class NewsSearchResponseDto(val news: List<NewsDto> = emptyList())

@Serializable
internal data class NewsDto(
    val title: String? = null,
    val publisher: String? = null,
    val link: String? = null,
    val providerPublishTime: Long? = null,
)
