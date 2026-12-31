package io.github.reposo.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.reposo.data.BorregaDiscovery
import io.github.reposo.data.BorregodexCatalog
import io.github.reposo.data.MovementBucket
import io.github.reposo.data.SleepAnalysis
import io.github.reposo.data.SleepSession
import io.github.reposo.data.SnoreClip
import io.github.reposo.ui.components.BorregaPoseIllustration
import io.github.reposo.ui.stretchOverscroll
import io.github.reposo.ui.theme.ClayButton
import io.github.reposo.ui.theme.ClayCard
import io.github.reposo.ui.theme.ClayChip

private val SESSION_DETAIL_TAGS = listOf(
    "Descansado",
    "Café tarde",
    "Ejercicio",
    "Lectura",
    "Estrés",
    "Pantalla tarde",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SessionDetailScreen(
    session: SleepSession?,
    allSessions: List<SleepSession>,
    movementBuckets: List<MovementBucket>,
    discoveries: List<BorregaDiscovery>,
    snoreClips: List<SnoreClip>,
    sleepGoalMinutes: Int,
    onSaveNotes: (Long, String?, List<String>) -> Unit,
    onOpenSnore: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    if (session == null || session.endMs == null) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver", tint = colors.onBackground)
            }
            Text("Sesión no encontrada", style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
        }
        return
    }

    val endMs = session.endMs
    val durationMs = (endMs - session.startMs).coerceAtLeast(0L)
    val report = remember(session, allSessions, movementBuckets, sleepGoalMinutes) {
        val baseline = SleepAnalysis.computeBaseline(allSessions, movementBuckets, excludeSessionId = session.id)
        SleepAnalysis.analyze(session.startMs, endMs, movementBuckets, sleepGoalMinutes, baseline)
    }
    val curve = remember(session, movementBuckets) {
        SleepAnalysis.buildSleepCurve(session.startMs, endMs, movementBuckets)
    }
    val sessionDiscoveries = remember(discoveries, session.id) {
        discoveries.filter { it.sessionId == session.id }
            .mapNotNull { BorregodexCatalog.byId(it.poseId) }
    }
    val sessionSnores = remember(snoreClips, session) {
        snoreClips.filter { it.startMs in session.startMs..endMs }
    }

    var selectedTags by remember(session.id, session.tags) {
        mutableStateOf(
            session.tags?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty(),
        )
    }
    var noteText by remember(session.id, session.note) {
        mutableStateOf(session.note.orEmpty())
    }
    var savedBanner by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver", tint = colors.onBackground)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        report.tooShort -> "Sesión corta"
                        report.isNap -> "Detalle de siesta"
                        else -> "Detalle de la noche"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onBackground,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = formatDateTime(session.startMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .stretchOverscroll(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailMetricCard(formatDuration(durationMs), "En la cama", Modifier.weight(1f))
                    DetailMetricCard(if (report.tooShort) "—" else "${report.score}", "Puntaje", Modifier.weight(1f))
                    DetailMetricCard(if (report.tooShort) "Corta" else styleLabel(report.style), "Estilo", Modifier.weight(1f))
                }
            }

            if (!report.tooShort) {
                item {
                    ClayCard(Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Fases y ritmo",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                                fontWeight = FontWeight.Bold,
                            )
                            if (curve.size >= 2) {
                                SleepStageCurve(
                                    curve = curve,
                                    startMs = session.startMs,
                                    endMs = endMs,
                                    modifier = Modifier.fillMaxWidth().height(142.dp),
                                )
                            } else {
                                Text(
                                    "Sin datos de movimiento suficientes para esta sesión.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                            report.timeToFallAsleepMinutes?.let { min ->
                                Text(
                                    "Te dormiste en ~$min min",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                            if (report.styleReason.isNotBlank()) {
                                Text(
                                    report.styleReason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.primary,
                                )
                            }
                            Text(
                                "Duración ${report.durationPart} · Calma ${report.calmPart} · Sin interrupciones ${report.interruptionsPart}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (sessionDiscoveries.isNotEmpty()) {
                item {
                    ClayCard(Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Borregas de esta noche",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                                fontWeight = FontWeight.Bold,
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(sessionDiscoveries) { pose ->
                                    Column(
                                        modifier = Modifier.width(88.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        BorregaPoseIllustration(
                                            pose = pose,
                                            discovered = true,
                                            modifier = Modifier.size(64.dp),
                                        )
                                        Text(
                                            pose.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            "★".repeat(pose.stars),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                ClayCard(Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ronquidos en esta sesión",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onSurface,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (sessionSnores.isEmpty()) "Sin clips grabados"
                                else "${sessionSnores.size} clip${if (sessionSnores.size == 1) "" else "s"} registrado${if (sessionSnores.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        if (sessionSnores.isNotEmpty()) {
                            TextButton(onClick = onOpenSnore) {
                                Text("Escuchar")
                            }
                        }
                    }
                }
            }

            item {
                ClayCard(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Etiquetas y nota personal",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                            fontWeight = FontWeight.Bold,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SESSION_DETAIL_TAGS.forEach { tag ->
                                ClayChip(
                                    text = tag,
                                    selected = tag in selectedTags,
                                    onClick = {
                                        savedBanner = false
                                        selectedTags = if (tag in selectedTags) selectedTags - tag else selectedTags + tag
                                    },
                                )
                            }
                        }
                        OutlinedTextField(
                            value = noteText,
                            onValueChange = {
                                savedBanner = false
                                noteText = it
                            },
                            label = { Text("¿Cómo dormiste?") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2,
                            maxLines = 4,
                        )
                        if (savedBanner) {
                            Text(
                                text = "Nota guardada",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.primary,
                            )
                        }
                        ClayButton(
                            text = "Guardar nota",
                            onClick = {
                                onSaveNotes(session.id, noteText, selectedTags)
                                savedBanner = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun DetailMetricCard(value: String, label: String, modifier: Modifier = Modifier) {
    ClayCard(modifier, padding = 12.dp) {
        Column {
            Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
