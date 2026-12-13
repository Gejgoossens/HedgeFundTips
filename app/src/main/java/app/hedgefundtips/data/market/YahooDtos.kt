package app.hedgefundtips.data.market

import java.math.BigDecimal
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.jsonPrimitive

internal val YahooJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
}

/** Reads a JSON number from its exact text, so prices never pass through Double. */
internal object JsonBigDecimalSerializer : KSerializer<BigDecimal> {
    override val descriptor = PrimitiveSerialDescriptor("JsonBigDecimal", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): BigDecimal {
        val primitive = (decoder as JsonDecoder).decodeJsonElement().jsonPrimitive
        return BigDecimal(primitive.content)
    }

    override fun serialize(encoder: Encoder, value: BigDecimal) = encoder.encodeString(value.toPlainString())
}

@Serializable
internal data class SearchResponseDto(val quotes: List<SearchQuoteDto> = emptyList())

@Serializable
internal data class SearchQuoteDto(
    val symbol: String? = null,
    val shortname: String? = null,
    val longname: String? = null,
    val exchange: String? = null,
    val exchDisp: String? = null,
    val quoteType: String? = null,
)

@Serializable
internal data class ChartResponseDto(val chart: ChartEnvelopeDto)

@Serializable
internal data class ChartEnvelopeDto(
    val result: List<ChartResultDto>? = null,
    val error: YahooErrorDto? = null,
)

@Serializable
internal data class YahooErrorDto(val code: String? = null, val description: String? = null)

@Serializable
internal data class ChartResultDto(
    val meta: ChartMetaDto,
    val timestamp: List<Long>? = null,
    val indicators: IndicatorsDto? = null,
)

@Serializable
internal data class ChartMetaDto(
    val symbol: String,
    val currency: String? = null,
    @Serializable(with = JsonBigDecimalSerializer::class) val regularMarketPrice: BigDecimal? = null,
    @Serializable(with = JsonBigDecimalSerializer::class) val previousClose: BigDecimal? = null,
    @Serializable(with = JsonBigDecimalSerializer::class) val chartPreviousClose: BigDecimal? = null,
    val regularMarketTime: Long? = null,
)

@Serializable
internal data class IndicatorsDto(val quote: List<QuoteIndicatorDto>? = null)

@Serializable
internal data class QuoteIndicatorDto(
    val close: List<
        @Serializable(with = JsonBigDecimalSerializer::class)
        BigDecimal?,
        >? = null,
)
