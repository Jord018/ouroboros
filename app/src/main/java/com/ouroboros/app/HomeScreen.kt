package com.ouroboros.app

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val THRESHOLD_CHOICES = listOf(30, 60, 90, 120)
private val SNAKES = listOf(
    R.drawable.snake_0, R.drawable.snake_1, R.drawable.snake_2, R.drawable.snake_3, R.drawable.snake_4,
)
private val TABS = listOf(
    R.string.tab_home to R.drawable.ic_home,
    R.string.tab_focus to R.drawable.ic_focus,
    R.string.tab_settings to R.drawable.ic_settings,
)

@Composable
fun HomeScreen() {
    val context = LocalContext.current
    val resources = LocalResources.current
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
    val todaySeconds = week.last().second
    val level = doomLevel(todaySeconds, threshold)

    val demo = threshold == DEMO_THRESHOLD_MINUTES

    val pager = rememberPagerState { TABS.size }
    fun open(tab: Int) {
        scope.launch { pager.animateScrollToPage(tab) }
    }
    BackHandler(enabled = pager.targetPage != 0) { open(0) }
    // Decoded off the main thread, all at once, so changing day never drops a frame.
    val snakes by produceState(emptyList<ImageBitmap>()) {
        value = withContext(Dispatchers.Default) { SNAKES.map { ImageBitmap.imageResource(resources, it) } }
    }
    // Index into week; back to today (the last) when the day changes.
    var selected by rememberSaveable(today) { mutableIntStateOf(6) }
    val homeScroll = rememberScrollState()
    val focusScroll = rememberScrollState()
    val settingsScroll = rememberScrollState()
    // Nothing moves by itself while a finger does the moving, so scrolling gets the whole frame.
    val clock = rememberClock { pager.currentPage == 0 && !pager.isScrollInProgress && !homeScroll.isScrollInProgress }

    Scaffold(
        bottomBar = {
            NavigationBar {
                TABS.forEachIndexed { index, (label, icon) ->
                    NavigationBarItem(
                        selected = pager.targetPage == index,
                        onClick = { open(index) },
                        icon = { Icon(painterResource(icon), contentDescription = null) },
                        label = { Text(stringResource(label)) },
                        // Light grey indicator, so the selected icon stays dark.
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Ink,
                            selectedTextColor = Ink,
                            indicatorColor = Color(0xFFE4E4E8),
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
                val (day, seconds) = week[selected]
                val dayLevel = doomLevel(seconds, threshold)
                val background by animateColorAsState(LevelBackground[dayLevel], tween(500), label = "background")
                val fill by animateColorAsState(LevelFill[dayLevel], tween(500), label = "fill colour")
                val fraction by animateFloatAsState(fillFraction(seconds, threshold), tween(700), label = "fill")
                val percent = seconds * 100L / (threshold * 60L)
                val locale = LocalConfiguration.current.locales[0]
                val date = remember(day, locale) { DateTimeFormatter.ofPattern("EEEE d MMMM", locale).format(day) }
                val dayName = remember(locale) { DateTimeFormatter.ofPattern("EE", locale) }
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
                    // What is left after the text, button and days at normal font size.
                    val snakeHeight = (heroHeight - 350.dp).coerceIn(170.dp, 340.dp)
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
                                Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    if (day == today) stringResource(R.string.today_date, date) else date,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Ink,
                                )
                                RollingMinutes(seconds / 60)
                                Text(
                                    if (percent >= 100) stringResource(R.string.over_limit)
                                    else stringResource(R.string.percent_of_limit, percent),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Ink,
                                )
                                Text(
                                    stringArrayResource(R.array.doom_moods)[dayLevel],
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Ink,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.weight(1f))
                                LivingSnake(snakes, dayLevel, clock, Modifier.fillMaxWidth().height(snakeHeight))
                                Spacer(Modifier.weight(1f))
                                BouncyButton(stringResource(R.string.take_break)) {
                                    context.startActivity(Intent(context, GameActivity::class.java))
                                }
                                Row(Modifier.fillMaxWidth().selectableGroup()) {
                                    week.forEachIndexed { index, (weekDay, value) ->
                                        Column(
                                            Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .selectable(index == selected, role = Role.Tab) { selected = index },
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            Box(
                                                Modifier
                                                    .size(40.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White)
                                                    .border(2.dp, if (index == selected) Ink else Color.White, CircleShape),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Box(
                                                    Modifier
                                                        .align(Alignment.BottomCenter)
                                                        .fillMaxWidth()
                                                        .fillMaxHeight(fillFraction(value, threshold))
                                                        .background(LevelFill[doomLevel(value, threshold)]),
                                                )
                                                Text("${value / 60}", style = MaterialTheme.typography.labelMedium, color = Ink)
                                            }
                                            Text(dayName.format(weekDay), style = MaterialTheme.typography.labelSmall, color = Ink)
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
                                Text(stringResource(R.string.doom_level, level), style = MaterialTheme.typography.titleMedium)
                                Text(stringResource(R.string.week_title), style = MaterialTheme.typography.titleMedium)
                                WeekChart(week, unit = 60, floor = 60)
                            }
                            OutlinedButton(
                                onClick = {
                                    ScrollWatcherService.pause()
                                    Toast.makeText(context, R.string.paused_toast, Toast.LENGTH_LONG).show()
                                    // Leaving also means the next launch re-checks and shows how to turn it back on.
                                    (context as? Activity)?.finishAndRemoveTask()
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(stringResource(R.string.pause_banking)) }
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
                GameSection(today)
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
                    // FlowRow: large system fonts wrap the chips instead of clipping them.
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        THRESHOLD_CHOICES.forEach { minutes ->
                            FilterChip(
                                selected = threshold == minutes,
                                enabled = !demo,
                                onClick = { save(minutes) },
                                label = { Text(stringResource(R.string.minutes_short, minutes)) },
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
                        Text(stringResource(R.string.demo_mode), Modifier.weight(1f))
                        Switch(checked = demo, onCheckedChange = null)
                    }
                }
                ShareSection(rows, scores, today)
                ExportButton(today)
                DeleteDataButton()
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SnakePortrait(R.drawable.snake_head_0, LevelFill[0], 72.dp)
                    Text(stringResource(R.string.permission_local), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                }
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

/** Breathes, and springs up in its new pose when the level changes. */
@Composable
private fun LivingSnake(snakes: List<ImageBitmap>, level: Int, clock: State<Float>, modifier: Modifier) {
    val ground = TransformOrigin(0.5f, 1f)
    AnimatedContent(
        targetState = snakes.getOrNull(level) to level,
        modifier = modifier,
        transitionSpec = {
            fadeIn(tween(200)) + scaleIn(spring(0.5f, Spring.StiffnessLow), 0.8f, ground) togetherWith fadeOut(tween(120))
        },
        label = "snake",
    ) { (picture, pose) ->
        if (picture != null) Image(
            picture,
            contentDescription = stringResource(R.string.snake_description, pose),
            modifier = Modifier.fillMaxSize().graphicsLayer {
                val breath = sin(clock.value * 2.4f) * 0.018f
                transformOrigin = ground
                scaleY = 1f + breath
                scaleX = 1f - breath / 2
            },
            contentScale = ContentScale.Fit,
            alignment = Alignment.BottomCenter,
        )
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

/** A snake's head in a round window, which hides where the picture stops at the neck. */
@Composable
fun SnakePortrait(@DrawableRes head: Int, background: Color, size: Dp) {
    Image(
        painterResource(head),
        contentDescription = null,
        modifier = Modifier.size(size).clip(CircleShape).background(background).padding(top = size * 0.08f),
        contentScale = ContentScale.Crop,
        alignment = Alignment.TopCenter,
    )
}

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

@Composable
private fun WeekChart(week: List<Pair<LocalDate, Int>>, unit: Int, floor: Int) {
    val todayBar = MaterialTheme.colorScheme.primary
    val otherBar = todayBar.copy(alpha = 0.4f)
    val todayLabel = stringResource(R.string.today)
    val locale = LocalConfiguration.current.locales[0]
    val dayName = remember(locale) { DateTimeFormatter.ofPattern("EE", locale) }
    val most = maxOf(week.maxOf { it.second }, floor)
    Row(Modifier.fillMaxWidth()) {
        week.forEachIndexed { index, (day, value) ->
            val isToday = index == week.lastIndex
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${value / unit}", style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                Canvas(Modifier.fillMaxWidth().height(96.dp).padding(horizontal = 6.dp, vertical = 4.dp)) {
                    val tall = (size.height * value / most).coerceAtLeast(2.dp.toPx())
                    drawRoundRect(if (isToday) todayBar else otherBar, Offset(0f, size.height - tall), Size(size.width, tall), CornerRadius(4.dp.toPx()))
                }
                Text(if (isToday) todayLabel else dayName.format(day), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
