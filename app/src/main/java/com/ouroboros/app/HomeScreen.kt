package com.ouroboros.app

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val THRESHOLD_CHOICES = listOf(30, 60, 90, 120)
private val TABS = listOf(
    R.string.tab_home to R.drawable.ic_home,
    R.string.tab_focus to R.drawable.ic_focus,
    R.string.tab_settings to R.drawable.ic_settings,
)

@Composable
fun HomeScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleResumeEffect(Unit) {
        today = LocalDate.now()
        onPauseOrDispose {}
    }
    val rows by remember(today) { ScrollDatabase.get(context).dao().since(today.minusDays(13).toString()) }
        .collectAsStateWithLifecycle(emptyList())
    val threshold by remember { thresholdMinutes(context) }
        .collectAsStateWithLifecycle(DEFAULT_THRESHOLD_MINUTES)
    fun save(minutes: Int) {
        scope.launch { setThresholdMinutes(context, minutes) }
    }

    val scores by remember(today) { bestScores(context, lastSevenDays(emptyList(), today).map { it.first }) }
        .collectAsStateWithLifecycle(emptyList())

    val week = lastSevenDays(rows, today)
    val demo = threshold == DEMO_THRESHOLD_MINUTES

    val pager = rememberPagerState { TABS.size }
    fun open(tab: Int) {
        scope.launch { pager.animateScrollToPage(tab) }
    }
    // Index into week; back to today (the last) when the day changes.
    var selected by rememberSaveable(today) { mutableIntStateOf(6) }
    BackHandler(enabled = pager.targetPage != 0 || selected != 6) {
        selected = 6
        open(0)
    }
    val homeScroll = rememberScrollState()
    val focusScroll = rememberScrollState()
    val settingsScroll = rememberScrollState()
    // Snakes stop while the tabs slide. The wave, drawn on the main thread, also stops while the page scrolls.
    fun still(tab: Int) = pager.currentPage == tab && !pager.isScrollInProgress
    val clock = rememberClock { still(0) && !homeScroll.isScrollInProgress }

    Scaffold(
        bottomBar = {
            ShortNavigationBar {
                TABS.forEachIndexed { index, (label, icon) ->
                    ShortNavigationBarItem(
                        selected = pager.targetPage == index,
                        onClick = { open(index) },
                        icon = { Icon(painterResource(icon), contentDescription = null) },
                        label = { Text(stringResource(label)) },
                        // Light grey indicator, so the selected icon stays dark.
                        colors = ShortNavigationBarItemDefaults.colors(
                            selectedIconColor = Ink,
                            selectedTextColorTopIconPosition = Ink,
                            selectedIndicatorColor = Color(0xFFE4E4E8),
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        // Every tab stays composed, so sliding between them is smooth.
        HorizontalPager(pager, beyondViewportPageCount = TABS.lastIndex) { page -> when (page) {
            0 -> {
                val day = week[selected].first
                val dayLimit = limitForDay(threshold, day == today)
                // A level picked in the strip, shown for a while in place of the day.
                var preview by remember { mutableStateOf<Int?>(null) }
                val seconds = preview?.let { levelStart(it, thresholdSeconds(dayLimit)) } ?: week[selected].second
                LaunchedEffect(preview) {
                    if (preview != null) {
                        delay(PREVIEW_MS)
                        preview = null
                    }
                }
                val dayLevel = doomLevel(seconds, dayLimit)
                val background by animateColorAsState(LevelBackground[dayLevel], tween(500), label = "background")
                val fill by animateColorAsState(LevelFill[dayLevel], tween(500), label = "fill colour")
                val fraction by animateFloatAsState(fillFraction(seconds, dayLimit), tween(700), label = "fill")
                val percent = seconds * 100L / thresholdSeconds(dayLimit)
                val locale = LocalConfiguration.current.locales[0]
                val date = remember(day, locale) { DateTimeFormatter.ofPattern("EEEE d MMMM", locale).format(day) }
                val layout = LocalLayoutDirection.current
                // No top padding: the hero goes behind the status bar.
                BoxWithConstraints(
                    Modifier
                        .fillMaxSize()
                        .padding(
                            start = padding.calculateStartPadding(layout),
                            end = padding.calculateEndPadding(layout),
                            bottom = padding.calculateBottomPadding(),
                        ),
                ) {
                    val heroHeight = (maxHeight - 24.dp).coerceAtLeast(0.dp)
                    // What is left after the text, level strip and button at normal font size.
                    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                    val snakeHeight = (heroHeight - statusBar - 292.dp).coerceIn(170.dp, 400.dp)
                    Column(Modifier.fillMaxSize().verticalScroll(homeScroll)) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = heroHeight)
                                .drawBehind { drawRect(background) },
                            propagateMinConstraints = true,
                        ) {
                            // Its own layer, so a moving wave does not redraw the text and days.
                            Canvas(Modifier.matchParentSize().graphicsLayer {}) {
                                if (fraction <= 0f) return@Canvas
                                val top = size.height * (1f - fraction)
                                // Flattens out near empty and full; none at all when full.
                                val wave = minOf(8.dp.toPx(), top, size.height - top)
                                val path = Path().apply {
                                    moveTo(0f, size.height)
                                    for (i in 0..48) lineTo(size.width * i / 48, top + wave * sin(i / 16f * PI.toFloat() + clock.value * 1.2f))
                                    lineTo(size.width, size.height)
                                    close()
                                }
                                drawPath(path, fill)
                            }
                            Column(
                                Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Column(
                                    Modifier.padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        when {
                                            preview != null -> stringResource(R.string.preview_hint)
                                            else -> stringResource(
                                                R.string.day_and_level,
                                                if (day == today) stringResource(R.string.today_date, date) else date,
                                                dayLevel,
                                            )
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Ink,
                                        textAlign = TextAlign.Center,
                                    )
                                    val inSeconds = preview != null && thresholdSeconds(dayLimit) < 60
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        RollingMinutes(
                                            when {
                                                inSeconds -> seconds
                                                preview != null -> (seconds + 59) / 60
                                                else -> seconds / 60
                                            },
                                        )
                                        Text(
                                            when {
                                                inSeconds -> stringResource(R.string.preview_seconds)
                                                preview != null -> stringResource(R.string.preview_minutes)
                                                percent >= 100 -> stringResource(R.string.over_limit)
                                                else -> stringResource(R.string.percent_of_limit, percent)
                                            },
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = Ink,
                                        )
                                    }
                                    Text(
                                        stringArrayResource(R.array.doom_moods)[dayLevel],
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Ink,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                // Edge to edge: the lying snakes are limited by width, not height.
                                LivingSnake(
                                    preview?.let { "$it" } ?: snakePose(dayLevel, day),
                                    dayLevel,
                                    Modifier.fillMaxWidth().height(snakeHeight),
                                    onTap = preview?.let { { preview = (it + 1) % LevelFill.size } },
                                ) { still(0) }
                                Spacer(Modifier.weight(1f))
                                Column(
                                    Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    LevelStrip(dayLevel, thresholdSeconds(dayLimit)) { preview = it }
                                    if (day == today) {
                                        BouncyButton(stringResource(R.string.take_break)) {
                                            context.startActivity(Intent(context, GameActivity::class.java))
                                        }
                                    } else {
                                        BouncyButton(stringResource(R.string.back_to_today)) {
                                            preview = null
                                            selected = 6
                                        }
                                    }
                                }
                            }
                        }
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.background)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Section {
                                val limit = limitForDay(threshold, isToday = false)
                                Text(stringResource(R.string.week_title), style = MaterialTheme.typography.titleMedium)
                                WeekChart(week, unit = 60, floor = 60, limit = thresholdSeconds(limit), picked = selected) {
                                    selected = it
                                    preview = null
                                    scope.launch { homeScroll.animateScrollTo(0) }
                                }
                                Text(
                                    stringResource(R.string.week_summary, dailyAverage(week) / 60, limit),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            SecondaryButton(stringResource(R.string.pause_banking)) {
                                ScrollWatcherService.pause()
                                Toast.makeText(context, R.string.paused_toast, Toast.LENGTH_LONG).show()
                                // Leaving also means the next launch re-checks and shows how to turn it back on.
                                (context as? Activity)?.finishAndRemoveTask()
                            }
                            Text(
                                stringResource(R.string.ready_body),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    }
                }
            }
            1 -> Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(focusScroll).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GameSection(today) { still(1) }
                Section {
                    Text(stringResource(R.string.focus_week_title), style = MaterialTheme.typography.titleMedium)
                    if (scores.isNotEmpty()) WeekChart(scores, unit = 1, floor = 10)
                }
                NotificationSection(today)
            }
            else -> Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(settingsScroll).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Section {
                    Text(stringResource(R.string.threshold_title), style = MaterialTheme.typography.titleMedium)
                    // Bare numbers, the unit is in the title: four fit on one row, also with large system fonts.
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        THRESHOLD_CHOICES.forEach { minutes ->
                            val spoken = stringResource(R.string.minutes_short, minutes)
                            FilterChip(
                                selected = threshold == minutes,
                                enabled = !demo,
                                onClick = { save(minutes) },
                                label = {
                                    Text(
                                        "$minutes",
                                        Modifier.fillMaxWidth().semantics { contentDescription = spoken },
                                        textAlign = TextAlign.Center,
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .toggleable(value = demo, role = Role.Switch) {
                                save(if (it) DEMO_THRESHOLD_MINUTES else DEFAULT_THRESHOLD_MINUTES)
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.demo_mode))
                            Text(stringResource(R.string.demo_mode_hint), style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked = demo, onCheckedChange = null)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SnakeLoop("lock", Modifier.size(112.dp, 72.dp)) { still(2) }
                    Text(stringResource(R.string.permission_local), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                }
                ShareSection(rows, scores, today)
                ExportButton(today)
                DeleteDataButton()
                Text(
                    stringResource(R.string.shortcut_hint),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        } }
    }
}

/**
 * Seconds that only pass while [running]. Read it in draw code, so a tick redraws without recomposing.
 * Ticks every second frame: slow motion looks the same, and older phones get half the work.
 */
@Composable
private fun rememberClock(running: () -> Boolean): State<Float> = produceState(0f) {
    // Stands still when the user has turned animations off.
    if (!ValueAnimator.areAnimatorsEnabled()) return@produceState
    while (true) {
        snapshotFlow(running).first { it }
        var last = withInfiniteAnimationFrameMillis { it }
        while (running()) {
            withInfiniteAnimationFrameMillis {}
            withInfiniteAnimationFrameMillis {
                value += (it - last) / 1000f
                last = it
            }
        }
    }
}

@Composable
private fun RollingMinutes(minutes: Int) {
    val shown by animateIntAsState(minutes, tween(600), label = "minutes")
    Text("$shown", style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Bold, color = Ink)
}

/** assets/snake folder for a day: levels 2 and 3 take turns between poses, so a week does not look the same every day. */
fun snakePose(level: Int, day: LocalDate): String {
    val poses = when (level) {
        2 -> listOf("2", "droop", "worried", "stretch")
        3 -> listOf("3", "startled")
        else -> listOf("$level")
    }
    return poses[Math.floorMod(day.toEpochDay(), poses.size)]
}

private const val PREVIEW_MS = 6_000L

/** One round of the startled loop. */
private const val REACTION_MS = 3_500L

/** Springs up in its new pose when the pose changes. A touch startles it, the next one gets a heart, unless [onTap] is given. */
@Composable
private fun LivingSnake(pose: String, level: Int, modifier: Modifier, onTap: (() -> Unit)?, running: () -> Boolean) {
    val ground = TransformOrigin(0.5f, 1f)
    val haptics = LocalHapticFeedback.current
    var reaction by remember(pose) { mutableStateOf<String?>(null) }
    LaunchedEffect(pose, reaction) {
        if (reaction != null) {
            delay(REACTION_MS)
            reaction = null
        }
    }
    AnimatedContent(
        targetState = reaction ?: pose,
        modifier = modifier.clickable(
            interactionSource = null,
            indication = null,
            onClickLabel = stringResource(R.string.touch_snake),
        ) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            if (onTap != null) onTap() else reaction = if ((reaction ?: pose) == "startled") "heart" else "startled"
        },
        transitionSpec = {
            fadeIn(tween(200)) + scaleIn(spring(0.5f, Spring.StiffnessLow), 0.8f, ground) togetherWith fadeOut(tween(120))
        },
        label = "snake",
    ) { shown ->
        SnakeLoop(shown, Modifier.fillMaxSize(), stringResource(R.string.snake_description, level), running)
    }
}

/** The black main button. Gives a little under the finger and springs back. */
@Composable
fun BouncyButton(text: String, onClick: () -> Unit) {
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, spring(0.45f, Spring.StiffnessMediumLow), label = "press")
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        interactionSource = touches,
    ) { Text(text) }
}

/** Dark text and a clear edge, because Material's grey default looks disabled here. */
@Composable
fun SecondaryButton(text: String, color: Color = Ink, onClick: () -> Unit) = OutlinedButton(
    onClick = onClick,
    modifier = Modifier.fillMaxWidth(),
    colors = ButtonDefaults.outlinedButtonColors(contentColor = color),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
) { Text(text) }

@Composable
fun Section(
    color: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = color),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

/** The five snakes with the scrolling time that brings each one out. The one shown has a ring; a touch previews one. */
@Composable
private fun LevelStrip(level: Int, limitSeconds: Int, onPick: (Int) -> Unit) {
    val moods = stringArrayResource(R.array.doom_moods)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        LevelFill.indices.forEach { index ->
            val from = levelStart(index, limitSeconds)
            val shape = RoundedCornerShape(16.dp)
            Column(
                Modifier
                    .weight(1f)
                    .clip(shape)
                    .clickable(role = Role.Button) { onPick(index) }
                    .semantics { selected = index == level },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SnakeLoop(
                    "$index",
                    Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .background(Color.White, shape)
                        .then(if (index == level) Modifier.border(2.dp, Ink, shape) else Modifier)
                        .padding(4.dp),
                    moods[index],
                ) { false }
                Text(
                    if (limitSeconds < 60) stringResource(R.string.from_seconds, from)
                    else stringResource(R.string.from_minutes, (from + 59) / 60),
                    style = MaterialTheme.typography.labelSmall,
                    color = Ink,
                )
            }
        }
    }
}

private val LimitLine = Color(0xFFC62828)

/** [picked] is the dark bar. With [onPick], a touch picks a day. */
@Composable
private fun WeekChart(
    week: List<Pair<LocalDate, Int>>, unit: Int, floor: Int, limit: Int = 0,
    picked: Int = week.lastIndex, onPick: ((Int) -> Unit)? = null,
) {
    val pickedBar = MaterialTheme.colorScheme.primary
    val otherBar = pickedBar.copy(alpha = 0.4f)
    val todayLabel = stringResource(R.string.today)
    val locale = LocalConfiguration.current.locales[0]
    val dayName = remember(locale) { DateTimeFormatter.ofPattern("EE", locale) }
    val most = maxOf(week.maxOf { it.second }, floor, limit)
    Row(Modifier.fillMaxWidth()) {
        week.forEachIndexed { index, (day, value) ->
            val isToday = index == week.lastIndex
            val touch = if (onPick == null) Modifier else Modifier
                .clip(RoundedCornerShape(8.dp))
                .selectable(index == picked, role = Role.Tab) { onPick(index) }
            Column(Modifier.weight(1f).then(touch), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${value / unit}", style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                Canvas(Modifier.fillMaxWidth().height(96.dp).padding(horizontal = 6.dp, vertical = 4.dp)) {
                    val tall = (size.height * value / most).coerceAtLeast(2.dp.toPx())
                    drawRoundRect(if (index == picked) pickedBar else otherBar, Offset(0f, size.height - tall), Size(size.width, tall), CornerRadius(4.dp.toPx()))
                    if (limit > 0) {
                        // One dash per day, reaching past the bar, so the seven read as one dashed line.
                        val y = size.height * (1 - limit / most.toFloat())
                        drawLine(LimitLine, Offset(-3.dp.toPx(), y), Offset(size.width + 3.dp.toPx(), y), 2.dp.toPx())
                    }
                }
                Text(if (isToday) todayLabel else dayName.format(day), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
