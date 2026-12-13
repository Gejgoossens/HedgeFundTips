package app.hedgefundtips.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.hedgefundtips.R
import app.hedgefundtips.ui.components.AddButton
import app.hedgefundtips.ui.components.PillNavigationBar
import app.hedgefundtips.ui.components.PillTab
import app.hedgefundtips.ui.placeholder.PlaceholderScreen
import app.hedgefundtips.ui.theme.HftBrushes
import kotlin.reflect.KClass

private data class TopLevel(val route: Any, val routeClass: KClass<*>, val label: Int)

private val topLevels = listOf(
    TopLevel(TodayRoute, TodayRoute::class, R.string.tab_today),
    TopLevel(PortfolioRoute, PortfolioRoute::class, R.string.tab_portfolio),
    TopLevel(EpisodesRoute, EpisodesRoute::class, R.string.tab_episodes),
)

/** App shell: the blue-to-peach background, the navigation graph and the floating pill navigation. */
@Composable
fun HftApp(navController: NavHostController = rememberNavController()) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    // The pill is only shown on the three tabs; detail and add screens take the full screen and Back leaves them.
    val showNavigation = topLevels.any { destination?.hasRoute(it.routeClass) == true }

    Box(Modifier.fillMaxSize().background(HftBrushes.Background)) {
        NavHost(navController, startDestination = TodayRoute) {
            composable<TodayRoute> { PlaceholderScreen(stringResource(R.string.tab_today)) }
            composable<PortfolioRoute> { PlaceholderScreen(stringResource(R.string.tab_portfolio)) }
            composable<EpisodesRoute> { PlaceholderScreen(stringResource(R.string.tab_episodes)) }
            composable<EpisodeRoute> {
                val route = it.toRoute<EpisodeRoute>()
                PlaceholderScreen(stringResource(R.string.screen_episode), detail = "#${route.number}")
            }
            composable<StockRoute> {
                val route = it.toRoute<StockRoute>()
                PlaceholderScreen(stringResource(R.string.screen_stock), detail = route.ticker)
            }
            composable<AddRoute> { PlaceholderScreen(stringResource(R.string.add_position)) }
        }
        if (showNavigation) {
            Row(
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PillNavigationBar(
                    topLevels.map { tab ->
                        PillTab(
                            label = stringResource(tab.label),
                            selected = destination?.hasRoute(tab.routeClass) == true,
                            onClick = { navController.navigateToTab(tab.route) },
                        )
                    },
                )
                AddButton(onClick = { navController.navigate(AddRoute) })
            }
        }
    }
}

private fun NavHostController.navigateToTab(route: Any) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
