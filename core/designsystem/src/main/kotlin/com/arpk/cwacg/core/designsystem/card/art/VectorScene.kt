package com.arpk.cwacg.core.designsystem.card.art

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale

/** Scene coordinate space of every v7 artwork (SVG viewBox 0 0 640 340). */
const val SCENE_WIDTH = 640f
const val SCENE_HEIGHT = 340f

/** One compiled drawing operation. Paths are built once when the scene is created. */
sealed interface SceneOp {
    class Sky(val x: Float, val y: Float, val w: Float, val h: Float, val top: Color, val bottom: Color) : SceneOp {
        val brush = Brush.verticalGradient(listOf(top, bottom), startY = y, endY = y + h)
    }

    /** Diagonal hatch ("grain" pattern, 7-unit tiles, #18221C at 10% opacity). */
    class Grain(val x: Float, val y: Float, val w: Float, val h: Float) : SceneOp {
        val path: Path = Path().apply {
            var k = x - h
            while (k <= x + w) {
                moveTo(k, y + h)
                lineTo(k + h, y)
                k += 7f
            }
        }
    }

    class Rect(val x: Float, val y: Float, val w: Float, val h: Float, val rx: Float, val color: Color) : SceneOp
    class Circle(val cx: Float, val cy: Float, val r: Float, val fill: Color?, val stroke: Color?, val strokeWidth: Float) : SceneOp
    class Shape(val path: Path, val fill: Color?, val stroke: Color?, val strokeWidth: Float) : SceneOp
}

class VectorScene(val id: String, val ops: List<SceneOp>) {
    val operationCount: Int get() = ops.size
}

/** Builder used by generated code (tools/svg_to_kotlin.py). Commands: M L Q C Z, absolute coordinates. */
class SceneBuilder(private val id: String) {
    private val ops = ArrayList<SceneOp>()

    fun sky(x: Float, y: Float, w: Float, h: Float, top: Long, bottom: Long) {
        ops += SceneOp.Sky(x, y, w, h, Color(top), Color(bottom))
    }

    fun grain(x: Float, y: Float, w: Float, h: Float) {
        ops += SceneOp.Grain(x, y, w, h)
    }

    fun rect(x: Float, y: Float, w: Float, h: Float, rx: Float, color: Long) {
        ops += SceneOp.Rect(x, y, w, h, rx, Color(color))
    }

    fun circle(cx: Float, cy: Float, r: Float, fill: Long?, stroke: Long?, strokeWidth: Float) {
        ops += SceneOp.Circle(cx, cy, r, fill?.let { Color(it) }, stroke?.let { Color(it) }, strokeWidth)
    }

    fun path(commands: String, points: FloatArray, fill: Long?, stroke: Long?, strokeWidth: Float) {
        val p = Path()
        var i = 0
        for (c in commands) {
            when (c) {
                'M' -> { p.moveTo(points[i], points[i + 1]); i += 2 }
                'L' -> { p.lineTo(points[i], points[i + 1]); i += 2 }
                'Q' -> { p.quadraticTo(points[i], points[i + 1], points[i + 2], points[i + 3]); i += 4 }
                'C' -> { p.cubicTo(points[i], points[i + 1], points[i + 2], points[i + 3], points[i + 4], points[i + 5]); i += 6 }
                'Z' -> p.close()
                else -> error("Unsupported command $c in scene $id")
            }
        }
        check(i == points.size) { "Point count mismatch in scene $id" }
        ops += SceneOp.Shape(p, fill?.let { Color(it) }, stroke?.let { Color(it) }, strokeWidth)
    }

    fun build(): VectorScene = VectorScene(id, ops.toList())
}

private val GrainColor = Color(0x1A18221C)

/** Draws [scene] covering [dst] (CSS object-fit: cover), clipped to the destination. */
fun DrawScope.drawScene(scene: VectorScene, dstSize: Size = size, origin: Offset = Offset.Zero) {
    val s = maxOf(dstSize.width / SCENE_WIDTH, dstSize.height / SCENE_HEIGHT)
    val dx = origin.x + (dstSize.width - SCENE_WIDTH * s) / 2f
    val dy = origin.y + (dstSize.height - SCENE_HEIGHT * s) / 2f
    clipRect(origin.x, origin.y, origin.x + dstSize.width, origin.y + dstSize.height) {
        translate(dx, dy) {
            scale(s, s, pivot = Offset.Zero) {
                for (op in scene.ops) drawOp(op)
            }
        }
    }
}

private fun DrawScope.drawOp(op: SceneOp) {
    when (op) {
        is SceneOp.Sky -> drawRect(op.brush, Offset(op.x, op.y), Size(op.w, op.h))
        is SceneOp.Grain -> clipRect(op.x, op.y, op.x + op.w, op.y + op.h) {
            drawPath(op.path, GrainColor, style = Stroke(width = 1f))
        }
        is SceneOp.Rect -> if (op.rx > 0f) {
            drawRoundRect(op.color, Offset(op.x, op.y), Size(op.w, op.h), CornerRadius(op.rx, op.rx))
        } else {
            drawRect(op.color, Offset(op.x, op.y), Size(op.w, op.h))
        }
        is SceneOp.Circle -> {
            op.fill?.let { drawCircle(it, op.r, Offset(op.cx, op.cy)) }
            op.stroke?.let { drawCircle(it, op.r, Offset(op.cx, op.cy), style = Stroke(op.strokeWidth)) }
        }
        is SceneOp.Shape -> {
            op.fill?.let { drawPath(op.path, it) }
            op.stroke?.let { drawPath(op.path, it, style = Stroke(width = op.strokeWidth, join = StrokeJoin.Round)) }
        }
    }
}
