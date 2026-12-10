package com.arpk.cwacg.feature.menu

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arpk.cwacg.R
import com.arpk.cwacg.core.designsystem.card.LocalCardPresentation
import com.arpk.cwacg.core.designsystem.component.BrandLockup
import com.arpk.cwacg.core.designsystem.component.CwScaffold
import com.arpk.cwacg.core.designsystem.component.DossierPanel
import com.arpk.cwacg.core.designsystem.component.EmptyState
import com.arpk.cwacg.core.designsystem.component.ErrorState
import com.arpk.cwacg.core.designsystem.component.LoadingState
import com.arpk.cwacg.core.designsystem.component.OptionCard
import com.arpk.cwacg.core.designsystem.component.Pill
import com.arpk.cwacg.core.designsystem.component.PrimaryButton
import com.arpk.cwacg.core.designsystem.component.ScrollColumn
import com.arpk.cwacg.core.designsystem.component.SecondaryButton
import com.arpk.cwacg.core.designsystem.component.SectionTitle
import com.arpk.cwacg.core.designsystem.theme.CwColors
import com.arpk.cwacg.core.domain.MatchStatus
import com.arpk.cwacg.core.domain.MatchSummary
import com.arpk.cwacg.core.model.Difficulty
import com.arpk.cwacg.core.model.GameMode
import com.arpk.cwacg.core.model.Language
import com.arpk.cwacg.core.model.Side
import java.text.DateFormat
import java.util.Date

// ===================================================================== 01 splash / startup

@Composable
fun StartupRoute(onReady: (firstLaunch: Boolean) -> Unit, vm: StartupViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    when (val s = state) {
        StartupState.Loading -> Box(Modifier.fillMaxSize().background(CwColors.Background), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                BrandLockup()
                Spacer(Modifier.height(24.dp))
                Text(stringResource(R.string.startup_loading), color = CwColors.Muted)
            }
        }
        is StartupState.Error -> ErrorState(stringResource(R.string.startup_error, s.message), onRetry = vm::start)
        is StartupState.Ready -> LaunchedEffect(s) { onReady(s.firstLaunch) }
    }
}

// ===================================================================== 03 first launch

@Composable
fun FirstLaunchRoute(onDone: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableIntStateOf(0) }
    val pages = listOf(
        R.string.intro_1_title to R.string.intro_1_text,
        R.string.intro_2_title to R.string.intro_2_text,
        R.string.intro_3_title to R.string.intro_3_text,
    )
    Column(
        Modifier.fillMaxSize().background(CwColors.Background).windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BrandLockup(markSize = 96.dp)
        if (page == 0) {
            SectionTitle(stringResource(R.string.first_launch_language))
            for (lang in Language.entries) {
                OptionCard(languageName(lang), null, settings?.language == lang, onClick = { vm.setLanguage(lang) })
            }
        } else {
            val (t, x) = pages[page - 1]
            DossierPanel(Modifier.fillMaxWidth()) {
                SectionTitle(stringResource(t))
                Text(stringResource(x), color = CwColors.Text)
            }
        }
        Text(stringResource(R.string.first_launch_page, page + 1, pages.size + 1), color = CwColors.Muted)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            if (page > 0) SecondaryButton(stringResource(R.string.action_back), { page-- }, Modifier.weight(1f))
            if (page < pages.size) {
                PrimaryButton(stringResource(R.string.action_next), { page++ }, Modifier.weight(1f))
            } else {
                PrimaryButton(stringResource(R.string.action_start), { vm.completeFirstLaunch(onDone) }, Modifier.weight(1f))
            }
        }
        SecondaryButton(stringResource(R.string.action_skip), { vm.completeFirstLaunch(onDone) }, Modifier.fillMaxWidth())
    }
}

@Composable
fun languageName(lang: Language): String = when (lang) {
    Language.RU -> "Русский"
    Language.EN -> "English"
    Language.UK -> "Українська"
    Language.FR -> "Français"
    Language.DE -> "Deutsch"
}

// ===================================================================== 02 home

@Composable
fun HomeRoute(
    onContinue: (String) -> Unit,
    onNewGame: () -> Unit,
    onSaved: () -> Unit,
    onArchive: () -> Unit,
    onTutorial: () -> Unit,
    onRules: () -> Unit,
    onSettings: () -> Unit,
    onStatistics: () -> Unit,
    onAchievements: () -> Unit,
    onHistory: () -> Unit,
    onAbout: () -> Unit,
    vm: MatchesViewModel = hiltViewModel(),
) {
    val latest by vm.latestActive.collectAsStateWithLifecycle()
    var confirmExit by rememberSaveable { mutableStateOf(false) }
    val activity = LocalContext.current.findActivity()
    // System Back on the home screen asks for the same confirmation as the Exit button.
    BackHandler { confirmExit = true }
    if (confirmExit) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmExit = false },
            containerColor = CwColors.Surface,
            title = { Text(stringResource(R.string.exit_title), color = CwColors.Text) },
            text = { Text(stringResource(R.string.exit_text), color = CwColors.Text) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { confirmExit = false; activity?.finish() }) {
                    Text(stringResource(R.string.action_exit).uppercase(), color = CwColors.Error)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { confirmExit = false }) {
                    Text(stringResource(R.string.action_cancel).uppercase(), color = CwColors.Muted)
                }
            },
        )
    }
    // Content is always centred vertically and horizontally. When it does not fit (very small screen or
    // large font scale) the column scrolls instead of clipping: heightIn(min = viewport) keeps the centring.
    val half = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
    BoxWithConstraints(
        Modifier.fillMaxSize().background(CwColors.Background).windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = maxHeight)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            BrandLockup(markSize = 100.dp, compact = true)
            Column(Modifier.widthIn(max = 480.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                latest?.let { m ->
                    PrimaryButton(stringResource(R.string.menu_continue), { onContinue(m.matchId) }, Modifier.fillMaxWidth())
                    Text(summaryLine(m), color = CwColors.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                }
                if (latest == null) PrimaryButton(stringResource(R.string.menu_new_game), onNewGame, Modifier.fillMaxWidth())
                else SecondaryButton(stringResource(R.string.menu_new_game), onNewGame, Modifier.fillMaxWidth())
                SecondaryButton(stringResource(R.string.menu_saved), onSaved, Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SecondaryButton(stringResource(R.string.menu_archive), onArchive, Modifier.weight(1f), contentPadding = half)
                    SecondaryButton(stringResource(R.string.menu_tutorial), onTutorial, Modifier.weight(1f), contentPadding = half)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SecondaryButton(stringResource(R.string.menu_rules), onRules, Modifier.weight(1f), contentPadding = half)
                    SecondaryButton(stringResource(R.string.menu_settings), onSettings, Modifier.weight(1f), contentPadding = half)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SecondaryButton(stringResource(R.string.menu_statistics), onStatistics, Modifier.weight(1f), contentPadding = half)
                    SecondaryButton(stringResource(R.string.menu_achievements), onAchievements, Modifier.weight(1f), contentPadding = half)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SecondaryButton(stringResource(R.string.menu_history), onHistory, Modifier.weight(1f), contentPadding = half)
                    SecondaryButton(stringResource(R.string.menu_about), onAbout, Modifier.weight(1f), contentPadding = half)
                }
                SecondaryButton(stringResource(R.string.menu_exit), { confirmExit = true }, Modifier.fillMaxWidth())
            }
        }
    }
}

/** The composition context is a locale wrapper (see navigation/ColdWarApp.kt), so unwrap to reach the Activity. */
private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Filled by the app module at startup (keeps feature modules free of BuildConfig of :app). */
object BuildInfo {
    var versionName: String = "1.0"
    var versionCode: Int = 1
}

@Composable
fun summaryLine(m: MatchSummary): String {
    val p = LocalCardPresentation.current
    val mode = stringResource(if (m.mode == GameMode.SOLO) R.string.mode_solo else R.string.mode_hotseat)
    val date = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(m.updatedAt))
    return stringResource(R.string.saved_line, mode, p.sideLabel(Side.CIA), m.ciaScore, p.sideLabel(Side.KGB), m.kgbScore, m.round, date)
}

// ===================================================================== 04–07 new game

@Composable
fun NewGameRoute(onBack: () -> Unit, onStarted: (String) -> Unit, vm: NewGameViewModel = hiltViewModel()) {
    val st by vm.state.collectAsStateWithLifecycle()
    val p = LocalCardPresentation.current
    BackHandler { if (!vm.back()) onBack() }
    val titles = listOf(R.string.setup_mode, R.string.setup_difficulty, R.string.setup_faction, R.string.setup_confirm)
    CwScaffold(title = stringResource(titles[st.step]), onBack = { if (!vm.back()) onBack() }) { pad ->
        ScrollColumn(pad) {
            Text(stringResource(R.string.setup_step, st.step - SETUP_FIRST_STEP + 1, 4 - SETUP_FIRST_STEP), color = CwColors.Muted)
            when (st.step) {
                0 -> {
                    OptionCard(stringResource(R.string.mode_solo), stringResource(R.string.mode_solo_desc), st.mode == GameMode.SOLO, { vm.setMode(GameMode.SOLO) })
                    OptionCard(stringResource(R.string.mode_hotseat), stringResource(R.string.mode_hotseat_desc), st.mode == GameMode.HOTSEAT, { vm.setMode(GameMode.HOTSEAT) })
                }
                1 -> for (d in Difficulty.entries) {
                    OptionCard(difficultyName(d), difficultyDesc(d), st.difficulty == d, { vm.setDifficulty(d) })
                }
                2 -> {
                    if (st.mode == GameMode.HOTSEAT) Text(stringResource(R.string.setup_faction_hotseat), color = CwColors.Muted)
                    OptionCard(p.sideLabel(Side.CIA), stringResource(R.string.faction_cia_desc), st.side == Side.CIA, { vm.setSide(Side.CIA) }, accent = CwColors.Cia)
                    OptionCard(p.sideLabel(Side.KGB), stringResource(R.string.faction_kgb_desc), st.side == Side.KGB, { vm.setSide(Side.KGB) }, accent = CwColors.Kgb)
                    OptionCard(stringResource(R.string.faction_random), null, st.side == null, { vm.setSide(null) })
                }
                else -> DossierPanel(Modifier.fillMaxWidth()) {
                    SectionTitle(stringResource(R.string.setup_summary))
                    Text(stringResource(R.string.setup_summary_mode, stringResource(if (st.mode == GameMode.SOLO) R.string.mode_solo else R.string.mode_hotseat)), color = CwColors.Text)
                    if (st.mode == GameMode.SOLO) Text(stringResource(R.string.setup_summary_difficulty, difficultyName(st.difficulty)), color = CwColors.Text)
                    Text(stringResource(R.string.setup_summary_side, st.side?.let { p.sideLabel(it) } ?: stringResource(R.string.faction_random)), color = CwColors.Text)
                    Text(stringResource(R.string.setup_classic_rules), color = CwColors.Muted, style = MaterialTheme.typography.bodySmall)
                }
            }
            st.error?.let { Text(stringResource(R.string.error_generic, it), color = CwColors.Error) }
            if (st.step < 3) PrimaryButton(stringResource(R.string.action_next), vm::next, Modifier.fillMaxWidth())
            else PrimaryButton(stringResource(R.string.setup_start), { vm.create(onStarted) }, Modifier.fillMaxWidth(), enabled = !st.creating)
        }
    }
}

@Composable
fun difficultyName(d: Difficulty) = stringResource(
    when (d) { Difficulty.EASY -> R.string.difficulty_easy; Difficulty.NORMAL -> R.string.difficulty_normal; Difficulty.HARD -> R.string.difficulty_hard },
)

@Composable
private fun difficultyDesc(d: Difficulty) = stringResource(
    when (d) { Difficulty.EASY -> R.string.difficulty_easy_desc; Difficulty.NORMAL -> R.string.difficulty_normal_desc; Difficulty.HARD -> R.string.difficulty_hard_desc },
)

// ===================================================================== 08 saved games / 39 history

@Composable
fun SavedGamesRoute(onBack: () -> Unit, onOpen: (String) -> Unit, finishedOnly: Boolean = false, vm: MatchesViewModel = hiltViewModel()) {
    val matches by vm.matches.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf<String?>(null) }
    val title = stringResource(if (finishedOnly) R.string.menu_history else R.string.menu_saved)
    CwScaffold(title = title, onBack = onBack) { pad ->
        val list = matches
        if (list == null) { LoadingState(Modifier.padding(pad)); return@CwScaffold }
        val shown = list.filter { if (finishedOnly) it.status == MatchStatus.FINISHED else it.status != MatchStatus.FINISHED }
        ScrollColumn(pad) {
            if (shown.isEmpty()) EmptyState(stringResource(if (finishedOnly) R.string.history_empty else R.string.saved_empty))
            for (m in shown) {
                DossierPanel(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill(stringResource(if (m.mode == GameMode.SOLO) R.string.mode_solo else R.string.mode_hotseat), CwColors.Gold)
                        if (m.tutorial) Pill(stringResource(R.string.menu_tutorial), CwColors.Muted)
                        if (m.status == MatchStatus.CORRUPTED) Pill(stringResource(R.string.saved_corrupted), CwColors.Error)
                    }
                    Text(summaryLine(m), color = CwColors.Text)
                    if (m.status == MatchStatus.FINISHED) {
                        val p = LocalCardPresentation.current
                        Text(m.winner?.let { stringResource(R.string.result_winner, p.sideLabel(it)) } ?: stringResource(R.string.result_draw), color = CwColors.Gold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (m.status != MatchStatus.CORRUPTED) {
                            PrimaryButton(stringResource(if (finishedOnly) R.string.history_report else R.string.action_continue), { onOpen(m.matchId) }, Modifier.weight(1f))
                        }
                        SecondaryButton(stringResource(R.string.action_delete), { confirmDelete = m.matchId }, Modifier.weight(1f))
                    }
                }
            }
        }
    }
    confirmDelete?.let { id ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmDelete = null },
            containerColor = CwColors.Surface,
            title = { Text(stringResource(R.string.delete_title), color = CwColors.Text) },
            text = { Text(stringResource(R.string.delete_text), color = CwColors.Text) },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { vm.delete(id); confirmDelete = null }) { Text(stringResource(R.string.action_delete), color = CwColors.Error) } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { confirmDelete = null }) { Text(stringResource(R.string.action_cancel), color = CwColors.Muted) } },
        )
    }
}
