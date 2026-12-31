@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package io.github.reposo.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.delay
import androidx.navigation.NavType
import androidx.navigation.navArgument
import io.github.reposo.data.BedtimeStampEngine
import io.github.reposo.data.BorregodexCatalog
import io.github.reposo.data.MeadowEngine
import io.github.reposo.data.MorningResearchData
import io.github.reposo.data.NightScene
import io.github.reposo.data.SettingsStore
import io.github.reposo.data.SleepClock
import io.github.reposo.data.SleepViewModel
import io.github.reposo.monitor.SleepTrackingService
import io.github.reposo.monitor.SnoreService
import io.github.reposo.player.AlarmScheduler
import io.github.reposo.player.BedtimeReminderScheduler
import io.github.reposo.player.MixStore
import io.github.reposo.player.PlayerViewModel
import io.github.reposo.player.Preset
import io.github.reposo.player.Presets
import io.github.reposo.ui.screens.BorregodexScreen
import io.github.reposo.ui.screens.HomeScreen
import io.github.reposo.ui.screens.MorningReportDialog
import io.github.reposo.ui.screens.NightScreensaver
import io.github.reposo.ui.screens.MixerScreen
import io.github.reposo.ui.screens.RonquidosScreen
import io.github.reposo.ui.screens.RoutineScreen
import io.github.reposo.ui.screens.SessionDetailScreen
import io.github.reposo.ui.screens.SettingsScreen
import io.github.reposo.ui.screens.SleepScreen
import io.github.reposo.ui.screens.SoundsScreen
import io.github.reposo.ui.screens.StatsScreen
import io.github.reposo.ui.theme.ClayBackground
import io.github.reposo.ui.theme.ClayCard
import io.github.reposo.ui.theme.ClayPillShape
import io.github.reposo.ui.theme.ReposoThemeMode
import java.time.LocalTime

private const val MIXER_ROUTE = "mixer"
private const val SNORE_ROUTE = "snore"
private const val BORREGODEX_ROUTE = "borregodex"
private const val SESSION_DETAIL_ROUTE = "session/{sessionId}"

/**
 * Alto de la barra flotante, publicado a las pantallas.
 *
 * La barra ya no reserva espacio (flota sobre el contenido), así que el final de cada
 * lista se lee debajo de ella. Las pantallas usan este valor como relleno inferior para
 * que el último elemento pueda subir por encima en vez de quedar tapado.
 */
internal val LocalBottomBarInset = staticCompositionLocalOf { 0.dp }

@Composable
fun ReposoApp(
    themeMode: ReposoThemeMode,
    onThemeModeChange: (ReposoThemeMode) -> Unit,
    playerVm: PlayerViewModel = viewModel(),
    sleepVm: SleepViewModel = viewModel(),
) {
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val showBottomBar = route == null || Destination.entries.any { it.route == route }
    val player by playerVm.state.collectAsStateWithLifecycle()
    val lastMix by playerVm.lastMix.collectAsStateWithLifecycle()
    val sleepTimerMinutes by playerVm.sleepTimerMinutes.collectAsStateWithLifecycle()
    val sessions by sleepVm.sessions.collectAsStateWithLifecycle()
    val snoreClips by sleepVm.snoreClips.collectAsStateWithLifecycle()
    val movementBuckets by sleepVm.movementBuckets.collectAsStateWithLifecycle()
    val discoveries by sleepVm.discoveries.collectAsStateWithLifecycle()
    val bedtimeStamps by sleepVm.bedtimeStamps.collectAsStateWithLifecycle()
    val windDownDates by sleepVm.windDownDates.collectAsStateWithLifecycle()
    val nightSceneId by sleepVm.nightSceneId.collectAsStateWithLifecycle()
    val active by sleepVm.active.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val density = LocalDensity.current
    // Alto de la barra flotante; se mide en el sitio y se publica a las pantallas.
    var bottomBarInset by remember { mutableStateOf(0.dp) }
    val settingsStore = remember { SettingsStore(context) }
    val mixStore = remember { MixStore(context) }
    var alarmEnabled by remember { mutableStateOf(settingsStore.alarmEnabled) }
    var alarmHour by remember { mutableStateOf(settingsStore.alarmHour) }
    var alarmMinute by remember { mutableStateOf(settingsStore.alarmMinute) }
    var smartAlarmWindowMinutes by remember { mutableStateOf(settingsStore.smartAlarmWindowMinutes) }
    var bedtimeEnabled by remember { mutableStateOf(settingsStore.bedtimeReminderEnabled) }
    var bedtimeHour by remember { mutableStateOf(settingsStore.bedtimeHour) }
    var bedtimeMinute by remember { mutableStateOf(settingsStore.bedtimeMinute) }
    var autoMonitor by remember { mutableStateOf(settingsStore.autoMonitor) }
    var soundEnabled by remember { mutableStateOf(settingsStore.sleepSoundEnabled) }

    var snoreActive by remember { mutableStateOf(settingsStore.snoreActive) }
    var snoreStartMs by remember { mutableStateOf(settingsStore.snoreStartMs) }

    val discoveredPosesCount = remember(discoveries) { discoveries.map { it.poseId }.distinct().size }
    val activeScene = remember(nightSceneId) { NightScene.fromId(nightSceneId) }
    val unlockedScenes = remember(discoveredPosesCount) {
        NightScene.entries.filter { it.isUnlocked(discoveredPosesCount) }
    }
    val todayLogical = remember(sessions.size, bedtimeStamps.size, windDownDates.size) {
        SleepClock.logicalSleepDate(System.currentTimeMillis())
    }
    val windDownBonusEarnedToday = remember(windDownDates, todayLogical) {
        todayLogical.toString() in windDownDates
    }
    val weekStampCard = remember(bedtimeStamps, todayLogical) {
        BedtimeStampEngine.weekCardState(bedtimeStamps, todayLogical)
    }
    val regularityGrade = remember(sessions, todayLogical) {
        BedtimeStampEngine.computeWeeklyRegularity(sessions, today = todayLogical)
    }
    val meadowStatus = remember(sessions, movementBuckets, bedtimeStamps, windDownDates, todayLogical) {
        MeadowEngine.evaluateWeek(
            sessions = sessions,
            buckets = movementBuckets,
            stamps = bedtimeStamps,
            windDownDates = windDownDates,
            goalMinutes = settingsStore.sleepGoalMinutes,
            today = todayLogical,
        )
    }
    val withinBedtimeWindow = remember(bedtimeHour, bedtimeMinute, active) {
        val nowTime = LocalTime.now()
        val offset = SleepClock.signedBedtimeOffsetMinutes(bedtimeHour, bedtimeMinute, nowTime.hour, nowTime.minute)
        SleepClock.isWithinBedtimeWindow(offset)
    }

    fun updateSmartAlarmWindow(minutes: Int) {
        smartAlarmWindowMinutes = minutes
        settingsStore.smartAlarmWindowMinutes = minutes
    }

    // El muestreo de movimiento vive en SleepTrackingService (servicio en primer
    // plano): sobrevive a cerrar la app, a Doze y a reiniciar el teléfono. Aquí solo
    // se sincroniza con el estado de la sesión y el ajuste de monitor automático.
    LaunchedEffect(active != null, autoMonitor) {
        if (active != null && autoMonitor) {
            SleepTrackingService.start(context)
        } else {
            SleepTrackingService.stop(context)
        }
    }

    // Salvapantallas nocturno: se abre al empezar la noche y se cierra con "Salir"
    // sin detener la sesión (el sueño sigue registrándose de fondo).
    var nightMode by rememberSaveable { mutableStateOf(false) }

    fun updateAlarm(h: Int?, m: Int?) {
        if (h == null || m == null) {
            alarmEnabled = false
            settingsStore.alarmEnabled = false
            AlarmScheduler.cancel(context)
        } else {
            alarmEnabled = true
            alarmHour = h
            alarmMinute = m
            settingsStore.alarmEnabled = true
            settingsStore.alarmHour = h
            settingsStore.alarmMinute = m
            AlarmScheduler.schedule(context, h, m)
        }
    }

    fun updateBedtime(enabled: Boolean, h: Int, m: Int) {
        bedtimeEnabled = enabled
        bedtimeHour = h
        bedtimeMinute = m
        settingsStore.bedtimeReminderEnabled = enabled
        settingsStore.bedtimeHour = h
        settingsStore.bedtimeMinute = m
        if (enabled) {
            BedtimeReminderScheduler.schedule(context, h, m)
        } else {
            BedtimeReminderScheduler.cancel(context)
        }
    }

    fun startSnore() {
        if (settingsStore.snoreStartMs == 0L) {
            settingsStore.snoreStartMs = System.currentTimeMillis()
        }
        SnoreService.start(context)
        snoreActive = settingsStore.snoreActive
        snoreStartMs = settingsStore.snoreStartMs
    }

    fun hasMicPermission(): Boolean =
        androidx.core.content.ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.RECORD_AUDIO,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

    val snorePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) startSnore()
    }

    /**
     * Arranca la noche, la reproducción (si está activa) y la grabación de ronquidos.
     */
    fun startNight() {
        sleepVm.start(lastMix?.title ?: Presets.all.first().title)
        if (soundEnabled) {
            playerVm.playLast()
        }
        nightMode = true

        when {
            snoreActive -> Unit // ya estaba grabando
            hasMicPermission() -> startSnore()
            else -> snorePermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
        }
    }

    // Si el servicio se detiene solo (micrófono fallido), sincronizar el estado.
    LaunchedEffect(snoreActive) {
        while (snoreActive) {
            delay(3_000)
            if (!settingsStore.snoreActive) {
                snoreActive = false
                snoreStartMs = 0
            } else {
                snoreStartMs = settingsStore.snoreStartMs
            }
        }
    }

    // Las alarmas y recordatorios sobreviven al proceso, pero no a un reinicio: reprogramar al abrir.
    remember {
        AlarmScheduler.rescheduleIfEnabled(context)
        BedtimeReminderScheduler.rescheduleIfEnabled(context)
        true
    }

    LaunchedEffect(active) {
        if (active == null) nightMode = false
    }

    // Investigación Matutina: cuando la sesión activa se cierra, se calcula de forma
    // atómica e idempotente en SleepViewModel (sello + prado + Borregodex).
    var morningResearch by remember { mutableStateOf<MorningResearchData?>(null) }
    var lastActiveId by rememberSaveable { mutableLongStateOf(0L) }
    LaunchedEffect(active) {
        val current = active
        if (current != null) {
            lastActiveId = current.id
        } else if (lastActiveId != 0L) {
            val finishedId = lastActiveId
            lastActiveId = 0L
            morningResearch = sleepVm.buildMorningResearch(finishedId)
        }
    }

    fun finishCurrentNight() {
        sleepVm.stop()
        playerVm.pause()
        snoreActive = false
        snoreStartMs = 0L
        nightMode = false
    }

    LaunchedEffect(route) {
        // Al navegar fuera de Dormir el overlay pierde sentido.
        if (route != Destination.Sleep.route) nightMode = false
    }

    val nightMixes = remember(nightMode, lastMix) {
        val savedAsPresets = mixStore.loadMixes().mapIndexed { idx, mix ->
            Preset(
                id = "saved_${idx}_${mix.title}",
                title = mix.title,
                subtitle = "${mix.layers.size} sonido(s)",
                goal = "",
                layers = mix.layers,
            )
        }
        (savedAsPresets + Presets.all).distinctBy { it.title }
    }

    // El fondo envuelve todo. Sin Scaffold: su bottomBar reservaba una franja opaca y el
    // contenido se cortaba en seco contra ese borde (el "cuadro" que recortaba tarjetas y
    // botones). Ahora la barra flota encima y el contenido pasa por detrás.
    ClayBackground {
        Box(Modifier.fillMaxSize()) {
            CompositionLocalProvider(
                LocalOverscrollConfiguration provides null,
                LocalBottomBarInset provides if (showBottomBar) bottomBarInset else 0.dp,
            ) {
                NavHost(
                    nav,
                    startDestination = Destination.Home.route,
                    modifier = Modifier.fillMaxSize().statusBarsPadding(),
                    enterTransition = { fadeIn(animationSpec = tween(300)) },
                    exitTransition = { fadeOut(animationSpec = tween(300)) },
                    popEnterTransition = { fadeIn(animationSpec = tween(300)) },
                    popExitTransition = { fadeOut(animationSpec = tween(300)) },
                ) {
                    composable(Destination.Home.route) {
                        HomeScreen(
                            lastMix = lastMix,
                            playerState = player,
                            onResume = playerVm::playLast,
                            onTogglePlay = playerVm::togglePlay,
                            onPlayPreset = { playerVm.playMix(it.title, it.layers) },
                            onCreateMix = { nav.navigate(MIXER_ROUTE) },
                            meadowStatus = meadowStatus,
                            discoveredPosesCount = discoveredPosesCount,
                            totalPosesCount = BorregodexCatalog.all.size,
                            windDownBonusEarnedToday = windDownBonusEarnedToday,
                            onOpenBorregodex = { nav.navigate(BORREGODEX_ROUTE) },
                            onWindDownCompleted = { sleepVm.recordWindDownBonus() },
                        )
                    }
                    composable(Destination.Routine.route) {
                        RoutineScreen(
                            onPlayPreset = { playerVm.playMix(it.title, it.layers) },
                            bedtimeEnabled = bedtimeEnabled,
                            bedtimeHour = bedtimeHour,
                            bedtimeMinute = bedtimeMinute,
                            onBedtimeChange = ::updateBedtime,
                            alarmEnabled = alarmEnabled,
                            alarmHour = alarmHour,
                            alarmMinute = alarmMinute,
                            onAlarmChange = ::updateAlarm,
                            autoMonitor = autoMonitor,
                            onAutoMonitorChange = { enabled ->
                                autoMonitor = enabled
                                settingsStore.autoMonitor = enabled
                            },
                            smartAlarmWindowMinutes = smartAlarmWindowMinutes,
                            onSmartAlarmWindowChange = ::updateSmartAlarmWindow,
                            stampCard = weekStampCard,
                            regularityGrade = regularityGrade,
                            windDownBonusEarnedToday = windDownBonusEarnedToday,
                            onWindDownCompleted = { sleepVm.recordWindDownBonus() },
                        )
                    }
                    composable(Destination.Sleep.route) {
                        SleepScreen(
                            active = active,
                            mixTitle = lastMix?.title,
                            onStart = { startNight() },
                            onStop = ::finishCurrentNight,
                            onOpenNightMode = { nightMode = true },
                            selectedTimerMinutes = sleepTimerMinutes,
                            onTimerSelected = playerVm::setSleepTimer,
                            soundEnabled = soundEnabled,
                            onSoundEnabledChange = { enabled ->
                                soundEnabled = enabled
                                settingsStore.sleepSoundEnabled = enabled
                            },
                            alarmEnabled = alarmEnabled,
                            alarmHour = alarmHour,
                            alarmMinute = alarmMinute,
                            onAlarmChange = ::updateAlarm,
                            snoreActive = snoreActive,
                            snoreStartMs = snoreStartMs,
                            onSnoreToggle = {
                                if (snoreActive) {
                                    SnoreService.stop(context)
                                    snoreActive = false
                                    snoreStartMs = 0
                                    settingsStore.snoreActive = false
                                    settingsStore.snoreStartMs = 0
                                } else if (hasMicPermission()) {
                                    startSnore()
                                } else {
                                    snorePermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            meadowRankLabel = meadowStatus.rankLabel,
                            nightScene = activeScene,
                            unlockedScenes = unlockedScenes,
                            onSelectNightScene = { sleepVm.selectNightScene(it.id) },
                            withinBedtimeWindow = withinBedtimeWindow,
                            smartAlarmWindowMinutes = smartAlarmWindowMinutes,
                        )
                    }
                    composable(Destination.Stats.route) {
                        LaunchedEffect(Unit) { sleepVm.cleanupSnore() }
                        StatsScreen(
                            sessions = sessions,
                            snoreClips = snoreClips,
                            onOpenSnore = { nav.navigate(SNORE_ROUTE) },
                            movementBuckets = movementBuckets,
                            sleepGoalMinutes = settingsStore.sleepGoalMinutes,
                            onDeleteSession = sleepVm::deleteSession,
                            discoveredPosesCount = discoveredPosesCount,
                            regularityGrade = regularityGrade,
                            onOpenBorregodex = { nav.navigate(BORREGODEX_ROUTE) },
                            onOpenSession = { id -> nav.navigate("session/$id") },
                        )
                    }
                    composable(Destination.Settings.route) {
                        SettingsScreen(
                            themeMode = themeMode,
                            onThemeModeChange = onThemeModeChange,
                            onVolumeCapChange = playerVm::setVolumeCap,
                            onPlayMix = { playerVm.playMix(it.title, it.layers) },
                            sessions = sessions,
                            snoreClips = snoreClips,
                            movementBuckets = movementBuckets,
                            onClearAllData = {
                                sleepVm.clearAllData()
                                playerVm.clearSavedState()
                                snoreActive = false
                                snoreStartMs = 0L
                            },
                            smartAlarmWindowMinutes = smartAlarmWindowMinutes,
                            onSmartAlarmWindowChange = ::updateSmartAlarmWindow,
                            nightSceneId = nightSceneId,
                            discoveredPosesCount = discoveredPosesCount,
                            onSelectNightScene = sleepVm::selectNightScene,
                        )
                    }
                    composable(MIXER_ROUTE) {
                        MixerScreen(
                            onBack = { nav.popBackStack() },
                            onPlay = { playerVm.playMix("Mi mezcla", it) },
                            onVolume = playerVm::setVolume,
                            onSave = { name, layers -> playerVm.saveMix(name, layers) },
                            onMoreSounds = { nav.navigate("sounds") },
                        )
                    }
                    composable("sounds") {
                        SoundsScreen(onBack = { nav.popBackStack() })
                    }
                    composable(SNORE_ROUTE) {
                        RonquidosScreen(
                            clips = snoreClips,
                            onBack = { nav.popBackStack() },
                            onDelete = sleepVm::deleteSnore,
                        )
                        LaunchedEffect(Unit) { sleepVm.cleanupSnore() }
                    }
                    composable(BORREGODEX_ROUTE) {
                        BorregodexScreen(
                            discoveries = discoveries,
                            onBack = { nav.popBackStack() },
                        )
                    }
                    composable(
                        route = SESSION_DETAIL_ROUTE,
                        arguments = listOf(navArgument("sessionId") { type = NavType.LongType }),
                    ) { backStackEntry ->
                        val sessionId = backStackEntry.arguments?.getLong("sessionId") ?: 0L
                        val target = sessions.firstOrNull { it.id == sessionId }
                        SessionDetailScreen(
                            session = target,
                            allSessions = sessions,
                            movementBuckets = movementBuckets,
                            discoveries = discoveries,
                            snoreClips = snoreClips,
                            sleepGoalMinutes = settingsStore.sleepGoalMinutes,
                            onSaveNotes = sleepVm::updateSessionNotes,
                            onOpenSnore = { nav.navigate(SNORE_ROUTE) },
                            onBack = { nav.popBackStack() },
                        )
                    }
                }
            }

            // Barra flotante: solo en pestañas principales para dejar limpias las subpantallas.
            if (showBottomBar) {
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .onSizeChanged { bottomBarInset = with(density) { it.height.toDp() } }
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.30f to MaterialTheme.colorScheme.background.copy(alpha = 0.55f),
                                0.62f to MaterialTheme.colorScheme.background.copy(alpha = 0.90f),
                                1f to MaterialTheme.colorScheme.background,
                            ),
                        )
                        .navigationBarsPadding(),
                ) {
                    AnimatedVisibility(
                        visible = player.title != null,
                        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                    ) {
                        MiniPlayer(player, onToggle = playerVm::togglePlay)
                    }
                    BottomNavigationBar(
                        currentRoute = route,
                        onNavigate = { targetRoute ->
                            nav.navigate(targetRoute) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
            }
        }

        // Encima de todo, incluida la barra inferior: es un salvapantallas, no una pantalla.
        AnimatedVisibility(
            visible = nightMode && active != null,
            enter = fadeIn(animationSpec = tween(450)),
            exit = fadeOut(animationSpec = tween(350)),
        ) {
            NightScreensaver(
                activeMixTitle = player.title ?: lastMix?.title,
                monitoring = active != null && autoMonitor,
                snoreActive = snoreActive,
                alarmEnabled = alarmEnabled,
                alarmHour = alarmHour,
                alarmMinute = alarmMinute,
                onAlarmChange = ::updateAlarm,
                onPlayMix = { playerVm.playMix(it.title, it.layers) },
                onExit = { nightMode = false },
                isPlaying = player.isPlaying,
                onTogglePlay = playerVm::togglePlay,
                mixes = nightMixes,
                scene = activeScene,
                unlockedScenes = unlockedScenes,
                onSelectScene = { sleepVm.selectNightScene(it.id) },
                onFinishNight = ::finishCurrentNight,
                smartAlarmWindowMinutes = smartAlarmWindowMinutes,
            )
        }

        morningResearch?.let { research ->
            MorningReportDialog(
                research = research,
                onSaveTags = { sessionId, tags ->
                    sleepVm.updateSessionNotes(sessionId, research.session.note, tags)
                },
                onOpenBorregodex = { nav.navigate(BORREGODEX_ROUTE) },
                onDismiss = { morningResearch = null },
            )
        }
    }
}

@Composable
fun BottomNavigationBar(currentRoute: String?, onNavigate: (String) -> Unit) {
    val colorScheme = MaterialTheme.colorScheme
    val destinations = Destination.entries

    ClayCard(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = ClayPillShape,
        padding = 6.dp,
        elevation = 8.dp,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val itemWidth = maxWidth / destinations.size
            val density = LocalDensity.current
            var rowHeight by remember { mutableStateOf(0.dp) }
            val selectedIndex = destinations.indexOfFirst { it.route == currentRoute }

            val pillX by animateDpAsState(
                targetValue = if (selectedIndex >= 0) itemWidth * selectedIndex else 0.dp,
                animationSpec = spring(dampingRatio = 0.65f, stiffness = 400f),
                label = "pillX",
            )
            val pillAlpha by animateFloatAsState(
                targetValue = if (selectedIndex >= 0) 1f else 0f,
                label = "pillAlpha",
            )

            Box(
                Modifier
                    .offset(x = pillX)
                    .width(itemWidth)
                    .height(rowHeight)
                    .graphicsLayer { alpha = pillAlpha }
                    .background(colorScheme.primaryContainer, ClayPillShape),
            )

            Row(
                Modifier
                    .fillMaxWidth()
                    .onSizeChanged { size ->
                        rowHeight = with(density) { size.height.toDp() }
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                destinations.forEach { d ->
                    val selected = currentRoute == d.route
                    val tint by animateColorAsState(
                        targetValue = if (selected) {
                            colorScheme.onPrimaryContainer
                        } else {
                            colorScheme.onSurfaceVariant
                        },
                        label = "tint",
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(ClayPillShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onNavigate(d.route) }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            d.icon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            stringResource(d.label),
                            style = MaterialTheme.typography.labelSmall,
                            color = tint,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
