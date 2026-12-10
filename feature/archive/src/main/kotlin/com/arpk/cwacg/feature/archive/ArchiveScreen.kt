package com.arpk.cwacg.feature.archive

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.arpk.cwacg.core.designsystem.R
import com.arpk.cwacg.core.designsystem.card.CatalogCard
import com.arpk.cwacg.core.designsystem.card.LocalCardPresentation
import com.arpk.cwacg.core.designsystem.component.CwScaffold
import com.arpk.cwacg.core.designsystem.component.EmptyState
import com.arpk.cwacg.core.designsystem.theme.CwColors
import com.arpk.cwacg.core.model.AgentCard
import com.arpk.cwacg.core.model.CardType
import com.arpk.cwacg.core.model.Category
import com.arpk.cwacg.core.model.GroupCard
import com.arpk.cwacg.core.designsystem.component.CardDetailsSheet

/** Archive filters (screen 31). The archive is a reference: it never shows live deck positions. */
enum class ArchiveFilter(val key: String) {
    ALL("all"), AGENT("agent"), GROUP("group"), NATION("nation"), EVENT("event"),
    MILITARY("military"), POLITICAL("political"), ECONOMIC("economic"), MEDIA("media"),
}

@Composable
fun ArchiveRoute(onBack: () -> Unit) {
    val p = LocalCardPresentation.current
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(ArchiveFilter.ALL) }
    var details by rememberSaveable { mutableStateOf<String?>(null) }
    val ids = remember(p, query, filter) {
        p.catalog.all.filter { card ->
            val okFilter = when (filter) {
                ArchiveFilter.ALL -> true
                ArchiveFilter.AGENT -> card.type == CardType.AGENT
                ArchiveFilter.GROUP -> card.type == CardType.GROUP
                ArchiveFilter.NATION -> card.type == CardType.NATION
                ArchiveFilter.EVENT -> card.type == CardType.EVENT
                ArchiveFilter.MILITARY -> (card as? GroupCard)?.category == Category.MILITARY
                ArchiveFilter.POLITICAL -> (card as? GroupCard)?.category == Category.POLITICAL
                ArchiveFilter.ECONOMIC -> (card as? GroupCard)?.category == Category.ECONOMIC
                ArchiveFilter.MEDIA -> (card as? GroupCard)?.category == Category.MEDIA
            }
            val m = p.model(card.id)
            val text = listOf(m.name, m.description, card.id, (card as? AgentCard)?.side?.let { p.sideLabel(it) } ?: "").joinToString(" ")
            okFilter && (query.isBlank() || text.contains(query, ignoreCase = true))
        }.map { it.id }
    }
    CwScaffold(title = stringResource(R.string.menu_archive), onBack = onBack) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                label = { Text(p.label("search")) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CwColors.Gold, unfocusedBorderColor = CwColors.Border, focusedLabelColor = CwColors.Gold, focusedTextColor = CwColors.Text, unfocusedTextColor = CwColors.Text, cursorColor = CwColors.Gold),
            )
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ArchiveFilter.entries.toList(), key = { it.name }) { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(p.label(f.key)) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CwColors.Gold, selectedLabelColor = CwColors.Background, labelColor = CwColors.Text),
                    )
                }
            }
            Text(
                stringResource(R.string.archive_count, ids.size, p.catalog.all.size) + " · " + p.label("hint"),
                color = CwColors.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp),
            )
            if (ids.isEmpty()) {
                EmptyState(stringResource(R.string.archive_empty))
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 150.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(ids, key = { it }) { id ->
                        val name = p.name(id)
                        Box(Modifier.clickable { details = id }.semantics(mergeDescendants = true) { contentDescription = name }) {
                            CatalogCard(p, id, Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
    details?.let { CardDetailsSheet(it) { details = null } }
}
