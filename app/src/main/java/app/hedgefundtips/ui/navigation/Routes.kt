package app.hedgefundtips.ui.navigation

import kotlinx.serialization.Serializable

/** Navigation destinations. The three tabs are top level; the rest push on top of them. */
@Serializable
data object TodayRoute

@Serializable
data object PortfolioRoute

@Serializable
data object EpisodesRoute

@Serializable
data class EpisodeRoute(val number: Int)

@Serializable
data class StockRoute(val ticker: String)

@Serializable
data object AddRoute
