package io.github.reposo.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.reposo.data.Phase
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Una barra por muestra, en la fila de su fase (Despierto arriba, Profundo abajo). Se usará con el monitor de sueño. */
@Composable
fun Hypnogram(samples: List<Phase>, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    Canvas(modifier) {
        val rowH = size.height / Phase.entries.size
        val left = 72.dp.toPx()
        val barW = (size.width - left) / samples.size.coerceAtLeast(1)

        Phase.entries.forEachIndexed { i, p ->
            val layout = measurer.measure(p.label, TextStyle(fontSize = 11.sp, color = labelColor))
            drawText(layout, topLeft = Offset(0f, i * rowH + (rowH - layout.size.height) / 2))
        }
        samples.forEachIndexed { i, p ->
            drawRoundRect(
                color = p.color,
                topLeft = Offset(left + i * barW + 1.dp.toPx(), p.ordinal * rowH + rowH * 0.15f),
                size = Size(barW - 2.dp.toPx(), rowH * 0.7f),
                cornerRadius = CornerRadius(4.dp.toPx()),
            )
        }
    }
}

/**
 * Curva continua de 3 bandas (Inquieta / Soñadora / Sosegada) inspirada en la
 * lectura matutina de Pokémon Sleep. Los valores de [curve] van de 0f (sosegada)
 * a 1f (inquieta).
 */
@Composable
fun SleepStageCurve(
    curve: List<Float>,
    startMs: Long,
    endMs: Long,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val timeFmt = remember { DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()) }
    val startLabel = remember(startMs) { timeFmt.format(Instant.ofEpochMilli(startMs)) }
    val midLabel = remember(startMs, endMs) { timeFmt.format(Instant.ofEpochMilli(startMs + (endMs - startMs) / 2L)) }
    val endLabel = remember(endMs) { timeFmt.format(Instant.ofEpochMilli(endMs)) }

    Canvas(modifier) {
        val left = 62.dp.toPx()
        val bottomLabelH = 18.dp.toPx()
        val chartW = (size.width - left).coerceAtLeast(1f)
        val chartH = (size.height - bottomLabelH).coerceAtLeast(1f)
        val bandH = chartH / 3f

        val bands = listOf(
            "Inquieta" to Color(0xFFFFB74D),
            "Soñadora" to Color(0xFF4FC3F7),
            "Sosegada" to Color(0xFF7E57C2),
        )
        bands.forEachIndexed { idx, (label, color) ->
            drawRoundRect(
                color = color.copy(alpha = 0.14f),
                topLeft = Offset(left, idx * bandH + 1.dp.toPx()),
                size = Size(chartW, (bandH - 2.dp.toPx()).coerceAtLeast(1f)),
                cornerRadius = CornerRadius(6.dp.toPx()),
            )
            val text = measurer.measure(label, TextStyle(fontSize = 10.sp, color = labelColor))
            drawText(text, topLeft = Offset(0f, idx * bandH + (bandH - text.size.height) / 2f))
        }

        if (curve.size >= 2) {
            val pts = curve.mapIndexed { idx, value ->
                val x = left + (idx.toFloat() / (curve.size - 1).toFloat()) * chartW
                // value 1f (inquieta) arriba, 0f (sosegada) abajo.
                val y = (1f - value.coerceIn(0f, 1f)) * (chartH - 12.dp.toPx()) + 6.dp.toPx()
                Offset(x, y)
            }
            val linePath = Path().apply {
                moveTo(pts.first().x, pts.first().y)
                for (i in 1 until pts.size) {
                    val prev = pts[i - 1]
                    val curr = pts[i]
                    val midX = (prev.x + curr.x) / 2f
                    cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                }
            }
            val areaPath = Path().apply {
                addPath(linePath)
                lineTo(pts.last().x, chartH)
                lineTo(pts.first().x, chartH)
                close()
            }
            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0x664FC3F7),
                        primaryColor.copy(alpha = 0.10f),
                    ),
                    startY = 0f,
                    endY = chartH,
                ),
            )
            drawPath(
                path = linePath,
                color = primaryColor,
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
            )
        }

        val timeStyle = TextStyle(fontSize = 10.sp, color = labelColor)
        val sLayout = measurer.measure(startLabel, timeStyle)
        val mLayout = measurer.measure(midLabel, timeStyle)
        val eLayout = measurer.measure(endLabel, timeStyle)
        val yTime = chartH + 4.dp.toPx()
        drawText(sLayout, topLeft = Offset(left, yTime))
        drawText(mLayout, topLeft = Offset(left + chartW / 2f - mLayout.size.width / 2f, yTime))
        drawText(eLayout, topLeft = Offset(left + chartW - eLayout.size.width, yTime))
    }
}
