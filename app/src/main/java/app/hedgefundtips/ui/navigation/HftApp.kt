package app.hedgefundtips.ui.navigation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navDeepLink
import app.hedgefundtips.R
import app.hedgefundtips.ui.components.AddButton
import app.hedgefundtips.ui.components.PillNavigationBar
import app.hedgefundtips.ui.components.PillTab
import app.hedgefundtips.ui.components.openWebLink
import app.hedgefundtips.ui.episodes.EpisodeScreen
import app.hedgefundtips.ui.episodes.EpisodeViewModel
import app.hedgefundtips.ui.episodes.EpisodesScreen
import app.hedgefundtips.ui.episodes.EpisodesViewModel
import app.hedgefundtips.ui.episodes.MentionActions
import app.hedgefundtips.ui.episodes.MentionScreen
import app.hedgefundtips.ui.episodes.MentionViewModel
import app.hedgefundtips.ui.portfolio.PortfolioScreen
import app.hedgefundtips.ui.portfolio.PortfolioViewModel
import app.hedgefundtips.ui.portfolio.PositionImportViewModel
import app.hedgefundtips.ui.positions.PositionFormActions
import app.hedgefundtips.ui.positions.PositionFormScreen
import app.hedgefundtips.ui.positions.PositionFormViewModel
import app.hedgefundtips.ui.settings.SettingsScreen
import app.hedgefundtips.ui.settings.SettingsViewModel
import app.hedgefundtips.ui.stock.StockActions
import app.hedgefundtips.ui.stock.StockScreen
import app.hedgefundtips.ui.stock.StockViewModel
import app.hedgefundtips.ui.theme.HftBrushes
import app.hedgefundtips.ui.today.TodayScreen
import app.hedgefundtips.ui.today.TodayViewModel
import kotlin.reflect.KClass

/** Any file: phones label downloaded .csv files inconsistently, and the parser rejects anything that isn't one. */
private val CSV_TYPES = arrayOf("*/*")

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
            composable<TodayRoute> {
                val viewModel: TodayViewModel = hiltViewModel()
                val state by viewModel.state.collectAsState()
                TodayScreen(
                    state = state,
                    onSelectRange = viewModel::selectRange,
                    onOpenEpisode = { navController.navigate(EpisodeRoute(it)) },
                    onAddPosition = { navController.navigate(AddRoute) },
                    onOpenStock = { navController.navigate(StockRoute(it)) },
                    onOpenSettings = { navController.navigate(SettingsRoute) },
                )
            }
            composable<SettingsRoute> {
                val viewModel: SettingsViewModel = hiltViewModel()
                val state by viewModel.state.collectAsState()
                SettingsScreen(state, viewModel::setHeadwindAlerts, onBack = { navController.popBackStack() })
            }
            composable<PortfolioRoute> {
                val viewModel: PortfolioViewModel = hiltViewModel()
                val state by viewModel.state.collectAsState()
                val importer: PositionImportViewModel = hiltViewModel()
                val importOutcome by importer.state.collectAsState()
                // The system file picker: no permission needed, the app only gets the one file the owner picks.
                val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                    uri?.let { importer.import(it.toString()) }
                }
                PortfolioScreen(
                    state = state,
                    onRefresh = viewModel::refresh,
                    onSelectFilter = viewModel::selectFilter,
                    onOpenStock = { navController.navigate(StockRoute(it)) },
                    onAddPosition = { navController.navigate(AddRoute) },
                    importOutcome = importOutcome,
                    onImport = { picker.launch(CSV_TYPES) },
                    onSelectView = viewModel::selectView,
                    onOpenEpisode = { navController.navigate(EpisodeRoute(it)) },
                )
            }
            composable<EpisodesRoute> {
                val viewModel: EpisodesViewModel = hiltViewModel()
                val rows by viewModel.rows.collectAsState()
                val refreshing by viewModel.refreshing.collectAsState()
                EpisodesScreen(
                    rows,
                    onOpenEpisode = { navController.navigate(EpisodeRoute(it)) },
                    refreshing = refreshing,
                    onRefresh = viewModel::refresh,
                )
            }
            composable<EpisodeRoute>(
                deepLinks = listOf(navDeepLink<EpisodeRoute>(basePath = EPISODE_DEEP_LINK_BASE)),
            ) {
                val viewModel: EpisodeViewModel = hiltViewModel()
                val state by viewModel.state.collectAsState()
                val uriHandler = LocalUriHandler.current
                EpisodeScreen(
                    state = state,
                    onBack = { if (!navController.popBackStack()) navController.navigate(TodayRoute) },
                    onOpenLink = { uriHandler.openWebLink(it) },
                    onOpenMention = { number, ticker -> navController.navigate(MentionRoute(number, ticker)) },
                )
            }
            composable<MentionRoute> {
                val viewModel: MentionViewModel = hiltViewModel()
                val state by viewModel.state.collectAsState()
                val uriHandler = LocalUriHandler.current
                MentionScreen(
                    state = state,
                    actions = MentionActions(
                        onBack = { navController.popBackStack() },
                        onOpenEpisode = { navController.navigate(EpisodeRoute(it)) },
                        onOpenLink = { uriHandler.openWebLink(it) },
                    ),
                )
            }
            composable<StockRoute> {
                val viewModel: StockViewModel = hiltViewModel()
                val state by viewModel.state.collectAsState()
                val uriHandler = LocalUriHandler.current
                StockScreen(
                    state = state,
                    actions = StockActions(
                        onBack = { navController.popBackStack() },
                        onSelectRange = viewModel::selectRange,
                        onEdit = { navController.navigate(EditPositionRoute(viewModel.ticker)) },
                        onDelete = { viewModel.delete { navController.popBackStack() } },
                        onOpenEpisode = { navController.navigate(EpisodeRoute(it)) },
                        onOpenMention = { number, ticker -> navController.navigate(MentionRoute(number, ticker)) },
                        onOpenLink = { uriHandler.openWebLink(it) },
                    ),
                )
            }
            composable<AddRoute> { PositionForm(navController) }
            composable<EditPositionRoute> { PositionForm(navController) }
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

@Composable
private fun PositionForm(navController: NavHostController) {
    val viewModel: PositionFormViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    PositionFormScreen(
        state = state,
        actions = PositionFormActions(
            onQueryChange = viewModel::onQueryChange,
            onSelect = viewModel::select,
            onClearSelection = viewModel::clearSelection,
            onQuantityChange = viewModel::onQuantityChange,
            onPriceChange = viewModel::onPriceChange,
            onCurrencyChange = viewModel::onCurrencyChange,
            onSave = viewModel::save,
            onDelete = viewModel::delete,
        ),
        onBack = { navController.popBackStack() },
        onDone = {
            navController.popBackStack()
            // After editing or deleting from the stock screen, go back past it too: it may show a deleted position.
            if (navController.currentBackStackEntry?.destination?.hasRoute(StockRoute::class) == true) {
                navController.popBackStack()
            }
        },
    )
}

private fun NavHostController.navigateToTab(route: Any) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
