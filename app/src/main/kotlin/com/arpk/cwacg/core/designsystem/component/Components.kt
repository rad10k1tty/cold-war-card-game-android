package com.arpk.cwacg.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arpk.cwacg.R
import com.arpk.cwacg.core.designsystem.theme.CondensedFamily
import com.arpk.cwacg.core.designsystem.theme.CwColors

/** Debounces repeated taps (prevents double submission of game commands). */
@Composable
fun rememberDebounced(intervalMs: Long = 400L, onClick: () -> Unit): () -> Unit {
    var last by remember { mutableLongStateOf(0L) }
    return {
        val now = System.currentTimeMillis()
        if (now - last >= intervalMs) {
            last = now
            onClick()
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
) {
    val debounced = rememberDebounced(onClick = onClick)
    Button(
        onClick = debounced,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(6.dp),
        contentPadding = contentPadding,
        colors = ButtonDefaults.buttonColors(
            containerColor = CwColors.Gold,
            contentColor = CwColors.Background,
            disabledContainerColor = CwColors.Border,
            disabledContentColor = CwColors.Muted,
        ),
    ) { Text(text.uppercase(), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
) {
    val debounced = rememberDebounced(onClick = onClick)
    OutlinedButton(
        onClick = debounced,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, if (enabled) CwColors.Gold else CwColors.Border),
        contentPadding = contentPadding,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = CwColors.Gold, disabledContentColor = CwColors.Muted),
    ) { Text(text.uppercase(), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
}

@Composable
fun DangerButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val debounced = rememberDebounced(onClick = onClick)
    Button(
        onClick = debounced,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(6.dp),
        colors = ButtonDefaults.buttonColors(containerColor = CwColors.Danger, contentColor = CwColors.Text),
    ) { Text("⚠ " + text.uppercase(), style = MaterialTheme.typography.labelLarge) }
}

/** Disabled action with an explanation (spec: "Disabled объясняет причину"). */
@Composable
fun DisabledReason(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, color = CwColors.Muted, style = MaterialTheme.typography.bodySmall)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CwScaffold(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        containerColor = CwColors.Background,
        topBar = {
            TopAppBar(
                title = { Text(title.uppercase(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() }) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back), tint = CwColors.Gold)
                        }
                    }
                },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CwColors.Background, titleContentColor = CwColors.Text),
            )
        },
        bottomBar = bottomBar,
        contentWindowInsets = WindowInsets.safeDrawing,
        content = content,
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier.semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
        color = CwColors.Gold,
    )
}

/** Dossier-style surface panel with a thin gold double rule. */
@Composable
fun DossierPanel(modifier: Modifier = Modifier, padding: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier,
        color = CwColors.Surface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, CwColors.Border),
    ) {
        Column(Modifier.padding(padding), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier, filled: Boolean = false) {
    Box(
        modifier
            .background(if (filled) color else Color.Transparent, RoundedCornerShape(50))
            .border(1.dp, color, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text, color = if (filled) CwColors.Text else color, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun LoadingState(modifier: Modifier = Modifier, label: String = stringResource(R.string.state_loading)) {
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        CircularProgressIndicator(color = CwColors.Gold)
        Spacer(Modifier.size(16.dp))
        Text(label, color = CwColors.Muted)
    }
}

@Composable
fun ErrorState(message: String, onRetry: (() -> Unit)?, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("⚠", color = CwColors.Error, style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.size(8.dp))
        Text(message, color = CwColors.Text, textAlign = TextAlign.Center)
        if (onRetry != null) {
            Spacer(Modifier.size(16.dp))
            PrimaryButton(stringResource(R.string.action_retry), onRetry)
        }
    }
}

@Composable
fun EmptyState(message: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(message, color = CwColors.Muted, textAlign = TextAlign.Center)
    }
}

/** Brand lockup: provided launcher/splash mark + "COLD WAR" + small "CIA vs KGB" (in-app only). */
@Composable
fun BrandLockup(modifier: Modifier = Modifier, markSize: Dp = 120.dp, compact: Boolean = false) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.foundation.Image(
            painter = painterResource(R.drawable.brand_mark),
            contentDescription = null,
            modifier = Modifier.size(markSize),
        )
        Spacer(Modifier.size(if (compact) 6.dp else 12.dp))
        Text(
            stringResource(R.string.brand_title),
            style = MaterialTheme.typography.displaySmall,
            color = CwColors.Text,
            fontFamily = CondensedFamily,
        )
        Text(stringResource(R.string.brand_subtitle), style = MaterialTheme.typography.labelMedium, color = CwColors.Gold)
    }
}

@Composable
fun KeyValueRow(key: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(key, color = CwColors.Muted, style = MaterialTheme.typography.bodyMedium)
        Text(value, color = CwColors.Text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun GoldDivider(modifier: Modifier = Modifier) = HorizontalDivider(modifier, color = CwColors.Border)

@Composable
fun ScrollColumn(padding: PaddingValues, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

/** Round faction badge with text (never colour only). */
@Composable
fun FactionBadge(label: String, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier.size(40.dp).background(color, CircleShape).border(1.dp, CwColors.Gold, CircleShape),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = CwColors.Text, style = MaterialTheme.typography.labelMedium) }
}

/** Selectable option row (radio semantics), 48dp+ target. */
@Composable
fun OptionCard(title: String, subtitle: String?, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, accent: Color = CwColors.Gold) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp).semantics { this.role = Role.RadioButton; this.selected = selected },
        color = if (selected) CwColors.SurfaceHigh else CwColors.Surface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) accent else CwColors.Border),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(20.dp).drawBehind {
                    drawCircle(accent, style = Stroke(2.dp.toPx()))
                    if (selected) drawCircle(accent, radius = size.minDimension / 4f, center = Offset(size.width / 2, size.height / 2))
                },
            )
            Spacer(Modifier.width(16.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, color = CwColors.Text)
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = CwColors.Muted)
            }
        }
    }
}

/** Applies safe-drawing insets to a full-bleed container (edge-to-edge). */
fun Modifier.safeArea(): Modifier = safeDrawingPadding()
