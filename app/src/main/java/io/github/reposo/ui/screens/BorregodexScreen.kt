package io.github.reposo.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.reposo.data.BorregaDiscovery
import io.github.reposo.data.BorregaPose
import io.github.reposo.data.BorregodexCatalog
import io.github.reposo.data.SleepStyle
import io.github.reposo.ui.components.BorregaPoseIllustration
import io.github.reposo.ui.stretchOverscroll
import io.github.reposo.ui.theme.ClayCard
import io.github.reposo.ui.theme.ClayChip
import io.github.reposo.ui.theme.ClayPillShape
import java.text.NumberFormat
import java.util.Locale

@Composable
fun BorregodexScreen(
    discoveries: List<BorregaDiscovery>,
    onBack: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var selectedFilter by remember { mutableStateOf<SleepStyle?>(null) }
    var selectedPose by remember { mutableStateOf<BorregaPose?>(null) }
    val nf = remember { NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-CR")) }

    val discoveryStats = remember(discoveries) {
        discoveries.groupBy { it.poseId }
    }
    val discoveredCount = discoveryStats.size
    val totalCount = BorregodexCatalog.all.size
    val completionPct = if (totalCount > 0) (discoveredCount * 100) / totalCount else 0

    val filteredPoses = remember(selectedFilter) {
        if (selectedFilter == null) BorregodexCatalog.all
        else BorregodexCatalog.all.filter { it.style == selectedFilter }
    }
    val rows = remember(filteredPoses) { filteredPoses.chunked(2) }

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
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Volver",
                    tint = colors.onBackground,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Borregodex",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onBackground,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "$discoveredCount / $totalCount posturas · $completionPct %",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }

        LinearProgressIndicator(
            progress = { if (totalCount > 0) discoveredCount.toFloat() / totalCount.toFloat() else 0f },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(8.dp)
                .clip(ClayPillShape),
            color = colors.primary,
            trackColor = colors.surfaceVariant,
        )

        Spacer(Modifier.height(12.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                ClayChip(
                    text = "Todas",
                    selected = selectedFilter == null,
                    onClick = { selectedFilter = null },
                )
            }
            items(SleepStyle.entries) { style ->
                ClayChip(
                    text = styleLabel(style),
                    selected = selectedFilter == style,
                    onClick = { selectedFilter = style },
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .stretchOverscroll(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(rows) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    pair.forEach { pose ->
                        val seenList = discoveryStats[pose.id].orEmpty()
                        val discovered = seenList.isNotEmpty()
                        BorregaTile(
                            pose = pose,
                            discovered = discovered,
                            count = seenList.size,
                            onClick = { selectedPose = pose },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    selectedPose?.let { pose ->
        val seenList = discoveryStats[pose.id].orEmpty()
        val discovered = seenList.isNotEmpty()
        val firstSeenMs = seenList.minOfOrNull { it.discoveredAtMs }
        AlertDialog(
            onDismissRequest = { selectedPose = null },
            confirmButton = {
                TextButton(onClick = { selectedPose = null }) { Text("Cerrar") }
            },
            title = {
                Text(
                    if (discovered) "#${pose.number.toString().padStart(2, '0')} · ${pose.name}"
                    else "#${pose.number.toString().padStart(2, '0')} · Por descubrir",
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BorregaPoseIllustration(
                        pose = pose,
                        discovered = discovered,
                        modifier = Modifier.size(112.dp),
                    )
                    if (discovered) {
                        Text(
                            text = "${pose.poseTitle} · ${"★".repeat(pose.stars)}",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = pose.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                        Text(
                            text = "Estilo: ${styleLabel(pose.style)} · Vista ${seenList.size} ${if (seenList.size == 1) "vez" else "veces"}" +
                                (firstSeenMs?.let { "\nPrimera vez: ${formatDateTime(it)}" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            text = "Estilo favorito: ${styleLabel(pose.style)} (${"★".repeat(pose.stars)})",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (pose.minPower == 0L) {
                                "Puede aparecer desde tu primera noche registrada."
                            } else {
                                "Requiere al menos ${nf.format(pose.minPower)} de Poder de Descanso."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            },
        )
    }
}

@Composable
private fun BorregaTile(
    pose: BorregaPose,
    discovered: Boolean,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    ClayCard(
        modifier = modifier,
        padding = 12.dp,
        containerColor = if (discovered) colors.surface else colors.surfaceVariant.copy(alpha = 0.72f),
        onClick = onClick,
        popIn = false,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "#${pose.number.toString().padStart(2, '0')}",
                    fontSize = 11.sp,
                    color = colors.onSurfaceVariant,
                )
                if (discovered) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.primaryContainer)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "×$count",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onPrimaryContainer,
                        )
                    }
                }
            }
            BorregaPoseIllustration(
                pose = pose,
                discovered = discovered,
                modifier = Modifier.size(72.dp),
            )
            Text(
                text = if (discovered) pose.name else "???",
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${styleLabel(pose.style)} · ${"★".repeat(pose.stars)}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
