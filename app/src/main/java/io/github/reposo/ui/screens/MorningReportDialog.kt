package io.github.reposo.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.reposo.data.DiscoveredPoseResult
import io.github.reposo.data.MorningResearchData
import io.github.reposo.data.SleepStyle
import io.github.reposo.ui.components.BorregaPoseIllustration
import io.github.reposo.ui.components.GuardianSheepIllustration
import io.github.reposo.ui.theme.ClayButton
import io.github.reposo.ui.theme.ClayCard
import io.github.reposo.ui.theme.ClayChip
import io.github.reposo.ui.theme.ClayOutlineButton
import io.github.reposo.ui.theme.ClayPillShape
import io.github.reposo.ui.theme.clay
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Nombre corto del estilo, para tarjetas donde "Borrega ..." no cabe. */
fun styleLabel(style: SleepStyle): String = when (style) {
    SleepStyle.SOSEGADA -> "Sosegada"
    SleepStyle.SONADORA -> "Soñadora"
    SleepStyle.INQUIETA -> "Inquieta"
}

private val QUICK_MORNING_TAGS = listOf("Descansado", "Café tarde", "Ejercicio", "Lectura", "Estrés")

/**
 * Investigación Matutina de 3 pasos inspirada en Pokémon Sleep, 100 % local.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MorningReportDialog(
    research: MorningResearchData,
    onSaveTags: (Long, List<String>) -> Unit = { _, _ -> },
    onOpenBorregodex: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val session = research.session
    val report = research.report
    val endMs = session.endMs ?: session.startMs
    val durationMs = (endMs - session.startMs).coerceAtLeast(0L)
    val colors = MaterialTheme.colorScheme
    val nf = remember { NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-CR")) }
    val timeFmt = remember { DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()) }

    var step by remember { mutableIntStateOf(0) }
    val revealedIndices = remember(session.id) { mutableStateListOf<Int>() }
    var selectedTags by remember(session.id) { mutableStateOf(emptyList<String>()) }

    fun finishAndDismiss() {
        if (selectedTags.isNotEmpty()) onSaveTags(session.id, selectedTags)
        onDismiss()
    }

    Dialog(
        onDismissRequest = ::finishAndDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        ClayCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            padding = 20.dp,
            elevation = 12.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (report.tooShort) {
                    Text(
                        text = "Sesión muy corta",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "En la cama: ${formatDuration(durationMs)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.primary,
                    )
                    Text(
                        text = "Las sesiones de menos de 5 minutos no se puntúan para no alterar tus estadísticas ni tu Prado.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    ClayButton(
                        text = "Entendido",
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    return@Column
                }

                // Indicador de pasos (1 / 3, 2 / 3, 3 / 3).
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = when (step) {
                            0 -> if (report.isNap) "Resumen de tu siesta" else "Buenos días ☀️"
                            1 -> "Poder de Descanso"
                            else -> "Prado matutino"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${step + 1} / 3",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(3) { idx ->
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .weight(1f)
                                .clip(ClayPillShape)
                                .background(if (idx <= step) colors.primary else colors.surfaceVariant),
                        )
                    }
                }

                when (step) {
                    0 -> StepNightSummary(
                        startMs = session.startMs,
                        endMs = endMs,
                        durationMs = durationMs,
                        research = research,
                        timeFmt = timeFmt,
                    )
                    1 -> StepDrowsyPower(
                        research = research,
                        nf = nf,
                    )
                    else -> StepMorningMeadow(
                        discovered = research.discoveredPoses,
                        revealedIndices = revealedIndices,
                        onReveal = { idx -> if (idx !in revealedIndices) revealedIndices.add(idx) },
                        onRevealAll = {
                            research.discoveredPoses.indices.forEach { idx ->
                                if (idx !in revealedIndices) revealedIndices.add(idx)
                            }
                        },
                        selectedTags = selectedTags,
                        onToggleTag = { tag ->
                            selectedTags = if (tag in selectedTags) selectedTags - tag else selectedTags + tag
                        },
                    )
                }

                Spacer(Modifier.height(4.dp))

                // Botones de navegación.
                if (step == 2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ClayOutlineButton(
                            text = "Borregodex",
                            onClick = {
                                if (selectedTags.isNotEmpty()) onSaveTags(session.id, selectedTags)
                                onDismiss()
                                onOpenBorregodex()
                            },
                            modifier = Modifier.weight(1f),
                        )
                        ClayButton(
                            text = "Listo",
                            onClick = ::finishAndDismiss,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (step > 0) {
                            ClayOutlineButton(
                                text = "Atrás",
                                onClick = { step-- },
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            TextButton(onClick = ::finishAndDismiss) {
                                Text("Saltar", color = colors.onSurfaceVariant)
                            }
                        }
                        ClayButton(
                            text = "Siguiente",
                            onClick = { step++ },
                            modifier = Modifier.weight(1.3f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StepNightSummary(
    startMs: Long,
    endMs: Long,
    durationMs: Long,
    research: MorningResearchData,
    timeFmt: DateTimeFormatter,
) {
    val colors = MaterialTheme.colorScheme
    val report = research.report

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = formatDuration(durationMs),
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.primary,
                )
                Text(
                    text = "${timeFmt.format(Instant.ofEpochMilli(startMs))} – ${timeFmt.format(Instant.ofEpochMilli(endMs))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Box(
                modifier = Modifier
                    .clay(ClayPillShape, colors.primaryContainer, elevation = 3.dp)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = if (report.isNap) "Siesta" else "Noche",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onPrimaryContainer,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        report.timeToFallAsleepMinutes?.let { min ->
            Text(
                text = "Te dormiste en ~$min min",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }

        if (research.curve.size >= 2) {
            SleepStageCurve(
                curve = research.curve,
                startMs = startMs,
                endMs = endMs,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SharePill("Sosegada", (report.sosegadaShare * 100).roundToInt(), Color(0xFF7E57C2), Modifier.weight(1f))
                SharePill("Soñadora", (report.sonadoraShare * 100).roundToInt(), Color(0xFF4FC3F7), Modifier.weight(1f))
                SharePill("Inquieta", (report.inquietaShare * 100).roundToInt(), Color(0xFFFFB74D), Modifier.weight(1f))
            }
        } else {
            Text(
                text = "Sin suficientes muestras de movimiento para trazar la curva esta vez.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }

        HorizontalDivider(color = colors.surfaceVariant)

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Borrega ${styleLabel(report.style)} 🐑",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
            )
            Text(
                text = report.styleReason.ifBlank {
                    when (report.style) {
                        SleepStyle.SOSEGADA -> "Casi no te moviste en toda la noche."
                        SleepStyle.SONADORA -> "Una noche tranquila, con movimiento normal."
                        SleepStyle.INQUIETA -> "Hubo bastante movimiento esta noche."
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }

        research.earnedStamp?.takeIf { it.onTime }?.let {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clay(RoundedCornerShape(16.dp), colors.tertiaryContainer, elevation = 3.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "⭐ ¡Sello de hora de dormir ganado hoy! (+1 500 fuerza)",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onTertiaryContainer,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun SharePill(label: String, pct: Int, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("$pct%", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun StepDrowsyPower(
    research: MorningResearchData,
    nf: NumberFormat,
) {
    val colors = MaterialTheme.colorScheme
    val report = research.report
    val daily = research.dailyBreakdown
    val meadow = research.meadowStatus
    val animatedScore = remember { Animatable(0f) }

    LaunchedEffect(report.score) {
        animatedScore.animateTo(
            targetValue = report.score.toFloat(),
            animationSpec = tween(700, easing = FastOutSlowInEasing),
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = "${animatedScore.value.roundToInt()}",
                fontSize = 52.sp,
                fontWeight = FontWeight.Bold,
                color = colors.primary,
            )
            Text(
                text = " / 100",
                fontSize = 18.sp,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }

        if (daily.isSecondSession) {
            Text(
                text = "Aporta ${daily.effectiveScore} pts al tope diario de 100 (${daily.previousPointsToday} previos hoy).",
                style = MaterialTheme.typography.bodySmall,
                color = colors.primary,
            )
        }

        Text(
            text = "Duración ${report.durationPart} · Calma ${report.calmPart} · Sin interrupciones ${report.interruptionsPart}",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )

        if (report.interruptions > 0) {
            Text(
                text = "${report.interruptions} episodio${if (report.interruptions == 1) "" else "s"} de inquietud ≥ 1 min.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clay(RoundedCornerShape(22.dp), colors.primaryContainer, elevation = 5.dp)
                .padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GuardianSheepIllustration(
                    tier = meadow.tier,
                    modifier = Modifier.size(72.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = meadow.rankLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${nf.format(meadow.strength)} × ${daily.effectiveScore} pts",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onPrimaryContainer.copy(alpha = 0.85f),
                    )
                    Text(
                        text = "= ${nf.format(research.drowsyPower)} Poder",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onPrimaryContainer,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    LinearProgressIndicator(
                        progress = { meadow.progressToNext },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(ClayPillShape),
                        color = colors.primary,
                        trackColor = colors.surface.copy(alpha = 0.55f),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepMorningMeadow(
    discovered: List<DiscoveredPoseResult>,
    revealedIndices: List<Int>,
    onReveal: (Int) -> Unit,
    onRevealAll: () -> Unit,
    selectedTags: List<String>,
    onToggleTag: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val allRevealed = discovered.isEmpty() || revealedIndices.size >= discovered.size

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Llegaron ${discovered.size} borrega${if (discovered.size == 1) "" else "s"}",
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                fontWeight = FontWeight.Bold,
            )
            if (!allRevealed) {
                TextButton(onClick = onRevealAll) {
                    Text("Revelar todas")
                }
            }
        }

        discovered.forEachIndexed { idx, result ->
            val revealed = idx in revealedIndices
            val pose = result.pose
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clay(
                        RoundedCornerShape(18.dp),
                        if (revealed) colors.surfaceVariant else colors.primaryContainer.copy(alpha = 0.7f),
                        elevation = 3.dp,
                    )
                    .clickable { onReveal(idx) }
                    .padding(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BorregaPoseIllustration(
                        pose = pose,
                        discovered = revealed,
                        modifier = Modifier.size(56.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        if (revealed) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = pose.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (result.isNew) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(colors.primary)
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = "¡NUEVA!",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.onPrimary,
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "${pose.poseTitle} · ${"★".repeat(pose.stars)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                text = "Toca para descubrir",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.onPrimaryContainer,
                            )
                            Text(
                                text = "Estilo ${styleLabel(pose.style)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onPrimaryContainer.copy(alpha = 0.8f),
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = colors.surfaceVariant)

        Text(
            text = "¿Cómo te sientes hoy?",
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurface,
            fontWeight = FontWeight.SemiBold,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QUICK_MORNING_TAGS.forEach { tag ->
                ClayChip(
                    text = tag,
                    selected = tag in selectedTags,
                    onClick = { onToggleTag(tag) },
                )
            }
        }
    }
}
