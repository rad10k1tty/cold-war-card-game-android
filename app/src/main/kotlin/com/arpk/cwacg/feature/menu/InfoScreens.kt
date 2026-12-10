package com.arpk.cwacg.feature.menu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arpk.cwacg.R
import com.arpk.cwacg.core.designsystem.card.LocalCardPresentation
import com.arpk.cwacg.core.designsystem.component.CwScaffold
import com.arpk.cwacg.core.designsystem.component.DossierPanel
import com.arpk.cwacg.core.designsystem.component.EmptyState
import com.arpk.cwacg.core.designsystem.component.KeyValueRow
import com.arpk.cwacg.core.designsystem.component.LoadingState
import com.arpk.cwacg.core.designsystem.component.OptionCard
import com.arpk.cwacg.core.designsystem.component.PrimaryButton
import com.arpk.cwacg.core.designsystem.component.ScrollColumn
import com.arpk.cwacg.core.designsystem.component.SectionTitle
import com.arpk.cwacg.core.designsystem.theme.CwColors
import com.arpk.cwacg.core.domain.Achievement
import com.arpk.cwacg.core.model.Language
import com.arpk.cwacg.core.model.Side

// ===================================================================== 37 settings

/**
 * No audio assets ship yet, so the Sound/Music section is hidden. The preferences, strings and ViewModel
 * setters are kept: set to true once licensed audio is added.
 */
private const val AUDIO_AVAILABLE = false

@Composable
fun SettingsRoute(onBack: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    CwScaffold(title = stringResource(R.string.menu_settings), onBack = onBack) { pad ->
        val settings = s ?: run { LoadingState(Modifier.padding(pad)); return@CwScaffold }
        ScrollColumn(pad) {
            SectionTitle(stringResource(R.string.settings_language))
            for (lang in Language.entries) OptionCard(languageName(lang), null, settings.language == lang, { vm.setLanguage(lang) })
            if (AUDIO_AVAILABLE) {
                SectionTitle(stringResource(R.string.settings_audio))
                ToggleRow(stringResource(R.string.settings_sound), stringResource(R.string.settings_sound_desc), settings.soundEnabled, vm::setSound)
                ToggleRow(stringResource(R.string.settings_music), stringResource(R.string.settings_sound_desc), settings.musicEnabled, vm::setMusic)
            }
            SectionTitle(stringResource(R.string.settings_accessibility))
            ToggleRow(stringResource(R.string.settings_reduced_motion), stringResource(R.string.settings_reduced_motion_desc), settings.reducedMotion, vm::setReducedMotion)
            SectionTitle(stringResource(R.string.settings_gameplay))
            ToggleRow(stringResource(R.string.settings_confirm_pass), null, settings.confirmPass, vm::setConfirmPass)
            ToggleRow(stringResource(R.string.settings_hotseat_privacy), stringResource(R.string.settings_hotseat_privacy_desc), settings.hotseatPrivacy, vm::setHotseatPrivacy)
            ToggleRow(stringResource(R.string.settings_tutorial_hints), null, settings.tutorialHints, vm::setTutorialHints)
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = CwColors.Text, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, color = CwColors.Muted, style = MaterialTheme.typography.bodySmall)
        }
        Switch(
            checked = checked, onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedThumbColor = CwColors.Background, checkedTrackColor = CwColors.Gold, uncheckedTrackColor = CwColors.Surface, uncheckedBorderColor = CwColors.Border),
        )
    }
}

// ===================================================================== 34 statistics / 38 achievements

@Composable
fun StatisticsRoute(onBack: () -> Unit, vm: StatsViewModel = hiltViewModel()) {
    val stats by vm.statistics.collectAsStateWithLifecycle()
    val p = LocalCardPresentation.current
    CwScaffold(title = stringResource(R.string.menu_statistics), onBack = onBack) { pad ->
        val st = stats ?: run { LoadingState(Modifier.padding(pad)); return@CwScaffold }
        ScrollColumn(pad) {
            if (st.played == 0) EmptyState(stringResource(R.string.stats_empty))
            DossierPanel(Modifier.fillMaxWidth()) {
                KeyValueRow(stringResource(R.string.stats_played), st.played.toString())
                KeyValueRow(stringResource(R.string.stats_won), st.won.toString())
                KeyValueRow(stringResource(R.string.stats_lost), st.lost.toString())
                KeyValueRow(stringResource(R.string.stats_drawn), st.drawn.toString())
                KeyValueRow(stringResource(R.string.stats_points), st.totalPoints.toString())
                KeyValueRow(stringResource(R.string.stats_best), st.bestScore.toString())
                for (side in Side.entries) KeyValueRow(stringResource(R.string.stats_as_side, p.sideLabel(side)), (st.bySide[side] ?: 0).toString())
            }
            Text(stringResource(R.string.stats_note), color = CwColors.Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun AchievementsRoute(onBack: () -> Unit, vm: StatsViewModel = hiltViewModel()) {
    val unlocked by vm.achievements.collectAsStateWithLifecycle()
    CwScaffold(title = stringResource(R.string.menu_achievements), onBack = onBack) { pad ->
        val set = unlocked ?: run { LoadingState(Modifier.padding(pad)); return@CwScaffold }
        ScrollColumn(pad) {
            for (a in Achievement.entries) {
                val done = a in set
                DossierPanel(Modifier.fillMaxWidth()) {
                    Text((if (done) "★ " else "☆ ") + achievementTitle(a), color = if (done) CwColors.Gold else CwColors.Muted, style = MaterialTheme.typography.titleSmall)
                    Text(achievementDesc(a), color = CwColors.Text, style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(if (done) R.string.achievement_unlocked else R.string.achievement_locked), color = CwColors.Muted, style = MaterialTheme.typography.labelSmall)
                }
            }
            Text(stringResource(R.string.achievements_note), color = CwColors.Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun achievementTitle(a: Achievement) = stringResource(
    when (a) {
        Achievement.FIRST_MATCH -> R.string.ach_first_match
        Achievement.FIRST_VICTORY -> R.string.ach_first_victory
        Achievement.WIN_AS_CIA -> R.string.ach_win_cia
        Achievement.WIN_AS_KGB -> R.string.ach_win_kgb
        Achievement.WIN_HARD -> R.string.ach_win_hard
        Achievement.HUNDRED_POINTS -> R.string.ach_hundred
        Achievement.FIVE_MATCHES -> R.string.ach_five
        Achievement.HOTSEAT_MATCH -> R.string.ach_hotseat
    },
)

@Composable
private fun achievementDesc(a: Achievement) = stringResource(
    when (a) {
        Achievement.FIRST_MATCH -> R.string.ach_first_match_desc
        Achievement.FIRST_VICTORY -> R.string.ach_first_victory_desc
        Achievement.WIN_AS_CIA -> R.string.ach_win_cia_desc
        Achievement.WIN_AS_KGB -> R.string.ach_win_kgb_desc
        Achievement.WIN_HARD -> R.string.ach_win_hard_desc
        Achievement.HUNDRED_POINTS -> R.string.ach_hundred_desc
        Achievement.FIVE_MATCHES -> R.string.ach_five_desc
        Achievement.HOTSEAT_MATCH -> R.string.ach_hotseat_desc
    },
)

// ===================================================================== 40 about

@Composable
fun AboutRoute(onBack: () -> Unit) {
    CwScaffold(title = stringResource(R.string.menu_about), onBack = onBack) { pad ->
        ScrollColumn(pad) {
            DossierPanel(Modifier.fillMaxWidth()) {
                SectionTitle(stringResource(R.string.brand_title))
                KeyValueRow(stringResource(R.string.about_version), "${BuildInfo.versionName} (${BuildInfo.versionCode})")
                KeyValueRow(stringResource(R.string.about_package), "com.arpk.cwacg")
            }
            DossierPanel(Modifier.fillMaxWidth()) {
                SectionTitle(stringResource(R.string.about_credits))
                Text(stringResource(R.string.about_credits_text), color = CwColors.Text)
            }
            DossierPanel(Modifier.fillMaxWidth()) {
                SectionTitle(stringResource(R.string.about_licenses))
                Text(stringResource(R.string.about_licenses_text), color = CwColors.Text)
            }
            DossierPanel(Modifier.fillMaxWidth()) {
                SectionTitle(stringResource(R.string.about_rules_status))
                Text(stringResource(R.string.about_rules_status_text), color = CwColors.Text)
            }
        }
    }
}

// ===================================================================== 35 rulebook

private data class RuleSection(val title: Int, val body: Int)

private val ruleSections = listOf(
    RuleSection(R.string.rules_overview_title, R.string.rules_overview),
    RuleSection(R.string.phase_briefing, R.string.rules_briefing),
    RuleSection(R.string.phase_planning, R.string.rules_planning),
    RuleSection(R.string.phase_influence, R.string.rules_influence),
    RuleSection(R.string.rules_groups_title, R.string.rules_groups),
    RuleSection(R.string.phase_cease_fire, R.string.rules_cease_fire),
    RuleSection(R.string.phase_debriefing, R.string.rules_debriefing),
    RuleSection(R.string.rules_agents_title, R.string.rules_agents),
    RuleSection(R.string.phase_detente, R.string.rules_detente),
    RuleSection(R.string.rules_events_title, R.string.rules_events),
    RuleSection(R.string.rules_victory_title, R.string.rules_victory),
    RuleSection(R.string.rules_example_title, R.string.rules_example),
    RuleSection(R.string.rules_status_title, R.string.about_rules_status_text),
)

@Composable
fun RulebookRoute(onBack: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    CwScaffold(title = stringResource(R.string.menu_rules), onBack = onBack) { pad ->
        ScrollColumn(pad) {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                label = { Text(stringResource(R.string.rules_search)) },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CwColors.Gold, unfocusedBorderColor = CwColors.Border, focusedLabelColor = CwColors.Gold, focusedTextColor = CwColors.Text, unfocusedTextColor = CwColors.Text, cursorColor = CwColors.Gold),
            )
            var shown = 0
            for (s in ruleSections) {
                val title = stringResource(s.title)
                val body = stringResource(s.body)
                if (query.isNotBlank() && !title.contains(query, true) && !body.contains(query, true)) continue
                shown++
                DossierPanel(Modifier.fillMaxWidth()) {
                    SectionTitle(title)
                    Text(body, color = CwColors.Text, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (shown == 0) EmptyState(stringResource(R.string.rules_no_results))
        }
    }
}

// ===================================================================== 36 tutorial

@Composable
fun TutorialRoute(onBack: () -> Unit, onStarted: (String) -> Unit, vm: NewGameViewModel = hiltViewModel()) {
    CwScaffold(title = stringResource(R.string.menu_tutorial), onBack = onBack) { pad ->
        ScrollColumn(pad) {
            DossierPanel(Modifier.fillMaxWidth()) {
                SectionTitle(stringResource(R.string.tutorial_intro_title))
                Text(stringResource(R.string.tutorial_intro), color = CwColors.Text)
            }
            for ((i, step) in listOf(R.string.tutorial_step_1, R.string.tutorial_step_2, R.string.tutorial_step_3, R.string.tutorial_step_4, R.string.tutorial_step_5).withIndex()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("${i + 1}.", color = CwColors.Gold, style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(step), color = CwColors.Text)
                }
            }
            PrimaryButton(stringResource(R.string.tutorial_start), { vm.createTutorial(onStarted) }, Modifier.fillMaxWidth())
        }
    }
}
