package io.github.reposo.ui.screens

import android.app.Activity
import android.app.TimePickerDialog
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowRight
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.github.reposo.R
import io.github.reposo.data.NightScene
import io.github.reposo.player.Preset
import io.github.reposo.player.Presets
import io.github.reposo.ui.theme.ReposoTheme
import io.github.reposo.ui.theme.ReposoThemeMode
import io.github.reposo.ui.theme.clay
import kotlinx.coroutines.delay
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

// ---------------------------------------------------------------------------
// Paleta nocturna: el salvapantallas es siempre oscuro, aunque el tema sea claro.
// Las piezas usan la misma arcilla (relieve mate) que el resto de la app.
// ---------------------------------------------------------------------------
private val NightTop = Color(0xFF09070F)
private val NightMid = Color(0xFF151024)
private val NightBottom = Color(0xFF1E1735)
private val NightCard = Color(0xFF241E38)
private val NightAccent = Color(0xFFCFBCFF)
private val NightText = Color(0xFFEDE7FA)
private val NightMuted = Color(0xFF9A92B5)
private val NightOnAccent = Color(0xFF2A1B52)
private val NightWire = Color(0xFF3A3350)

/**
 * Salvapantallas nocturno.
 *
 * Aparece al empezar una noche y ocupa la pantalla completa: escena desbloqueable,
 * reloj, luna de arcilla, alarma inteligente, detección boca abajo y deslizador
 * para despertar directamente hacia la Investigación Matutina.
 */
@Composable
fun NightScreensaver(
    activeMixTitle: String?,
    monitoring: Boolean,
    snoreActive: Boolean,
    alarmEnabled: Boolean,
    alarmHour: Int,
    alarmMinute: Int,
    onAlarmChange: (Int?, Int?) -> Unit,
    onPlayMix: (Preset) -> Unit,
    onExit: () -> Unit,
    isPlaying: Boolean = true,
    onTogglePlay: () -> Unit = {},
    mixes: List<Preset> = Presets.all,
    scene: NightScene = NightScene.PRADO_ESTRELLADO,
    unlockedScenes: List<NightScene> = listOf(NightScene.PRADO_ESTRELLADO),
    onSelectScene: (NightScene) -> Unit = {},
    onFinishNight: () -> Unit = onExit,
    smartAlarmWindowMinutes: Int = 0,
) {
    val context = LocalContext.current
    val activity = context as? Activity

    // Un salvapantallas no debe apagarse solo: si la pantalla se apaga, no sirve.
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    // Inmersivo: se ocultan las barras y se restauran al salir, conservando lo que hubiera.
    DisposableEffect(Unit) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        val previousBehavior = controller?.systemBarsBehavior
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            if (previousBehavior != null) controller.systemBarsBehavior = previousBehavior
        }
    }

    // Detección boca abajo con acelerómetro (z < -7.5 m/s² sostenido >= 2 s).
    var isFaceDown by remember { mutableStateOf(false) }
    var faceDownSinceMs by remember { mutableLongStateOf(0L) }
    DisposableEffect(context) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val z = event.values.getOrNull(2) ?: return
                val nowMs = System.currentTimeMillis()
                if (z < -7.5f) {
                    if (faceDownSinceMs == 0L) {
                        faceDownSinceMs = nowMs
                    } else if (!isFaceDown && nowMs - faceDownSinceMs >= 2_000L) {
                        isFaceDown = true
                    }
                } else if (z > -5f) {
                    faceDownSinceMs = 0L
                    if (isFaceDown) isFaceDown = false
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (accel != null) {
            sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_NORMAL)
        }
        onDispose { sm?.unregisterListener(listener) }
    }

    // Atenuación automática de brillo tras 20 s de inactividad (y casi negro boca abajo).
    var wakeCounter by remember { mutableIntStateOf(0) }
    DisposableEffect(activity) {
        val window = activity?.window
        val originalBrightness = window?.attributes?.screenBrightness ?: -1f
        onDispose {
            if (window != null) {
                window.attributes = window.attributes.apply { screenBrightness = originalBrightness }
            }
        }
    }
    LaunchedEffect(wakeCounter, isFaceDown, activity) {
        val window = activity?.window ?: return@LaunchedEffect
        if (isFaceDown) {
            window.attributes = window.attributes.apply { screenBrightness = 0.01f }
            return@LaunchedEffect
        }
        window.attributes = window.attributes.apply { screenBrightness = -1f }
        delay(20_000L)
        window.attributes = window.attributes.apply { screenBrightness = 0.08f }
    }

    BackHandler(onBack = onExit)

    // Reloj: se refresca justo al cambiar de minuto, sin despertar al dispositivo cada segundo.
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now()
            delay(60_000L - System.currentTimeMillis() % 60_000L)
        }
    }
    val hour12 = ((now.hour + 11) % 12) + 1
    val minute = now.minute
    val suffix = if (now.hour < 12) "a. m." else "p. m."
    // Micro-desplazamiento suave cada minuto para evitar marcas en pantallas OLED.
    val driftX = ((minute % 5) - 2) * 2
    val driftY = (((minute / 5) % 3) - 1) * 2

    val bgColors = when (scene) {
        NightScene.PRADO_ESTRELLADO -> listOf(NightTop, NightMid, NightBottom, NightTop)
        NightScene.PLAYA_LUNAR -> listOf(Color(0xFF040914), Color(0xFF0B1C30), Color(0xFF132D44), Color(0xFF06111F))
        NightScene.BOSQUE_LUCIERNAGAS -> listOf(Color(0xFF040D0B), Color(0xFF0C201B), Color(0xFF132C22), Color(0xFF050E0B))
        NightScene.CABANA_NEVADA -> listOf(Color(0xFF0B0E1A), Color(0xFF161E30), Color(0xFF2B2226), Color(0xFF0D0F18))
    }

    var sceneHint by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(sceneHint) {
        if (sceneHint != null) {
            delay(2_200L)
            sceneHint = null
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to bgColors[0],
                    0.35f to bgColors[1],
                    0.72f to bgColors[2],
                    1f to bgColors[3],
                ),
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { wakeCounter++ },
    ) {
        SceneAtmosphere(scene = scene, modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AlarmPill(
                enabled = alarmEnabled,
                hour = alarmHour,
                minute = alarmMinute,
                smartAlarmWindowMinutes = smartAlarmWindowMinutes,
                onPick = {
                    wakeCounter++
                    TimePickerDialog(
                        context,
                        { _, h, m -> onAlarmChange(h, m) },
                        alarmHour,
                        alarmMinute,
                        true,
                    ).show()
                },
            )

            Spacer(Modifier.height(6.dp))

            // Pastilla discreta para cambiar entre escenas nocturnas desbloqueadas.
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.08f))
                    .clickable {
                        wakeCounter++
                        if (unlockedScenes.size > 1) {
                            val idx = unlockedScenes.indexOfFirst { it == scene }.coerceAtLeast(0)
                            onSelectScene(unlockedScenes[(idx + 1) % unlockedScenes.size])
                        } else {
                            sceneHint = "Descubre 3 posturas en el Borregodex para desbloquear Playa lunar"
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.WbTwilight,
                    contentDescription = null,
                    tint = NightAccent,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = scene.title + if (unlockedScenes.size > 1) " · cambiar" else "",
                    color = NightMuted,
                    fontSize = 11.sp,
                )
            }
            sceneHint?.let { hint ->
                Spacer(Modifier.height(2.dp))
                Text(hint, color = NightAccent, fontSize = 11.sp)
            }

            Spacer(Modifier.height(6.dp))

            Column(
                modifier = Modifier.offset(x = driftX.dp, y = driftY.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ClayMoon()

                Spacer(Modifier.height(2.dp))

                Text(
                    text = "$hour12:${minute.toString().padStart(2, '0')}",
                    color = NightText,
                    fontSize = 54.sp,
                    fontWeight = FontWeight.Light,
                    // Ancho fijo por dígito: sin esto el reloj baila al pasar de 1:59 a 2:00.
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 54.sp,
                        fontWeight = FontWeight.Light,
                        fontFeatureSettings = "tnum",
                    ),
                )

                Text(
                    text = suffix,
                    color = NightMuted,
                    fontSize = 12.sp,
                    letterSpacing = 3.sp,
                )
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = "AYUDA PARA DORMIR",
                color = NightMuted,
                fontSize = 10.sp,
                letterSpacing = 2.sp,
                fontWeight = FontWeight.Medium,
            )

            Spacer(Modifier.height(6.dp))

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
            ) {
                items(mixes, key = { it.id }) { preset ->
                    val isSelected = preset.title == activeMixTitle
                    NightMixCard(
                        preset = preset,
                        active = isSelected,
                        playing = isSelected && isPlaying,
                        onAction = {
                            wakeCounter++
                            if (isSelected) onTogglePlay() else onPlayMix(preset)
                        },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            SlideToWakeBar(
                onWake = onFinishNight,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = "Minimizar sin detener",
                color = NightMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onExit)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            )

            Spacer(Modifier.height(4.dp))

            MonitoringLabel(monitoring = monitoring, snoreActive = snoreActive)
        }

        // Capa de ultra bajo consumo cuando el teléfono está boca abajo.
        if (isFaceDown) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Boca abajo · monitoreando",
                    color = Color(0xFF3F3A4F),
                    fontSize = 13.sp,
                )
            }
        }
    }
}

@Composable
private fun SlideToWakeBar(
    onWake: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val thumbSize = 48.dp
    val trackPadding = 5.dp
    val density = LocalDensity.current
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    var triggered by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .height(thumbSize + trackPadding * 2)
            .clay(RoundedCornerShape(50), NightCard, elevation = 8.dp, softness = 0.55f)
            .padding(trackPadding),
        contentAlignment = Alignment.CenterStart,
    ) {
        val maxOffsetPx = with(density) { (maxWidth - thumbSize).toPx().coerceAtLeast(1f) }
        val progress = (dragOffsetPx / maxOffsetPx).coerceIn(0f, 1f)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = (1f - progress * 1.4f).coerceIn(0f, 1f) },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.width(thumbSize * 0.65f))
            Text(
                text = "Desliza para despertar",
                color = NightMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.KeyboardDoubleArrowRight,
                contentDescription = null,
                tint = NightMuted,
                modifier = Modifier.size(18.dp),
            )
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(dragOffsetPx.roundToInt(), 0) }
                .size(thumbSize)
                .clay(CircleShape, NightAccent, elevation = 5.dp, softness = 0.7f)
                .pointerInput(maxOffsetPx) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (!triggered && dragOffsetPx >= maxOffsetPx * 0.80f) {
                                triggered = true
                                onWake()
                            } else {
                                dragOffsetPx = 0f
                            }
                        },
                        onDragCancel = { dragOffsetPx = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            dragOffsetPx = (dragOffsetPx + dragAmount).coerceIn(0f, maxOffsetPx)
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_sheep_sleep_a),
                contentDescription = "Deslizar para despertar",
                tint = NightOnAccent,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

@Composable
private fun SceneAtmosphere(scene: NightScene, modifier: Modifier = Modifier) {
    when (scene) {
        NightScene.PRADO_ESTRELLADO -> StarField(modifier)
        NightScene.PLAYA_LUNAR -> {
            StarField(modifier)
            Canvas(modifier) {
                // Reflejos suaves de luna sobre el agua en la parte baja.
                val waterTop = size.height * 0.74f
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color(0x3058B8F0), Color(0x4520527A)),
                        startY = waterTop,
                        endY = size.height,
                    ),
                    topLeft = Offset(0f, waterTop),
                    size = Size(size.width, size.height - waterTop),
                )
                repeat(7) { idx ->
                    val y = waterTop + (size.height - waterTop) * (idx + 0.6f) / 7f
                    val halfW = (24 + idx * 14).dp.toPx()
                    drawLine(
                        color = Color(0x28D4ECFF),
                        start = Offset(size.width / 2f - halfW, y),
                        end = Offset(size.width / 2f + halfW, y),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
        NightScene.BOSQUE_LUCIERNAGAS -> FireflyField(modifier)
        NightScene.CABANA_NEVADA -> SnowField(modifier)
    }
}

/**
 * Cielo: estrellas que titilan a distinto ritmo y derivan en un lazo periódico sin saltos.
 */
@Composable
private fun StarField(modifier: Modifier = Modifier) {
    val stars = remember {
        val random = Random(11)
        List(64) {
            Star(
                x = random.nextFloat(),
                y = random.nextFloat(),
                radius = 0.6f + random.nextFloat() * 1.6f,
                alpha = 0.22f + random.nextFloat() * 0.58f,
                // Número entero de ciclos cada 60 s para que el reinicio sea imperceptible.
                cyclesPerLoop = 8 + random.nextInt(14),
                phase = random.nextFloat(),
                driftX = (random.nextFloat() - 0.5f) * 14f,
                driftY = (random.nextFloat() - 0.5f) * 10f,
            )
        }
    }

    val clock = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        clock.animateTo(
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(60_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
        )
    }

    Canvas(modifier) {
        val t = clock.value
        val twoPi = 2f * PI.toFloat()
        stars.forEach { star ->
            val twinkleAngle = (t * star.cyclesPerLoop + star.phase) * twoPi
            val twinkle = 0.35f + 0.65f * (0.5f + 0.5f * sin(twinkleAngle))
            val driftFactor = sin((t + star.phase) * twoPi)

            val center = Offset(
                x = star.x * size.width + star.driftX.dp.toPx() * driftFactor,
                y = star.y * size.height + star.driftY.dp.toPx() * driftFactor,
            )
            val r = star.radius.dp.toPx()
            val a = star.alpha * twinkle

            if (star.radius > 1.55f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = a * 0.22f), Color.Transparent),
                        center = center,
                        radius = r * 4f,
                    ),
                    radius = r * 4f,
                    center = center,
                )
            }
            drawCircle(
                color = Color.White.copy(alpha = a * 0.85f),
                radius = r,
                center = center,
            )
        }
    }
}

@Composable
private fun FireflyField(modifier: Modifier = Modifier) {
    val bugs = remember {
        val random = Random(29)
        List(28) {
            Triple(
                Offset(random.nextFloat(), 0.25f + random.nextFloat() * 0.68f),
                0.7f + random.nextFloat() * 1.1f,
                random.nextFloat(),
            )
        }
    }
    val clock = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        clock.animateTo(
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(24_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
        )
    }
    Canvas(modifier) {
        val t = clock.value
        val twoPi = 2f * PI.toFloat()
        bugs.forEachIndexed { idx, (pos, rDp, phase) ->
            val glow = 0.25f + 0.75f * (0.5f + 0.5f * sin((t * (3 + idx % 3) + phase) * twoPi))
            val c = Offset(
                x = pos.x * size.width + sin((t + phase) * twoPi) * 18.dp.toPx(),
                y = pos.y * size.height + sin((t * 2f + phase) * twoPi) * 12.dp.toPx(),
            )
            val r = rDp.dp.toPx() * 2.2f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFE57F).copy(alpha = 0.5f * glow), Color.Transparent),
                    center = c,
                    radius = r * 4f,
                ),
                radius = r * 4f,
                center = c,
            )
            drawCircle(
                color = Color(0xFFFFF5B8).copy(alpha = 0.9f * glow),
                radius = r * 0.7f,
                center = c,
            )
        }
    }
}

@Composable
private fun SnowField(modifier: Modifier = Modifier) {
    val flakes = remember {
        val random = Random(43)
        List(44) {
            Triple(
                Offset(random.nextFloat(), random.nextFloat()),
                1.0f + random.nextFloat() * 1.8f,
                0.2f + random.nextFloat() * 0.6f,
            )
        }
    }
    val clock = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        clock.animateTo(
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(18_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
        )
    }
    Canvas(modifier) {
        val t = clock.value
        val twoPi = 2f * PI.toFloat()
        // Resplandor cálido inferior simulando la cabaña.
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x38FFAD66), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.96f),
                radius = size.width * 0.85f,
            ),
            radius = size.width * 0.85f,
            center = Offset(size.width * 0.5f, size.height * 0.96f),
        )
        flakes.forEachIndexed { idx, (pos, rDp, speed) ->
            val yFrac = (pos.y + t * (1f + (idx % 2))) % 1f
            val x = pos.x * size.width + sin((t + speed) * twoPi) * 14.dp.toPx()
            drawCircle(
                color = Color(0xFFEAF2FF).copy(alpha = 0.35f + speed * 0.5f),
                radius = rDp.dp.toPx(),
                center = Offset(x, yFrac * size.height),
            )
        }
    }
}

private data class Star(
    val x: Float,
    val y: Float,
    val radius: Float,
    val alpha: Float,
    val cyclesPerLoop: Int,
    val phase: Float,
    val driftX: Float,
    val driftY: Float,
)

/**
 * Luna de arcilla: disco mate, cráteres, ojos cerrados y rubor.
 */
@Composable
private fun ClayMoon() {
    val breath by rememberInfiniteTransition(label = "moonBreath").animateFloat(
        initialValue = 1f,
        targetValue = 1.035f,
        animationSpec = infiniteRepeatable(
            animation = tween(5200, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "moonBreath",
    )

    val halo by rememberInfiniteTransition(label = "moonHalo").animateFloat(
        initialValue = 0.72f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(7300, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "moonHaloPulse",
    )

    var eyelid by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(7000)
            animate(
                initialValue = 1f,
                targetValue = 0.12f,
                animationSpec = tween(420, easing = EaseInOut),
            ) { value, _ -> eyelid = value }
            animate(
                initialValue = 0.12f,
                targetValue = 1f,
                animationSpec = tween(620, easing = EaseInOut),
            ) { value, _ -> eyelid = value }
        }
    }

    Canvas(
        Modifier
            .size(92.dp)
            .graphicsLayer {
                scaleX = breath
                scaleY = breath
            },
    ) {
        val r = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(NightAccent.copy(alpha = 0.20f * halo), Color.Transparent),
                center = center,
                radius = r * 2.05f * halo,
            ),
            radius = r * 2.05f * halo,
            center = center,
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFBF7FF), Color(0xFFDCD0F6), Color(0xFFBFAEE6)),
                center = Offset(center.x - r * 0.34f, center.y - r * 0.38f),
                radius = r * 1.65f,
            ),
            radius = r,
            center = center,
        )

        val craters = listOf(
            Triple(-0.30f, -0.22f, 0.155f),
            Triple(0.26f, -0.34f, 0.10f),
            Triple(0.34f, 0.16f, 0.075f),
        )
        craters.forEach { (dx, dy, cr) ->
            val c = Offset(center.x + r * dx, center.y + r * dy)
            drawCircle(Color(0x1A3B2A63), radius = r * cr, center = c)
            drawCircle(
                color = Color(0x33FFFFFF),
                radius = r * cr,
                center = c + Offset(0f, r * cr * 0.30f),
                style = Stroke(width = r * 0.05f),
            )
        }

        val eyeY = center.y + r * 0.06f
        val eyeDx = r * 0.34f
        val eyeW = r * 0.36f
        val eyeH = r * 0.30f * eyelid
        listOf(-1f, 1f).forEach { side ->
            drawArc(
                color = Color(0xFF5B4A84),
                startAngle = 20f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(center.x + side * eyeDx - eyeW / 2f, eyeY - eyeH / 2f),
                size = Size(eyeW, eyeH),
                style = Stroke(width = r * 0.062f, cap = StrokeCap.Round),
            )
        }

        listOf(-1f, 1f).forEach { side ->
            drawCircle(
                color = Color(0x40F2A8C4),
                radius = r * 0.15f,
                center = Offset(center.x + side * r * 0.44f, center.y + r * 0.30f),
            )
        }

        drawArc(
            color = Color(0xFF5B4A84),
            startAngle = 25f,
            sweepAngle = 130f,
            useCenter = false,
            topLeft = Offset(center.x - r * 0.11f, center.y + r * 0.18f),
            size = Size(r * 0.22f, r * 0.16f),
            style = Stroke(width = r * 0.055f, cap = StrokeCap.Round),
        )
    }
}

/** Píldora de alarma: muestra la hora si está puesta, o invita a definirla. */
@Composable
private fun AlarmPill(
    enabled: Boolean,
    hour: Int,
    minute: Int,
    smartAlarmWindowMinutes: Int = 0,
    onPick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clay(RoundedCornerShape(50), NightCard, elevation = 9.dp, softness = 0.55f)
            .clickable(onClick = onPick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Alarm,
            contentDescription = null,
            tint = NightAccent,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = if (enabled) "%02d:%02d".format(hour, minute) else "Alarma de despertar",
                color = NightText,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = when {
                    enabled && smartAlarmWindowMinutes > 0 -> "Ventana inteligente · $smartAlarmWindowMinutes min"
                    enabled -> "Despertar programado"
                    else -> "Toca para elegir la hora"
                },
                color = NightMuted,
                fontSize = 12.sp,
            )
        }
    }
}

/** Tarjeta de mezcla: botón play/pausa real cuando la mezcla está activa. */
@Composable
private fun NightMixCard(
    preset: Preset,
    active: Boolean,
    playing: Boolean,
    onAction: () -> Unit,
) {
    Box(
        Modifier
            .width(196.dp)
            .height(114.dp)
            .clay(RoundedCornerShape(24.dp), NightCard, elevation = 10.dp, softness = 0.6f)
            .clip(RoundedCornerShape(24.dp)),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(NightAccent.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(size.width * 0.30f, size.height * 0.15f),
                    radius = size.width * 0.9f,
                ),
                radius = size.width * 0.9f,
                center = Offset(size.width * 0.30f, size.height * 0.15f),
            )
        }

        Column(Modifier.fillMaxSize().padding(14.dp)) {
            Text(
                text = preset.title,
                color = NightText,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${preset.layers.size} elemento${if (preset.layers.size == 1) "" else "s"}",
                color = NightMuted,
                fontSize = 12.sp,
            )

            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clay(CircleShape, NightAccent, elevation = 6.dp, softness = 0.7f)
                        .clickable(onClick = onAction),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playing) "Pausar ${preset.title}" else "Reproducir ${preset.title}",
                        tint = NightOnAccent,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Spacer(Modifier.width(10.dp))

                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                ) {
                    if (active) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = NightAccent,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (playing) "Sonando" else "Pausado",
                            color = NightAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    } else {
                        Box(
                            Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(NightWire),
                        )
                    }
                }
            }
        }
    }
}

/** Estado del monitor: punto que late cuando hay una noche en curso. */
@Composable
private fun MonitoringLabel(monitoring: Boolean, snoreActive: Boolean) {
    val pulse by rememberInfiniteTransition(label = "monitorPulse").animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "monitorPulse",
    )

    Row(verticalAlignment = Alignment.CenterVertically) {
        if (monitoring) {
            Box(
                Modifier
                    .size(7.dp)
                    .graphicsLayer { alpha = pulse }
                    .clip(CircleShape)
                    .background(NightAccent),
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = when {
                snoreActive -> "Grabando ronquidos…"
                monitoring -> "Monitoreando…"
                else -> "Sin sesión activa"
            },
            color = NightMuted,
            fontSize = 13.sp,
            letterSpacing = 0.5.sp,
        )
    }
}

@Preview(name = "Salvapantallas", showBackground = true, backgroundColor = 0xFF09070F, heightDp = 640)
@Composable
private fun NightScreensaverPreview() = ReposoTheme(mode = ReposoThemeMode.DARK) {
    NightScreensaver(
        activeMixTitle = "Marrón profundo",
        monitoring = true,
        snoreActive = false,
        alarmEnabled = true,
        alarmHour = 7,
        alarmMinute = 0,
        onAlarmChange = { _, _ -> },
        onPlayMix = {},
        onExit = {},
    )
}
