package com.ouroboros.app

import android.app.Activity
import android.app.LocaleManager
import android.content.Intent
import android.os.Build
import android.os.LocaleList
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val THRESHOLD_CHOICES = listOf(30, 60, 90, 120)

private class Tab(val label: Int, val icon: Int, val picked: Int)

private val TABS = listOf(
    Tab(R.string.tab_home, R.drawable.ic_home, R.drawable.ic_home_on),
    Tab(R.string.tab_focus, R.drawable.ic_focus, R.drawable.ic_focus_on),
    Tab(R.string.tab_settings, R.drawable.ic_settings, R.drawable.ic_settings_on),
)

/** What the white sheet under the scene shows on the first screen: status, button and the seven days. */
private val SHEET_PEEK = 164.dp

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

    val demo = threshold == DEMO_THRESHOLD_MINUTES
    val week = lastSevenDays(rows, today).let { if (demo) withSampleDays(it) else it }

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
    var gamePx by remember { mutableIntStateOf(Int.MAX_VALUE) }
    // Snakes stop while the tabs slide.
    fun still(tab: Int) = pager.currentPage == tab && !pager.isScrollInProgress

    Scaffold(
        bottomBar = {
            ShortNavigationBar(
                Modifier.drawBehind { drawLine(Edge, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) },
                containerColor = Color.Transparent,
            ) {
                TABS.forEachIndexed { index, tab ->
                    val picked = pager.targetPage == index
                    ShortNavigationBarItem(
                        selected = picked,
                        onClick = { open(index) },
                        icon = { Icon(painterResource(if (picked) tab.picked else tab.icon), contentDescription = null) },
                        label = { Text(stringResource(tab.label), fontWeight = if (picked) FontWeight.SemiBold else null) },
                        colors = ShortNavigationBarItemDefaults.colors(
                            selectedIconColor = Ink,
                            selectedTextColorTopIconPosition = Ink,
                            selectedIndicatorColor = Color.Transparent,
                            unselectedIconColor = Ink,
                            unselectedTextColor = Muted,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        val layout = LocalLayoutDirection.current
        // No top padding: the sky goes behind the status bar.
        val sides = Modifier.padding(
            start = padding.calculateStartPadding(layout),
            end = padding.calculateEndPadding(layout),
            bottom = padding.calculateBottomPadding(),
        )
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
                val text by animateColorAsState(Scenes[dayLevel].text, tween(500), label = "text")
                val percent = seconds * 100L / thresholdSeconds(dayLimit)
                val locale = LocalConfiguration.current.locales[0]
                val date = remember(day, locale) { DateTimeFormatter.ofPattern("EEEE d MMMM", locale).format(day) }
                fun pick(index: Int) {
                    selected = index
                    preview = null
                    scope.launch { homeScroll.animateScrollTo(0) }
                }

                // The night sky needs light status bar icons, until the sheet has scrolled under them.
                val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                val statusBarPx = with(LocalDensity.current) { statusBar.roundToPx() }
                var skyPx by remember { mutableIntStateOf(Int.MAX_VALUE) }
                val underSky by remember(statusBarPx) { derivedStateOf { homeScroll.value < skyPx - statusBarPx } }
                // The game's purple on Focus needs them too.
                val underGame by remember(statusBarPx) { derivedStateOf { focusScroll.value < gamePx - statusBarPx } }
                StatusBarIcons(
                    dark = when (pager.currentPage) {
                        0 -> !underSky || dayLevel != Scenes.lastIndex
                        1 -> !underGame
                        else -> true
                    },
                )

                BoxWithConstraints(Modifier.fillMaxSize().then(sides)) {
                    val sky = (maxHeight - SHEET_PEEK).coerceAtLeast(360.dp)
                    val roomy = sky > 520.dp
                    val number = if (roomy) 112.dp else 76.dp
                    // What is left after the text at normal font size.
                    val snakeHeight = (sky - statusBar - number - 142.dp).coerceIn(130.dp, 340.dp)
                    val sun = if (roomy) 250.dp else 180.dp
                    // Never behind the text: on the night sky both are pale.
                    val sunY = maxOf(if (roomy) 0.62f else 0.66f, (statusBar + number + 112.dp + sun / 2) / sky)
                    Column(Modifier.fillMaxSize().verticalScroll(homeScroll)) {
                        Box(
                            Modifier.fillMaxWidth().heightIn(min = sky).onSizeChanged { skyPx = it.height },
                            propagateMinConstraints = true,
                        ) {
                            Scene(dayLevel, Modifier.matchParentSize(), sun = sun, sunY = sunY)
                            Column(
                                Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(bottom = 36.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, fontSize = 20.sp, color = text)
                                    LanguageSwitch(text, if (dayLevel == Scenes.lastIndex) Ink else Cream)
                                }
                                Text(
                                    when {
                                        preview != null -> stringResource(R.string.preview_hint)
                                        else -> stringResource(
                                            R.string.day_and_level,
                                            when {
                                                day == today -> stringResource(R.string.today_date, date)
                                                demo -> stringResource(R.string.sample_data)
                                                else -> date
                                            },
                                            dayLevel,
                                        )
                                    },
                                    Modifier.padding(horizontal = 16.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = text,
                                    textAlign = TextAlign.Center,
                                )
                                val inSeconds = preview != null && thresholdSeconds(dayLimit) < 60
                                RollingMinutes(
                                    when {
                                        inSeconds -> seconds
                                        preview != null -> (seconds + 59) / 60
                                        else -> seconds / 60
                                    },
                                    number, text,
                                )
                                Text(
                                    when {
                                        inSeconds -> stringResource(R.string.preview_seconds)
                                        preview != null -> stringResource(R.string.preview_minutes)
                                        percent >= 100 -> stringResource(R.string.over_limit)
                                        else -> stringResource(R.string.percent_of_limit, percent)
                                    },
                                    Modifier.padding(horizontal = 16.dp),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = text,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.weight(1f))
                                // Edge to edge: the lying snakes are limited by width, not height.
                                LivingSnake(
                                    preview?.let { "$it" } ?: snakePose(dayLevel, day),
                                    dayLevel,
                                    Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(snakeHeight),
                                    onTap = preview?.let { { preview = (it + 1) % Scenes.size } },
                                ) { still(0) }
                            }
                        }
                        SheetBelow(dayLevel) {
                            // Half over the edge of the sheet.
                            Text(
                                stringArrayResource(R.array.doom_moods)[dayLevel],
                                Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .offset(y = (-18).dp)
                                    .background(Ink, RoundedCornerShape(20.dp))
                                    .border(3.dp, Sheet, RoundedCornerShape(20.dp))
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.titleSmall,
                                color = Cream,
                                textAlign = TextAlign.Center,
                            )
                            Column(
                                Modifier.offset(y = (-8).dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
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
                                DayCircles(week, selected, { doomLevel(week[it].second, limitForDay(threshold, week[it].first == today)) }, ::pick)
                                if (demo) Text(
                                    stringResource(R.string.sample_days),
                                    Modifier.fillMaxWidth(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Muted,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(4.dp))
                                Section {
                                    Text(stringResource(R.string.level_title), style = MaterialTheme.typography.titleMedium)
                                    LevelStrip(dayLevel, thresholdSeconds(dayLimit)) {
                                        preview = it
                                        scope.launch { homeScroll.animateScrollTo(0) }
                                    }
                                }
                                Section {
                                    val limit = limitForDay(threshold, isToday = false)
                                    Text(stringResource(R.string.week_title), style = MaterialTheme.typography.titleMedium)
                                    WeekChart(
                                        week, unit = 60, floor = 60, limit = thresholdSeconds(limit), picked = selected,
                                        fill = { Scenes[doomLevel(week[it].second, limitForDay(threshold, week[it].first == today))].sky },
                                        onPick = ::pick,
                                    )
                                    Text(
                                        stringResource(R.string.week_summary, dailyAverage(week) / 60, limit),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Muted,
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
                                    color = Muted,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
            1 -> Column(Modifier.fillMaxSize().then(sides).verticalScroll(focusScroll)) {
                GameSection(today, Modifier.onSizeChanged { gamePx = it.height }) { still(1) }
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Section {
                        Text(stringResource(R.string.focus_week_title), style = MaterialTheme.typography.titleMedium)
                        if (scores.isNotEmpty()) WeekChart(
                            scores, unit = 1, floor = 10,
                            fill = { if (it == scores.lastIndex) Rainbow else SolidColor(Color(0xFFBFE3F4)) },
                        )
                    }
                    NotificationSection(today)
                }
            }
            else -> Column(
                Modifier.fillMaxSize().background(Color(0xFFFFF6E6)).padding(padding).verticalScroll(settingsScroll).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(stringResource(R.string.tab_settings), style = MaterialTheme.typography.headlineSmall)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Section {
                    Text(stringResource(R.string.language), style = MaterialTheme.typography.titleMedium)
                    val current = LocalConfiguration.current.locales[0].language
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("th" to "ไทย", "en" to "English").forEach { (tag, name) ->
                            val on = if (tag == "th") current == "th" else current != "th"
                            Text(
                                name,
                                Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(if (on) Ink else Sand)
                                    .selectable(on, role = Role.RadioButton) { context.useLanguage(tag) }
                                    .padding(12.dp),
                                color = if (on) Cream else Ink,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
                Section {
                    Text(stringResource(R.string.threshold_title), style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.alpha(if (demo) 0.5f else 1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        THRESHOLD_CHOICES.forEach { minutes ->
                            val on = threshold == minutes
                            Column(
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(if (on) Ink else Sand)
                                    .selectable(on, enabled = !demo, role = Role.RadioButton) { save(minutes) }
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text("$minutes", style = MaterialTheme.typography.titleLarge, fontSize = 20.sp, color = if (on) Sunny else Ink)
                                Text(stringResource(R.string.minutes_unit), style = MaterialTheme.typography.bodySmall, color = if (on) Cream else Muted)
                            }
                        }
                    }
                    SwitchRow(
                        stringResource(R.string.demo_mode), demo, stringResource(R.string.demo_mode_hint),
                    ) { save(if (it) DEMO_THRESHOLD_MINUTES else DEFAULT_THRESHOLD_MINUTES) }
                }
                Section { SkinPicker() }
                Section {
                    ShareSection(rows, scores, today)
                    ExportButton(today)
                    DeleteDataButton()
                }
                Section(color = Ink) {
                    Text(stringResource(R.string.permission_local), style = MaterialTheme.typography.titleMedium, color = Cream)
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.shortcut_hint),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD9CDEB),
                        )
                        SnakeLoop("droop", Modifier.size(112.dp, 80.dp)) { still(2) }
                    }
                }
            }
        } }
    }
}

/** The colours of the snake that pops up over other apps: one for each app, or always the same. */
@Composable
private fun SkinPicker() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picked by remember { snakeSkin(context) }.collectAsStateWithLifecycle(null)
    Text(stringResource(R.string.skin_title), style = MaterialTheme.typography.titleMedium)
    Row(Modifier.fillMaxWidth()) {
        (listOf(null) + Skin.entries).forEach { skin ->
            val on = skin == picked
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .selectable(on, role = Role.RadioButton) { scope.launch { setSnakeSkin(context, skin) } }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .border(if (on) 3.dp else 1.dp, if (on) Ink else Sand, CircleShape)
                        .padding(5.dp)
                        // By app: a slice of each snake.
                        .background(
                            if (skin != null) Brush.linearGradient(skin.rim.map { Color(it) })
                            else Brush.sweepGradient(Skin.entries.map { Color(it.rim[1]) }),
                            CircleShape,
                        ),
                )
                Text(
                    stringResource(
                        when (skin) {
                            null -> R.string.skin_by_app
                            Skin.RAINBOW -> R.string.skin_rainbow
                            Skin.FACEBOOK -> R.string.skin_blue
                            Skin.TIKTOK -> R.string.skin_teal
                            Skin.X -> R.string.skin_mono
                            Skin.REDDIT -> R.string.skin_orange
                        },
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (on) Ink else Muted,
                    softWrap = false,
                    overflow = TextOverflow.Visible,
                )
            }
        }
    }
    Text(stringResource(R.string.skin_hint), style = MaterialTheme.typography.bodySmall, color = Muted)
}

/** The app's own language, from Android 13 on; older phones follow the system. */
private fun android.content.Context.useLanguage(tag: String) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(tag)
    }
}

/** The small switch in the sky. Hidden where the app cannot change its own language. */
@Composable
private fun LanguageSwitch(color: Color, onColor: Color) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val thai = LocalConfiguration.current.locales[0].language == "th"
    Row(Modifier.background(color.copy(alpha = 0.1f), CircleShape).padding(3.dp)) {
        listOf("th" to "ไทย", "en" to "EN").forEach { (tag, name) ->
            val on = thai == (tag == "th")
            Text(
                name,
                Modifier
                    .clip(CircleShape)
                    .background(if (on) color else Color.Transparent)
                    .selectable(on, role = Role.RadioButton) { context.useLanguage(tag) }
                    .padding(horizontal = 10.dp, vertical = 3.dp),
                style = MaterialTheme.typography.labelLarge,
                color = if (on) onColor else color,
            )
        }
    }
}

@Composable
private fun RollingMinutes(minutes: Int, size: Dp, color: Color) {
    val shown by animateIntAsState(minutes, tween(600), label = "minutes")
    BigNumber(shown, size, color)
}

/** Does not follow the font size setting: it is already as big as the screen allows. */
@Composable
fun BigNumber(number: Int, size: Dp, color: Color) = Text(
    "$number",
    // Mitr keeps room for Thai vowels above and below, which digits do not need.
    Modifier.height(size).wrapContentHeight(unbounded = true),
    fontFamily = Mitr,
    fontWeight = FontWeight.SemiBold,
    fontSize = with(LocalDensity.current) { size.toSp() },
    color = color,
)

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

/** The cream sheet with round shoulders, standing on the front hill of [level]. */
@Composable
fun SheetBelow(level: Int, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val hill by animateColorAsState(Scenes[level].front, tween(500), label = "hill")
    Column(
        modifier
            .fillMaxWidth()
            .drawBehind { drawRect(hill, size = size.copy(height = 28.dp.toPx())) }
            .background(Sheet, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        content = content,
    )
}

/** The pink main button. Sinks onto its darker edge under the finger. */
@Composable
fun BouncyButton(text: String, onClick: () -> Unit) {
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val sink by animateDpAsState(if (pressed) 4.dp else 0.dp, spring(0.45f, Spring.StiffnessMediumLow), label = "press")
    val shape = RoundedCornerShape(28.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .background(PinkDeep, shape)
            .clickable(touches, indication = null, role = Role.Button, onClick = onClick)
            .padding(bottom = 5.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).offset { IntOffset(0, sink.roundToPx()) }.background(Pink, shape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text,
                Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                style = MaterialTheme.typography.titleMedium,
                fontSize = 18.sp,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit) = Text(
    text,
    Modifier
        .fillMaxWidth()
        .clip(CircleShape)
        .background(Sand)
        .clickable(role = Role.Button, onClick = onClick)
        .heightIn(min = 52.dp)
        .padding(horizontal = 16.dp, vertical = 14.dp),
    style = MaterialTheme.typography.titleMedium,
    textAlign = TextAlign.Center,
)

/** A line in the settings list: round icon, words, arrow. */
@Composable
fun SettingRow(icon: Int, circle: Color, text: String, color: Color = Ink, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    Box(Modifier.size(36.dp).background(circle, CircleShape), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(20.dp), tint = color)
    }
    Text(text, Modifier.weight(1f), color = color, fontWeight = FontWeight.SemiBold)
    Icon(painterResource(R.drawable.ic_chevron), contentDescription = null, Modifier.size(20.dp), tint = Muted)
}

@Composable
fun SwitchRow(text: String, on: Boolean, hint: String? = null, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(value = on, role = Role.Switch, onValueChange = onChange).padding(vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    Column(Modifier.weight(1f)) {
        Text(text, fontWeight = FontWeight.SemiBold)
        if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = Muted)
    }
    Switch(
        checked = on,
        onCheckedChange = null,
        // Any icon, even an invisible one, keeps the knob large when off, as in the design.
        thumbContent = { Spacer(Modifier.size(1.dp)) },
        colors = SwitchDefaults.colors(
            checkedTrackColor = Pink,
            checkedThumbColor = Color.White,
            uncheckedTrackColor = Color(0xFFD9CFE5),
            uncheckedThumbColor = Color.White,
            uncheckedBorderColor = Color.Transparent,
        ),
    )
}

@Composable
fun chipColors() = FilterChipDefaults.filterChipColors(containerColor = Sand, labelColor = Ink)

@Composable
fun Section(color: Color = Color.White, content: @Composable ColumnScope.() -> Unit) = Card(
    Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(24.dp),
    colors = CardDefaults.cardColors(containerColor = color),
    border = BorderStroke(1.dp, Edge).takeIf { color == Color.White },
) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
private fun dayNames(): DateTimeFormatter {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { DateTimeFormatter.ofPattern("EE", locale) }
}

/** The last seven days in the colours of their skies. The one shown has a ring; a touch picks another. */
@Composable
private fun DayCircles(week: List<Pair<LocalDate, Int>>, picked: Int, level: (Int) -> Int, onPick: (Int) -> Unit) {
    val names = dayNames()
    Row(Modifier.fillMaxWidth()) {
        week.forEachIndexed { index, (day, seconds) ->
            val on = index == picked
            val scene = Scenes[level(index)]
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).selectable(on, role = Role.Tab) { onPick(index) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .background(scene.sky, CircleShape)
                        .then(if (on) Modifier.border(3.5.dp, Rainbow, CircleShape) else Modifier.border(1.5.dp, Color(0xFFE9DFD0), CircleShape)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("${seconds / 60}", style = MaterialTheme.typography.titleSmall, color = scene.text)
                }
                Text(
                    if (index == week.lastIndex) stringResource(R.string.today) else names.format(day),
                    // Room for the tail of the y above the round corners.
                    Modifier.padding(bottom = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (on) Ink else Muted,
                )
            }
        }
    }
}

/** The five snakes with the scrolling time that brings each one out. The one shown has a ring; a touch previews one. */
@Composable
private fun LevelStrip(level: Int, limitSeconds: Int, onPick: (Int) -> Unit) {
    val moods = stringArrayResource(R.array.doom_moods)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Scenes.forEachIndexed { index, scene ->
            val from = levelStart(index, limitSeconds)
            val on = index == level
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(role = Role.Button) { onPick(index) }
                    .semantics { selected = on },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SnakeLoop(
                    "$index",
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .background(scene.sky, CircleShape)
                        .then(if (on) Modifier.border(3.dp, Rainbow, CircleShape) else Modifier)
                        .padding(9.dp),
                    moods[index],
                ) { false }
                Text(
                    if (limitSeconds < 60) stringResource(R.string.from_seconds, from)
                    else stringResource(R.string.from_minutes, (from + 59) / 60),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (on) Ink else Muted,
                )
            }
        }
    }
}

/** With [onPick], a touch picks a day and the one [picked] has a ring. The dashed line is the [limit]. */
@Composable
private fun WeekChart(
    week: List<Pair<LocalDate, Int>>, unit: Int, floor: Int, fill: (Int) -> Brush, limit: Int = 0,
    picked: Int = week.lastIndex, onPick: ((Int) -> Unit)? = null,
) {
    val names = dayNames()
    val most = maxOf(week.maxOf { it.second }, floor, limit)
    val tallest = 100.dp
    Row(Modifier.fillMaxWidth()) {
        week.forEachIndexed { index, (day, value) ->
            val on = index == picked
            val touch = if (onPick == null) Modifier else Modifier
                .clip(RoundedCornerShape(8.dp))
                .selectable(on, role = Role.Tab) { onPick(index) }
            Column(Modifier.weight(1f).then(touch), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(
                    Modifier.fillMaxWidth().heightIn(min = tallest + 24.dp).drawBehind {
                        if (limit > 0) {
                            // Four dashes a day with half gaps at the sides, so the seven days read as one line.
                            val y = size.height - tallest.toPx() * limit / most
                            val step = size.width / 4
                            repeat(4) { drawLine(Muted, Offset(step * (it + 0.2f), y), Offset(step * (it + 0.8f), y), 1.dp.toPx()) }
                        }
                    },
                    verticalArrangement = Arrangement.Bottom,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // The colour of the card, so that the dashed line does not cross the number out.
                    // The score chart has no limit: nothing there means no game was played that day.
                    Text(if (value == 0 && limit == 0) "–" else "${value / unit}", Modifier.background(Color.White).padding(horizontal = 3.dp), style = MaterialTheme.typography.titleSmall)
                    val shape = RoundedCornerShape(10.dp)
                    Box(
                        Modifier
                            .width(27.dp)
                            .height((tallest * (value / most.toFloat())).coerceAtLeast(4.dp))
                            .background(fill(index), shape)
                            .then(if (on && onPick != null) Modifier.border(3.dp, Rainbow, shape) else Modifier),
                    )
                }
                Text(
                    if (index == week.lastIndex) stringResource(R.string.today) else names.format(day),
                    Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    softWrap = false,
                    overflow = TextOverflow.Visible,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (on) Ink else Muted,
                )
            }
        }
    }
}
