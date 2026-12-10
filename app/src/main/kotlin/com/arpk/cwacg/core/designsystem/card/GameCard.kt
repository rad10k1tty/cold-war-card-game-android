package com.arpk.cwacg.core.designsystem.card

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.arpk.cwacg.core.designsystem.card.art.CardArtworkRegistry
import com.arpk.cwacg.core.designsystem.card.art.drawScene
import com.arpk.cwacg.core.designsystem.theme.BodyFamily
import com.arpk.cwacg.core.designsystem.theme.CondensedFamily
import com.arpk.cwacg.core.designsystem.theme.CwColors
import com.arpk.cwacg.core.designsystem.theme.LocalReducedMotion
import com.arpk.cwacg.core.model.CardBack
import com.arpk.cwacg.core.model.CardType
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Immutable presentation model of one card face (built from catalog + localisations). */
@Immutable
data class CardUiModel(
    val id: String,
    val type: CardType,
    val back: CardBack,
    val accent: Color,
    val tagLeft: String,
    val tagRight: String,
    val name: String,
    val description: String,
    val eventCost: String?,
    val stats: List<CardStat>,
    val biasLine: String?,
    val backTitle: String,
    val classifiedLabel: String,
)

@Immutable
data class CardStat(val label: String, val value: String)

/** Visual state supplied by the engine/ViewModel; the card never computes rules. */
@Immutable
data class CardVisualState(
    val selected: Boolean = false,
    val legalTarget: Boolean = false,
    val disabled: Boolean = false,
    val mobilized: Boolean = false,
    /** Short status label shown on the card (e.g. "Mobilized", "On leave"); never colour-only. */
    val statusLabel: String? = null,
    val dimmed: Boolean = false,
)

/** Text without Android font padding and with trimmed line height, so small card labels never overflow their slot. */
private val TightText = TextStyle(
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(alignment = LineHeightStyle.Alignment.Center, trim = LineHeightStyle.Trim.Both),
)

/** V6 fixed vertical slots: header 7%, art 32%, title 10%, description 32%, stats 12%, bias/footer 7%. */
private val SLOTS = floatArrayOf(0.07f, 0.32f, 0.10f, 0.32f, 0.12f, 0.07f)
private const val CARD_RATIO = 5f / 7f

/**
 * Portrait 5:7 card face drawn entirely in code: Compose Canvas for frame/artwork and Compose Text
 * for every label. [scrollableDescription] enables scrolling for the large detail view.
 */
@Composable
fun CardFace(
    model: CardUiModel,
    modifier: Modifier = Modifier,
    state: CardVisualState = CardVisualState(),
    scrollableDescription: Boolean = false,
) {
    BoxWithConstraints(
        modifier
            .aspectRatio(CARD_RATIO)
            .graphicsLayer { alpha = if (state.disabled || state.dimmed) 0.55f else 1f },
    ) {
        val w = maxWidth
        val density = LocalDensity.current
        fun cqw(f: Float): TextUnit = with(density) { (w * f).toSp() }
        val radius = w * 0.028f
        val shape = RoundedCornerShape(radius)
        Box(
            Modifier
                .fillMaxSize()
                .clip(shape)
                .drawBehind {
                    drawRect(angledGradient(model.accent, size))
                }
                .cardFrame(w, state),
        ) {
            Column(Modifier.fillMaxSize().padding(w * 0.016f)) {
                // header 7%
                Row(
                    Modifier.fillMaxWidth().weight(SLOTS[0]).padding(horizontal = w * 0.03f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(model.tagLeft.uppercase(), color = CwColors.Text, fontSize = cqw(0.031f), lineHeight = cqw(0.031f), style = TightText, maxLines = 1, letterSpacing = cqw(0.004f))
                    Text(model.tagRight.uppercase(), color = CwColors.Text, fontSize = cqw(0.031f), lineHeight = cqw(0.031f), style = TightText, maxLines = 1, letterSpacing = cqw(0.004f))
                }
                // art 32%
                Box(
                    Modifier.fillMaxWidth().weight(SLOTS[1])
                        .drawBehind {
                            drawLine(CwColors.Gold, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
                            drawLine(CwColors.Gold, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                        }
                        .padding(vertical = 1.dp)
                        .cardArtwork(model.id),
                )
                // title 10%
                Box(
                    Modifier.fillMaxWidth().weight(SLOTS[2]).background(Color(0x99101914)).padding(horizontal = w * 0.03f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        model.name,
                        color = CwColors.Text,
                        fontFamily = CondensedFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = cqw(0.056f),
                        lineHeight = cqw(0.06f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // description 32%
                Box(Modifier.fillMaxWidth().weight(SLOTS[3]).padding(horizontal = w * 0.03f, vertical = w * 0.02f)) {
                    val text = buildString {
                        append(model.description)
                        if (model.eventCost != null) append("\n").append(model.eventCost)
                    }
                    if (scrollableDescription) {
                        Text(
                            text, color = CwColors.Text, fontFamily = BodyFamily, fontSize = cqw(0.0365f), lineHeight = cqw(0.045f),
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                        )
                    } else {
                        Text(
                            text, color = CwColors.Text, fontFamily = BodyFamily, fontSize = cqw(0.0365f), lineHeight = cqw(0.045f),
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                // stats 12% (slot reserved even when empty)
                Row(
                    Modifier.fillMaxWidth().weight(SLOTS[4]).padding(horizontal = w * 0.02f, vertical = w * 0.01f),
                    horizontalArrangement = Arrangement.spacedBy(w * 0.012f),
                ) {
                    for (stat in model.stats) {
                        // Label + value share fixed baselines; tight line boxes (no font padding) so the value
                        // always stays inside the frame, whatever the card width.
                        Column(
                            Modifier.weight(1f).fillMaxHeight()
                                .background(Color(0xAA111714))
                                .border(1.dp, CwColors.Gold)
                                .padding(vertical = w * 0.008f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            Text(
                                stat.label, color = CwColors.Text, fontSize = cqw(0.03f), lineHeight = cqw(0.03f), style = TightText,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                            )
                            Text(
                                stat.value, color = CwColors.Text, fontFamily = CondensedFamily, fontWeight = FontWeight.Bold,
                                fontSize = cqw(0.062f), lineHeight = cqw(0.062f), style = TightText, maxLines = 1,
                            )
                        }
                    }
                }
                // bias / footer 7%
                Box(Modifier.fillMaxWidth().weight(SLOTS[5]).padding(horizontal = w * 0.03f), contentAlignment = Alignment.CenterStart) {
                    val footer = model.biasLine ?: state.statusLabel
                    if (footer != null) {
                        Text(footer, color = CwColors.Text, fontSize = cqw(0.029f), lineHeight = cqw(0.034f), style = TightText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (state.statusLabel != null && model.biasLine != null || state.mobilized) {
                StatusRibbon(state.statusLabel ?: "", w, Modifier.align(Alignment.TopCenter))
            }
        }
    }
}

@Composable
private fun StatusRibbon(text: String, w: Dp, modifier: Modifier) {
    if (text.isEmpty()) return
    val density = LocalDensity.current
    Box(
        modifier.padding(top = w * 0.09f).background(Color(0xE6111714), RoundedCornerShape(4.dp)).border(1.dp, CwColors.Gold, RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(text.uppercase(), color = CwColors.Gold, fontSize = with(density) { (w * 0.034f).toSp() }, fontWeight = FontWeight.Bold)
    }
}

private fun Modifier.cardFrame(w: Dp, state: CardVisualState): Modifier = drawBehind {
    val outer = (w * 0.016f).toPx()
    val r = (w * 0.028f).toPx()
    val color = when {
        state.selected -> Color.White
        state.legalTarget -> CwColors.Success
        else -> CwColors.Gold
    }
    val line = outer / 3f
    drawRoundRect(color, Offset(line / 2, line / 2), Size(size.width - line, size.height - line), CornerRadius(r), style = Stroke(line))
    val inner = line * 2.5f
    drawRoundRect(color, Offset(inner, inner), Size(size.width - inner * 2, size.height - inner * 2), CornerRadius(r * 0.7f), style = Stroke(line))
    if (state.selected || state.legalTarget) {
        drawRoundRect(color.copy(alpha = 0.35f), Offset.Zero, size, CornerRadius(r), style = Stroke(outer * 1.6f))
    }
}

/** Draws the artwork scene with cached paths (scene built once per ID, see [CardArtworkRegistry]). */
fun Modifier.cardArtwork(id: String): Modifier = drawWithCache {
    val scene = if (CardArtworkRegistry.has(id)) CardArtworkRegistry.scene(id) else null
    onDrawBehind {
        if (scene != null) drawScene(scene)
    }
}

internal fun angledGradient(accent: Color, size: Size, degrees: Float = 150f): Brush {
    // CSS linear-gradient(150deg, accent, #17211B)
    val rad = Math.toRadians(degrees.toDouble())
    val dx = sin(rad).toFloat()
    val dy = -cos(rad).toFloat()
    val len = abs(size.width * dx) + abs(size.height * dy)
    val c = Offset(size.width / 2f, size.height / 2f)
    return Brush.linearGradient(
        listOf(accent, CwColors.CardDark),
        start = Offset(c.x - dx * len / 2f, c.y - dy * len / 2f),
        end = Offset(c.x + dx * len / 2f, c.y + dy * len / 2f),
    )
}

// ------------------------------------------------------------------------------------------ backs

private val backColors = mapOf(
    CardBack.CIA to Color(0xFF365E85),
    CardBack.KGB to Color(0xFF873E38),
    CardBack.GROUP to Color(0xFF53634D),
    CardBack.OBJECTIVE to Color(0xFF66543A),
)

/**
 * Emblem geometry transcribed by hand from the v7 HTML reference (120×120 box) into Kotlin path
 * commands. No SVG/path-string parsing happens at runtime.
 */
private object CardBackRegistry {
    val emblems: Map<CardBack, Path> = mapOf(
        CardBack.CIA to Path().apply {
            moveTo(60f, 15f); lineTo(70f, 50f); lineTo(105f, 60f); lineTo(70f, 70f)
            lineTo(60f, 105f); lineTo(50f, 70f); lineTo(15f, 60f); lineTo(50f, 50f); close()
        },
        CardBack.KGB to Path().apply {
            moveTo(60f, 12f); lineTo(100f, 30f); lineTo(100f, 65f)
            quadraticTo(95f, 90f, 60f, 108f); quadraticTo(25f, 90f, 20f, 65f); lineTo(20f, 30f); close()
        },
        CardBack.GROUP to Path().apply {
            moveTo(15f, 95f); lineTo(15f, 70f); quadraticTo(30f, 45f, 45f, 70f); lineTo(45f, 95f)
            moveTo(45f, 95f); lineTo(45f, 60f); quadraticTo(60f, 35f, 75f, 60f); lineTo(75f, 95f)
            moveTo(75f, 95f); lineTo(75f, 70f); quadraticTo(90f, 45f, 105f, 70f); lineTo(105f, 95f)
        },
        CardBack.OBJECTIVE to Path().apply {
            moveTo(10f, 60f); lineTo(110f, 60f)
            moveTo(60f, 10f); lineTo(60f, 110f)
            moveTo(20f, 35f); quadraticTo(60f, 55f, 100f, 35f)
            moveTo(20f, 85f); quadraticTo(60f, 65f, 100f, 85f)
            moveTo(60f, 10f); quadraticTo(15f, 60f, 60f, 110f); quadraticTo(105f, 60f, 60f, 10f)
        },
    )
}

/**
 * Shared card back. Identical for every card of a deck: it receives only the [back] kind,
 * never a card ID, so it cannot leak hidden information. Semantics expose only "Classified <deck>".
 */
@Composable
fun CardBackFace(back: CardBack, title: String, classified: String, modifier: Modifier = Modifier, state: CardVisualState = CardVisualState()) {
    BoxWithConstraints(
        modifier.aspectRatio(CARD_RATIO).semantics { contentDescription = "$classified $title" },
    ) {
        val w = maxWidth
        val density = LocalDensity.current
        val accent = backColors.getValue(back)
        Box(
            Modifier.fillMaxSize().clip(RoundedCornerShape(w * 0.028f))
                .drawBehind { drawRect(angledGradient(accent, size)) }
                .cardFrame(w, state),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Box(
                    Modifier.size(w * 0.45f).drawWithCache {
                        val emblem = CardBackRegistry.emblems.getValue(back)
                        val s = size.width / 120f
                        onDrawBehind {
                            scale(s, s, pivot = Offset.Zero) {
                                drawCircle(CwColors.Gold, 55f, Offset(60f, 60f), style = Stroke(2f))
                                drawPath(emblem, CwColors.Gold, style = Stroke(3f))
                            }
                        }
                    },
                )
                Spacer(Modifier.size(w * 0.06f))
                Text(title.uppercase(), color = CwColors.Text, fontFamily = CondensedFamily, fontWeight = FontWeight.Bold, fontSize = with(density) { (w * 0.075f).toSp() })
                Text(classified, color = CwColors.Gold, fontSize = with(density) { (w * 0.04f).toSp() })
            }
        }
    }
}

/**
 * Flip animation (300 ms, side switch at 90°). Reduced motion swaps instantly.
 */
@Composable
fun FlippableCard(
    showFront: Boolean,
    front: @Composable () -> Unit,
    back: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduced = LocalReducedMotion.current
    val rotation by animateFloatAsState(
        targetValue = if (showFront) 0f else 180f,
        animationSpec = if (reduced) tween(0) else tween(300),
        label = "flip",
    )
    val density = LocalDensity.current.density
    Box(modifier.graphicsLayer { rotationY = rotation; cameraDistance = 12f * density }) {
        if (rotation <= 90f) {
            front()
        } else {
            Box(Modifier.graphicsLayer { rotationY = 180f }) { back() }
        }
    }
}

/** Group card on the board: rotates 90° when mobilized; the slot widens so nothing overlaps. */
@Composable
fun BoardGroupCard(
    model: CardUiModel,
    width: Dp,
    state: CardVisualState,
    modifier: Modifier = Modifier,
) {
    val reduced = LocalReducedMotion.current
    val angle by animateFloatAsState(if (state.mobilized) 90f else 0f, if (reduced) tween(0) else tween(250), label = "mobilize")
    val height = width / CARD_RATIO
    val slotWidth = width + (height - width) * (angle / 90f)
    Box(modifier.width(slotWidth).size(slotWidth, height), contentAlignment = Alignment.Center) {
        CardFace(model, Modifier.width(width).graphicsLayer { rotationZ = angle }, state)
    }
}

@Composable
fun rememberCardRatio(): Float = remember { CARD_RATIO }
