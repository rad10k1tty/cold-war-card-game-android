package com.arpk.cwacg.navigation

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.provider.Settings as SystemSettings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.arpk.cwacg.core.designsystem.card.CardPresentation
import com.arpk.cwacg.core.designsystem.card.LocalCardPresentation
import com.arpk.cwacg.core.designsystem.theme.ColdWarTheme
import com.arpk.cwacg.core.designsystem.theme.CwColors
import com.arpk.cwacg.core.domain.CatalogBundle
import com.arpk.cwacg.core.domain.CatalogRepository
import com.arpk.cwacg.core.domain.Settings
import com.arpk.cwacg.core.domain.SettingsRepository
import com.arpk.cwacg.feature.archive.ArchiveRoute
import com.arpk.cwacg.feature.game.GameRoute
import com.arpk.cwacg.feature.menu.AboutRoute
import com.arpk.cwacg.feature.menu.AchievementsRoute
import com.arpk.cwacg.feature.menu.FirstLaunchRoute
import com.arpk.cwacg.feature.menu.HomeRoute
import com.arpk.cwacg.feature.menu.NewGameRoute
import com.arpk.cwacg.feature.menu.RulebookRoute
import com.arpk.cwacg.feature.menu.SavedGamesRoute
import com.arpk.cwacg.feature.menu.SettingsRoute
import com.arpk.cwacg.feature.menu.StartupRoute
import com.arpk.cwacg.feature.menu.StatisticsRoute
import com.arpk.cwacg.feature.menu.TutorialRoute
import java.util.Locale

object Routes {
    const val HOME = "home"
    const val FIRST_LAUNCH = "first_launch"
    const val NEW_GAME = "new_game"
    const val SAVED = "saved"
    const val HISTORY = "history"
    const val ARCHIVE = "archive"
    const val RULES = "rules"
    const val SETTINGS = "settings"
    const val STATISTICS = "statistics"
    const val ACHIEVEMENTS = "achievements"
    const val ABOUT = "about"
    const val TUTORIAL = "tutorial"
    const val GAME = "game/{matchId}"
    fun game(id: String) = "game/$id"
}

/** Resources wrapper applying the in-app language without recreating the activity. */
private class LocaleContext(base: Context, private val localized: Resources) : ContextWrapper(base) {
    override fun getResources(): Resources = localized
}

@Composable
fun ColdWarApp(settingsRepository: SettingsRepository, catalogRepository: CatalogRepository) {
    val settings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = null)
    var reloadKey by androidx.compose.runtime.remember { mutableIntStateOf(0) }
    val bundle by produceState<CatalogBundle?>(null, reloadKey) {
        value = runCatching { catalogRepository.load() }.getOrNull()
    }
    val s = settings ?: Settings()
    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val locale = remember(s.language) { Locale.forLanguageTag(s.language.tag) }
    val config = remember(baseConfig, locale) { Configuration(baseConfig).apply { setLocale(locale); setLayoutDirection(locale) } }
    val context = remember(baseContext, config) { LocaleContext(baseContext, baseContext.createConfigurationContext(config).resources) }
    val systemReduced = remember(baseContext) {
        SystemSettings.Global.getFloat(baseContext.contentResolver, SystemSettings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }

    CompositionLocalProvider(LocalContext provides context, LocalConfiguration provides config) {
        ColdWarTheme(reducedMotion = s.reducedMotion || systemReduced) {
            Box(Modifier.fillMaxSize().background(CwColors.Background)) {
                val b = bundle
                if (b == null || settings == null) {
                    StartupRoute(onReady = { reloadKey++ })
                } else {
                    val presentation = remember(b, s.language) { CardPresentation(b.catalog, b.texts, s.language) }
                    CompositionLocalProvider(LocalCardPresentation provides presentation) {
                        AppNavHost(rememberNavController(), firstLaunch = !s.firstLaunchDone)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppNavHost(nav: NavHostController, firstLaunch: Boolean) {
    val start = remember { if (firstLaunch) Routes.FIRST_LAUNCH else Routes.HOME }
    fun toGame(id: String) = nav.navigate(Routes.game(id)) { popUpTo(Routes.HOME) }
    NavHost(nav, startDestination = start) {
        composable(Routes.FIRST_LAUNCH) {
            FirstLaunchRoute(onDone = { nav.navigate(Routes.HOME) { popUpTo(Routes.FIRST_LAUNCH) { inclusive = true } } })
        }
        composable(Routes.HOME) {
            HomeRoute(
                onContinue = ::toGame,
                onNewGame = { nav.navigate(Routes.NEW_GAME) },
                onSaved = { nav.navigate(Routes.SAVED) },
                onArchive = { nav.navigate(Routes.ARCHIVE) },
                onTutorial = { nav.navigate(Routes.TUTORIAL) },
                onRules = { nav.navigate(Routes.RULES) },
                onSettings = { nav.navigate(Routes.SETTINGS) },
                onStatistics = { nav.navigate(Routes.STATISTICS) },
                onAchievements = { nav.navigate(Routes.ACHIEVEMENTS) },
                onHistory = { nav.navigate(Routes.HISTORY) },
                onAbout = { nav.navigate(Routes.ABOUT) },
            )
        }
        composable(Routes.NEW_GAME) { NewGameRoute(onBack = { nav.popBackStack() }, onStarted = ::toGame) }
        composable(Routes.SAVED) { SavedGamesRoute(onBack = { nav.popBackStack() }, onOpen = ::toGame) }
        composable(Routes.HISTORY) { SavedGamesRoute(onBack = { nav.popBackStack() }, onOpen = ::toGame, finishedOnly = true) }
        composable(Routes.ARCHIVE) { ArchiveRoute(onBack = { nav.popBackStack() }) }
        composable(Routes.RULES) { RulebookRoute(onBack = { nav.popBackStack() }) }
        composable(Routes.SETTINGS) { SettingsRoute(onBack = { nav.popBackStack() }) }
        composable(Routes.STATISTICS) { StatisticsRoute(onBack = { nav.popBackStack() }) }
        composable(Routes.ACHIEVEMENTS) { AchievementsRoute(onBack = { nav.popBackStack() }) }
        composable(Routes.ABOUT) { AboutRoute(onBack = { nav.popBackStack() }) }
        composable(Routes.TUTORIAL) { TutorialRoute(onBack = { nav.popBackStack() }, onStarted = ::toGame) }
        composable(Routes.GAME, arguments = listOf(navArgument("matchId") { type = NavType.StringType })) {
            GameRoute(
                onExitToHome = { nav.popBackStack(Routes.HOME, inclusive = false) },
                onOpenRules = { nav.navigate(Routes.RULES) },
                onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                onNewGame = { nav.navigate(Routes.NEW_GAME) { popUpTo(Routes.HOME) } },
            )
        }
    }
}
