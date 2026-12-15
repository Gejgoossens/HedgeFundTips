package app.hedgefundtips.ui.navigation

import kotlinx.serialization.Serializable

/** Navigation destinations. The three tabs are top level; the rest push on top of them. */
@Serializable
data object TodayRoute

@Serializable
data object PortfolioRoute

@Serializable
data object EpisodesRoute

/**
 * Deep link into an episode, e.g. from the new-episode notification (#5):
 * an intent to MainActivity with data `hedgefundtips://episode/<number>`.
 */
const val EPISODE_DEEP_LINK_BASE = "hedgefundtips://episode"

@Serializable
data class EpisodeRoute(val number: Int)

@Serializable
data class StockRoute(val ticker: String)

/** What Tom said about [ticker] (as the episode spells it) in episode [episode] (#38). */
@Serializable
data class MentionRoute(val episode: Int, val ticker: String)

@Serializable
data object AddRoute

/** Edit or delete the position in [ticker]; the argument name matches EDIT_TICKER_ARG. */
@Serializable
data class EditPositionRoute(val ticker: String)

@Serializable
data object SettingsRoute
