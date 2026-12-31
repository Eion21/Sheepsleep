package io.github.reposo.ui.screens

import android.app.TimePickerDialog
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.reposo.data.RegularityGrade
import io.github.reposo.data.WeekStampCardState
import io.github.reposo.player.Preset
import io.github.reposo.player.Presets
import io.github.reposo.ui.LocalBottomBarInset
import io.github.reposo.ui.stretchOverscroll
import io.github.reposo.ui.theme.ClayBackground
import io.github.reposo.ui.theme.ClayButton
import io.github.reposo.ui.theme.ClayCard
import io.github.reposo.ui.theme.ClayChip
import io.github.reposo.ui.theme.ClayPillShape
import io.github.reposo.ui.theme.ReposoTheme
import io.github.reposo.ui.theme.ReposoThemeMode
import io.github.reposo.ui.theme.clay
import io.github.reposo.ui.theme.claySwitchColors
import kotlinx.coroutines.delay

@Composable
fun RoutineScreen(
    onPlayPreset: (Preset) -> Unit,
    bedtimeEnabled: Boolean = false,
    bedtimeHour: Int = 22,
    bedtimeMinute: Int = 30,
    onBedtimeChange: (Boolean, Int, Int) -> Unit = { _, _, _ -> },
    alarmEnabled: Boolean = false,
    alarmHour: Int = 7,
    alarmMinute: Int = 0,
    onAlarmChange: (Int?, Int?) -> Unit = { _, _ -> },
    autoMonitor: Boolean = true,
    onAutoMonitorChange: (Boolean) -> Unit = {},
    smartAlarmWindowMinutes: Int = 15,
    onSmartAlarmWindowChange: (Int) -> Unit = {},
    stampCard: WeekStampCardState? = null,
    regularityGrade: RegularityGrade? = null,
    windDownBonusEarnedToday: Boolean = false,
    onWindDownCompleted: () -> Unit = {},
) {
    val context = LocalContext.current

    fun pickBedtime() {
        TimePickerDialog(
            context,
            { _, h, m -> onBedtimeChange(true, h, m) },
            bedtimeHour,
            bedtimeMinute,
            true,
        ).show()
    }

    fun pickAlarm() {
        TimePickerDialog(
            context,
            { _, h, m -> onAlarmChange(h, m) },
            alarmHour,
            alarmMinute,
            true,
        ).show()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.stretchOverscroll(),
            // El último elemento puede subir por encima de la barra flotante.
            contentPadding = PaddingValues(
                start = 16.dp,
                top = 16.dp,
                end = 16.dp,
                bottom = 16.dp + LocalBottomBarInset.current,
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                Text(
                    "Tu rutina",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            if (stampCard != null) {
                item {
                    BedtimeStampCard(
                        bedtimeHour = bedtimeHour,
                        bedtimeMinute = bedtimeMinute,
                        stampCard = stampCard,
                        regularityGrade = regularityGrade,
                        onEditBedtime = ::pickBedtime,
                    )
                }
            }

            item {
                ClayCard(Modifier.fillMaxWidth(), padding = 0.dp) {
                    ScheduleRow(
                        icon = Icons.Rounded.Bedtime,
                        title = "Recordatorio de dormir",
                        time = "%02d:%02d".format(bedtimeHour, bedtimeMinute),
                        checked = bedtimeEnabled,
                        onRowClick = ::pickBedtime,
                        onCheckedChange = { on ->
                            if (on) pickBedtime() else onBedtimeChange(false, bedtimeHour, bedtimeMinute)
                        },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    ScheduleRow(
                        icon = Icons.Rounded.Alarm,
                        title = "Despertador",
                        time = "%02d:%02d".format(alarmHour, alarmMinute),
                        checked = alarmEnabled,
                        onRowClick = ::pickAlarm,
                        onCheckedChange = { on ->
                            if (on) pickAlarm() else onAlarmChange(null, null)
                        },
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Ventana inteligente",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0 to "Exacta", 15 to "15 min", 30 to "30 min").forEach { (mins, label) ->
                                ClayChip(
                                    text = label,
                                    selected = smartAlarmWindowMinutes == mins,
                                    onClick = { onSmartAlarmWindowChange(mins) },
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    ListItem(
                        headlineContent = { Text("Monitor de sueño", color = MaterialTheme.colorScheme.onSurface) },
                        supportingContent = { Text("Se activa al iniciar la noche", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                        leadingContent = {
                            Icon(
                                Icons.Rounded.MonitorHeart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        },
                        trailingContent = {
                            Switch(
                                checked = autoMonitor,
                                onCheckedChange = onAutoMonitorChange,
                                colors = claySwitchColors(),
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
            }

            item {
                Section("Afloja la tensión") {
                    BreathingExerciseCard(
                        bonusEarnedToday = windDownBonusEarnedToday,
                        onCycleCompleted = onWindDownCompleted,
                    )
                }
            }
            item {
                Section("Sueño") {
                    Presets.all.forEach { p ->
                        ClayCard(Modifier.fillMaxWidth(), padding = 0.dp, popIn = false) {
                            PresetRow(p, onClick = { onPlayPreset(p) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleRow(
    icon: ImageVector,
    title: String,
    time: String,
    checked: Boolean,
    onRowClick: () -> Unit,
    onCheckedChange: (Boolean) -> Unit,
) {
    ListItem(
        headlineContent = { Text(title, color = MaterialTheme.colorScheme.onSurface) },
        supportingContent = {
            Text(
                if (checked) time else "Apagado · toca para ajustar",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = claySwitchColors(),
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onRowClick),
    )
}

@Composable
private fun BedtimeStampCard(
    bedtimeHour: Int,
    bedtimeMinute: Int,
    stampCard: WeekStampCardState,
    regularityGrade: RegularityGrade?,
    onEditBedtime: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    ClayCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onEditBedtime,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Cartilla de hora de dormir",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Meta %02d:%02d · ventana -90 a +30 min".format(bedtimeHour, bedtimeMinute),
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
                        text = regularityGrade?.let { "${it.letter} · ${it.label}" } ?: "Ritmo —",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                stampCard.days.forEach { day ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        day.stamped -> colors.primary
                                        day.isToday -> colors.primaryContainer
                                        else -> colors.surfaceVariant
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (day.stamped) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = "Sello ganado",
                                    tint = colors.onPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else {
                                Text(
                                    text = day.dayLabel,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (day.isToday) colors.onPrimaryContainer else colors.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            text = day.dayLabel,
                            fontSize = 10.sp,
                            color = if (day.isToday) colors.primary else colors.onSurfaceVariant,
                            fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }

            Text(
                text = "Semana: ${stampCard.weeklyCount} / 7 sellos · Cartillas completas: ${stampCard.completedCards} (+1 500 fuerza/sello)",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BreathingExerciseCard(
    bonusEarnedToday: Boolean = false,
    onCycleCompleted: () -> Unit = {},
) {
    var running by remember { mutableStateOf(false) }
    var phaseText by remember { mutableStateOf("Respiración 4-7-8") }
    var secondsLeft by remember { mutableIntStateOf(0) }
    val scale = remember { Animatable(0.72f) }

    LaunchedEffect(running) {
        if (!running) {
            phaseText = "Respiración 4-7-8"
            secondsLeft = 0
            scale.animateTo(0.72f, tween(400))
            return@LaunchedEffect
        }
        while (running) {
            phaseText = "Inhala"
            for (s in 4 downTo 1) {
                secondsLeft = s
                if (s == 4) {
                    scale.animateTo(1f, tween(4_000, easing = EaseInOut))
                } else {
                    delay(1_000L)
                }
            }
            phaseText = "Mantén"
            for (s in 7 downTo 1) {
                secondsLeft = s
                delay(1_000L)
            }
            phaseText = "Exhala"
            for (s in 8 downTo 1) {
                secondsLeft = s
                if (s == 8) {
                    scale.animateTo(0.68f, tween(8_000, easing = EaseInOut))
                } else {
                    delay(1_000L)
                }
            }
            onCycleCompleted()
        }
    }

    ClayCard(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(68.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .graphicsLayer {
                            scaleX = scale.value
                            scaleY = scale.value
                        }
                        .clay(CircleShape, MaterialTheme.colorScheme.primaryContainer, elevation = 5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (running && secondsLeft > 0) "$secondsLeft" else "4-7-8",
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = phaseText,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = when {
                        running -> "Sigue el círculo a tu ritmo"
                        bonusEarnedToday -> "Bonus +500 activo hoy"
                        else -> "Completa 1 ciclo para +500 fuerza"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            ClayButton(
                text = if (running) "Parar" else "Iniciar",
                onClick = { running = !running },
            )
        }
    }
}

@Preview(name = "Rutina · Claro", showBackground = true, backgroundColor = 0xFFF6F1FB)
@Composable
private fun RoutineLightPreview() = ReposoTheme(mode = ReposoThemeMode.LIGHT) {
    ClayBackground { RoutineScreen(onPlayPreset = {}) }
}

@Preview(name = "Rutina · Oscuro", showBackground = true, backgroundColor = 0xFF12101C)
@Composable
private fun RoutineDarkPreview() = ReposoTheme(mode = ReposoThemeMode.DARK) {
    ClayBackground { RoutineScreen(onPlayPreset = {}) }
}
