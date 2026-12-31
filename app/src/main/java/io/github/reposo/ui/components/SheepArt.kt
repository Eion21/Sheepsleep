package io.github.reposo.ui.components

import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.reposo.data.BorregaPose
import io.github.reposo.data.MeadowTier
import io.github.reposo.data.SheepPoseVisual

private val FaceWarm = Color(0xFF5A4C5E)
private val BlushPink = Color(0x66F29CB8)
private val GoldCrown = Color(0xFFF2C14E)
private val GoldShade = Color(0xFFC89228)

/**
 * Oveja Guardiana semanal de estilo claymorphism.
 * Evoluciona visualmente según [tier]: básico (corderita acogedora),
 * súper (gorrito nocturno), ultra (destellos estelares), maestro (corona y halo aurora).
 */
@Composable
fun GuardianSheepIllustration(
    tier: MeadowTier,
    modifier: Modifier = Modifier.size(96.dp),
) {
    val transition = rememberInfiniteTransition(label = "guardianBreath")
    val breath by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.045f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breathScale",
    )
    val glow by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "auroraGlow",
    )

    Canvas(
        modifier = modifier.graphicsLayer {
            scaleX = breath
            scaleY = breath
        },
    ) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h * 0.56f
        val r = minOf(w, h) * 0.34f

        if (tier == MeadowTier.MAESTRO || tier == MeadowTier.ULTRA) {
            val haloColor = if (tier == MeadowTier.MAESTRO) Color(0x38FFD978) else Color(0x2EA690FF)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(haloColor, Color.Transparent),
                    center = Offset(cx, cy),
                    radius = r * 1.55f * glow,
                ),
                radius = r * 1.55f * glow,
                center = Offset(cx, cy),
            )
        }

        // Sombra de apoyo sobre el prado.
        drawOval(
            color = Color(0x281B1230),
            topLeft = Offset(cx - r * 1.05f, cy + r * 0.66f),
            size = Size(r * 2.1f, r * 0.44f),
        )

        val woolMain = when (tier) {
            MeadowTier.BASICO -> Color(0xFFF6F0FF)
            MeadowTier.SUPER -> Color(0xFFEEE8FF)
            MeadowTier.ULTRA -> Color(0xFFE7F0FF)
            MeadowTier.MAESTRO -> Color(0xFFFFF8EC)
        }
        val woolShade = when (tier) {
            MeadowTier.BASICO -> Color(0xFFD9CDEC)
            MeadowTier.SUPER -> Color(0xFFCBBEEB)
            MeadowTier.ULTRA -> Color(0xFFBBD0F2)
            MeadowTier.MAESTRO -> Color(0xFFEEDAB4)
        }

        drawClayWoolCluster(Offset(cx, cy), r, woolMain, woolShade)
        drawSleepyFace(Offset(cx, cy + r * 0.14f), r * 0.62f, Color(0xFF6B5872))

        when (tier) {
            MeadowTier.BASICO -> Unit
            MeadowTier.SUPER -> {
                // Gorrito nocturno lavanda con pompón.
                val hatPath = Path().apply {
                    moveTo(cx - r * 0.48f, cy - r * 0.42f)
                    quadraticTo(cx + r * 0.05f, cy - r * 1.25f, cx + r * 0.72f, cy - r * 0.85f)
                    lineTo(cx + r * 0.46f, cy - r * 0.36f)
                    close()
                }
                drawPath(hatPath, Color(0xFF8B72DC))
                drawRoundRect(
                    color = Color(0xFFD7CBFF),
                    topLeft = Offset(cx - r * 0.52f, cy - r * 0.52f),
                    size = Size(r * 1.02f, r * 0.22f),
                    cornerRadius = CornerRadius(r * 0.12f, r * 0.12f),
                )
                drawCircle(Color(0xFFFFF8F0), radius = r * 0.16f, center = Offset(cx + r * 0.76f, cy - r * 0.84f))
            }
            MeadowTier.ULTRA -> {
                // Destellos estelares alrededor de su lana.
                drawSparkle(Offset(cx - r * 0.92f, cy - r * 0.55f), r * 0.22f, Color(0xFFFFDF7A))
                drawSparkle(Offset(cx + r * 0.88f, cy - r * 0.42f), r * 0.26f, Color(0xFF9EE4FF))
                drawSparkle(Offset(cx + r * 0.15f, cy - r * 0.95f), r * 0.18f, Color(0xFFFFF3C4))
            }
            MeadowTier.MAESTRO -> {
                // Corona dorada de arcilla + destellos.
                val crown = Path().apply {
                    moveTo(cx - r * 0.42f, cy - r * 0.55f)
                    lineTo(cx - r * 0.48f, cy - r * 1.02f)
                    lineTo(cx - r * 0.18f, cy - r * 0.76f)
                    lineTo(cx, cy - r * 1.12f)
                    lineTo(cx + r * 0.18f, cy - r * 0.76f)
                    lineTo(cx + r * 0.48f, cy - r * 1.02f)
                    lineTo(cx + r * 0.42f, cy - r * 0.55f)
                    close()
                }
                drawPath(crown, GoldCrown)
                drawPath(crown, GoldShade, style = Stroke(width = r * 0.06f))
                drawCircle(Color(0xFFFFFFFF), radius = r * 0.08f, center = Offset(cx, cy - r * 1.12f))
                drawSparkle(Offset(cx - r * 0.95f, cy - r * 0.48f), r * 0.22f, GoldCrown)
                drawSparkle(Offset(cx + r * 0.92f, cy - r * 0.35f), r * 0.20f, Color(0xFFFFE599))
            }
        }
    }
}

/**
 * Ilustración de una postura del Borregodex.
 * Si [discovered] es false, muestra una silueta mate con un signo "?".
 */
@Composable
fun BorregaPoseIllustration(
    pose: BorregaPose,
    discovered: Boolean,
    modifier: Modifier = Modifier.size(72.dp),
) {
    val measurer = rememberTextMeasurer()

    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h * 0.56f
        val r = minOf(w, h) * 0.30f

        val wool = if (discovered) Color(pose.woolColorHex) else Color(0xFF4F495E)
        val shade = if (discovered) Color(pose.accentColorHex).copy(alpha = 0.28f) else Color(0xFF3A3447)
        val accent = if (discovered) Color(pose.accentColorHex) else Color(0xFF5D566E)

        // Sombra suave.
        drawOval(
            color = Color(0x22000000),
            topLeft = Offset(cx - r * 1.05f, cy + r * 0.62f),
            size = Size(r * 2.1f, r * 0.38f),
        )

        when (pose.visual) {
            SheepPoseVisual.CURLED_BALL -> {
                drawClayWoolCluster(Offset(cx, cy), r * 0.95f, wool, shade)
                if (discovered) drawSleepyFace(Offset(cx + r * 0.08f, cy + r * 0.14f), r * 0.55f, accent)
            }
            SheepPoseVisual.BELLY_UP -> {
                if (discovered) {
                    drawOval(accent.copy(alpha = 0.8f), Offset(cx - r * 0.6f, cy - r * 0.95f), Size(r * 0.28f, r * 0.44f))
                    drawOval(accent.copy(alpha = 0.8f), Offset(cx + r * 0.32f, cy - r * 0.95f), Size(r * 0.28f, r * 0.44f))
                }
                rotate(180f, pivot = Offset(cx, cy)) {
                    drawClayWoolCluster(Offset(cx, cy), r * 0.95f, wool, shade)
                }
                if (discovered) drawSleepyFace(Offset(cx, cy + r * 0.04f), r * 0.54f, FaceWarm)
            }
            SheepPoseVisual.CLOUD_FLOAT -> {
                // Nube mullida debajo.
                drawCircle(Color.White.copy(alpha = if (discovered) 0.7f else 0.2f), r * 0.46f, Offset(cx - r * 0.6f, cy + r * 0.45f))
                drawCircle(Color.White.copy(alpha = if (discovered) 0.75f else 0.2f), r * 0.54f, Offset(cx, cy + r * 0.42f))
                drawCircle(Color.White.copy(alpha = if (discovered) 0.7f else 0.2f), r * 0.44f, Offset(cx + r * 0.62f, cy + r * 0.46f))
                drawClayWoolCluster(Offset(cx, cy - r * 0.22f), r * 0.86f, wool, shade)
                if (discovered) drawSleepyFace(Offset(cx, cy - r * 0.08f), r * 0.50f, FaceWarm)
            }
            SheepPoseVisual.STAR_GAZE -> {
                drawClayWoolCluster(Offset(cx, cy + r * 0.06f), r * 0.90f, wool, shade)
                if (discovered) {
                    drawSleepyFace(Offset(cx, cy + r * 0.14f), r * 0.52f, FaceWarm)
                    drawSparkle(Offset(cx - r * 0.75f, cy - r * 0.72f), r * 0.24f, accent)
                    drawSparkle(Offset(cx + r * 0.78f, cy - r * 0.55f), r * 0.18f, Color(0xFFFFDF7A))
                }
            }
            SheepPoseVisual.SCARF_COZY -> {
                drawClayWoolCluster(Offset(cx, cy - r * 0.04f), r * 0.92f, wool, shade)
                if (discovered) {
                    drawSleepyFace(Offset(cx, cy + r * 0.02f), r * 0.52f, FaceWarm)
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(cx - r * 0.76f, cy + r * 0.34f),
                        size = Size(r * 1.52f, r * 0.30f),
                        cornerRadius = CornerRadius(r * 0.16f, r * 0.16f),
                    )
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(cx + r * 0.30f, cy + r * 0.46f),
                        size = Size(r * 0.32f, r * 0.52f),
                        cornerRadius = CornerRadius(r * 0.14f, r * 0.14f),
                    )
                }
            }
            SheepPoseVisual.EAR_FLOP -> {
                drawOval(accent, Offset(cx - r * 1.15f, cy + r * 0.02f), Size(r * 0.55f, r * 0.30f))
                drawOval(accent, Offset(cx + r * 0.60f, cy + r * 0.02f), Size(r * 0.55f, r * 0.30f))
                drawClayWoolCluster(Offset(cx, cy), r * 0.92f, wool, shade)
                if (discovered) drawSleepyFace(Offset(cx, cy + r * 0.12f), r * 0.54f, FaceWarm)
            }
            SheepPoseVisual.MOON_CRADLE -> {
                // Luna creciente de base.
                val moonColor = if (discovered) Color(0xFFF6D97A) else Color(0xFF5D566E)
                drawArc(
                    color = moonColor,
                    startAngle = 20f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(cx - r * 1.15f, cy - r * 0.5f),
                    size = Size(r * 2.3f, r * 1.45f),
                    style = Stroke(width = r * 0.36f, cap = StrokeCap.Round),
                )
                drawClayWoolCluster(Offset(cx, cy - r * 0.18f), r * 0.78f, wool, shade)
                if (discovered) drawSleepyFace(Offset(cx, cy - r * 0.06f), r * 0.46f, FaceWarm)
            }
            SheepPoseVisual.ATOP_GUARDIAN -> {
                // Guardiana base.
                drawClayWoolCluster(
                    Offset(cx, cy + r * 0.30f),
                    r * 0.78f,
                    if (discovered) Color(0xFFE7DEFA) else Color(0xFF423D50),
                    shade,
                )
                // Borreguita pequeña encima.
                drawClayWoolCluster(Offset(cx, cy - r * 0.46f), r * 0.56f, wool, shade)
                if (discovered) {
                    drawSleepyFace(Offset(cx, cy - r * 0.36f), r * 0.34f, FaceWarm)
                    drawSparkle(Offset(cx + r * 0.74f, cy - r * 0.74f), r * 0.22f, GoldCrown)
                }
            }
        }

        if (!discovered) {
            val layout = measurer.measure(
                "?",
                style = TextStyle(
                    fontSize = (r * 1.05f).toSp(),
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFEAE3F7),
                ),
            )
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(cx - layout.size.width / 2f, cy - layout.size.height / 2f),
            )
        }
    }
}

private fun DrawScope.drawClayWoolCluster(
    center: Offset,
    r: Float,
    woolColor: Color,
    shadeColor: Color,
) {
    val puffs = listOf(
        Triple(-0.56f, 0.16f, 0.54f),
        Triple(0.56f, 0.16f, 0.54f),
        Triple(-0.38f, -0.34f, 0.52f),
        Triple(0.38f, -0.34f, 0.52f),
        Triple(0f, -0.46f, 0.50f),
        Triple(0f, 0.24f, 0.62f),
    )
    // Capa base sombreada.
    puffs.forEach { (dx, dy, pr) ->
        drawCircle(
            color = shadeColor,
            radius = r * pr,
            center = Offset(center.x + r * dx, center.y + r * dy + r * 0.09f),
        )
    }
    // Capa principal con luz cálida superior.
    puffs.forEach { (dx, dy, pr) ->
        val c = Offset(center.x + r * dx, center.y + r * dy)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.5f), woolColor),
                center = c - Offset(r * 0.10f, r * 0.12f),
                radius = r * pr * 1.25f,
            ),
            radius = r * pr,
            center = c,
        )
    }
    // Centro mullido.
    drawCircle(color = woolColor, radius = r * 0.68f, center = center)
}

private fun DrawScope.drawSleepyFace(center: Offset, r: Float, earColor: Color) {
    // Orejitas.
    drawOval(
        color = earColor.copy(alpha = 0.9f),
        topLeft = Offset(center.x - r * 1.25f, center.y - r * 0.26f),
        size = Size(r * 0.54f, r * 0.34f),
    )
    drawOval(
        color = earColor.copy(alpha = 0.9f),
        topLeft = Offset(center.x + r * 0.71f, center.y - r * 0.26f),
        size = Size(r * 0.54f, r * 0.34f),
    )
    // Carita ovalada mate.
    drawOval(
        color = Color(0xFF4F4359),
        topLeft = Offset(center.x - r * 0.85f, center.y - r * 0.68f),
        size = Size(r * 1.70f, r * 1.30f),
    )
    // Ojos dormidos en arco.
    val eyeY = center.y - r * 0.08f
    val eyeW = r * 0.40f
    val eyeH = r * 0.26f
    listOf(-1f, 1f).forEach { side ->
        drawArc(
            color = Color(0xFFF6EEFA),
            startAngle = 20f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(center.x + side * r * 0.34f - eyeW / 2f, eyeY - eyeH / 2f),
            size = Size(eyeW, eyeH),
            style = Stroke(width = (r * 0.11f).coerceAtLeast(1.5f), cap = StrokeCap.Round),
        )
    }
    // Rubor cálido.
    listOf(-1f, 1f).forEach { side ->
        drawCircle(
            color = BlushPink,
            radius = r * 0.17f,
            center = Offset(center.x + side * r * 0.48f, center.y + r * 0.24f),
        )
    }
    // Boquita dulce.
    drawArc(
        color = Color(0xFFF6EEFA),
        startAngle = 25f,
        sweepAngle = 130f,
        useCenter = false,
        topLeft = Offset(center.x - r * 0.14f, center.y + r * 0.16f),
        size = Size(r * 0.28f, r * 0.18f),
        style = Stroke(width = (r * 0.09f).coerceAtLeast(1.2f), cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x, center.y, center.x + radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + radius)
        quadraticTo(center.x, center.y, center.x - radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - radius)
        close()
    }
    drawPath(path, color)
}
