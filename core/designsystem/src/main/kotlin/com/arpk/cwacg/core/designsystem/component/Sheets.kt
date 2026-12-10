package com.arpk.cwacg.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.arpk.cwacg.core.designsystem.R
import com.arpk.cwacg.core.designsystem.card.CatalogCard
import com.arpk.cwacg.core.designsystem.card.FlippableCard
import com.arpk.cwacg.core.designsystem.card.LocalCardPresentation
import com.arpk.cwacg.core.designsystem.theme.CwColors

/** Full-width sheet dialog. Mandatory decisions are not dismissible by back/outside tap. */
@Composable
fun GameSheet(
    title: String,
    onDismiss: (() -> Unit)?,
    onMinimize: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = { onDismiss?.invoke() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = onDismiss != null,
            dismissOnClickOutside = onDismiss != null,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.BottomCenter) {
            Surface(
                Modifier.fillMaxWidth().widthIn(max = 720.dp).heightIn(max = 760.dp),
                color = CwColors.Background,
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                border = BorderStroke(1.dp, CwColors.Gold),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(title.uppercase(), color = CwColors.Gold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).semantics { heading() })
                        if (onMinimize != null) {
                            TextButton(onClick = onMinimize, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.action_view_board), color = CwColors.Gold) }
                        }
                        if (onDismiss != null) {
                            IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close), tint = CwColors.Gold)
                            }
                        }
                    }
                    Column(
                        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        content = content,
                    )
                }
            }
        }
    }
}

/** Card details: large face, flip, pinch-zoom and the full, unclipped text. */
@Composable
fun CardDetailsSheet(id: String, onDismiss: () -> Unit) {
    val p = LocalCardPresentation.current
    val model = p.model(id)
    var front by remember { mutableStateOf(true) }
    var scale by remember { mutableFloatStateOf(1f) }
    GameSheet(model.name, onDismiss = onDismiss) {
        Box(
            Modifier.fillMaxWidth().pointerInput(Unit) {
                detectTransformGestures { _, _, zoom, _ -> scale = (scale * zoom).coerceIn(1f, 3f) }
            },
            contentAlignment = Alignment.Center,
        ) {
            FlippableCard(
                showFront = front,
                front = { CatalogCard(p, id, Modifier.width(240.dp), scrollable = true) },
                back = { CatalogCard(p, id, Modifier.width(240.dp), faceUp = false) },
                modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale },
            )
        }
        SecondaryButton(stringResource(R.string.action_flip), { front = !front }, Modifier.fillMaxWidth())
        Text(model.tagLeft + " · " + model.tagRight, color = CwColors.Muted, style = MaterialTheme.typography.labelMedium)
        Text(model.description, color = CwColors.Text, style = MaterialTheme.typography.bodyLarge)
        model.eventCost?.let { Text(it, color = CwColors.Error, style = MaterialTheme.typography.bodyMedium) }
        for (s in model.stats) KeyValueRow(s.label, s.value)
        model.biasLine?.let { Text(it, color = CwColors.Text, style = MaterialTheme.typography.bodyMedium) }
        Text(stringResource(R.string.details_rules_note), color = CwColors.Muted, style = MaterialTheme.typography.bodySmall)
    }
}

