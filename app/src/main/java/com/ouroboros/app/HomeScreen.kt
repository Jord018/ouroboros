package com.ouroboros.app

import android.app.Activity
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.sin
import kotlinx.coroutines.launch

private val THRESHOLD_CHOICES = listOf(30, 60, 90, 120)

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
    val todaySeconds = week.last().second
    val level = doomLevel(todaySeconds, threshold)

    val demo = threshold == DEMO_THRESHOLD_MINUTES

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Section {
            Text(stringResource(R.string.doom_level, level), style = MaterialTheme.typography.titleMedium)
            Snake(level)
            Text(
                stringResource(R.string.today_minutes, todaySeconds / 60),
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(stringArrayResource(R.array.doom_moods)[level], style = MaterialTheme.typography.bodyLarge)
        }
        Section {
            Text(stringResource(R.string.week_title), style = MaterialTheme.typography.titleMedium)
            WeekChart(week, unit = 60, floor = 60)
            Text(stringResource(R.string.focus_week_title), style = MaterialTheme.typography.titleMedium)
            if (scores.isNotEmpty()) WeekChart(scores, unit = 1, floor = 10)
        }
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
        ExtraSections(today)
        ShareSection(rows, scores, today)
        DeleteDataButton()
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
            stringResource(R.string.shortcut_hint),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Text(
            stringResource(R.string.ready_body),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

@Composable
fun Section(content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

/** Long and bright when fresh, short, grey, flat and sleepy when worn out. */
@Composable
fun Snake(level: Int) {
    val description = stringResource(R.string.snake_description, level)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(140.dp)
            .semantics { contentDescription = description },
    ) {
        val segments = 36 - 6 * level
        val radius = 16.dp.toPx()
        val step = (size.width - 3 * radius) / 36
        val start = (size.width - step * segments) / 2
        val body = lerp(Color(0xFF4CAF50), Color(0xFF8D9A7A), level / 4f)
        fun spot(i: Int) = Offset(
            start + step * i,
            size.height / 2 + sin(i * 0.45f) * radius * (2f - 0.45f * level),
        )
        for (i in 0..segments) {
            drawCircle(body, radius * (0.4f + 0.6f * i / segments), spot(i), alpha = if (i % 2 == 0) 1f else 0.8f)
        }
        val head = spot(segments)
        drawCircle(body, radius * 1.3f, head)
        val eye = head + Offset(radius * 0.3f, -radius * 0.4f)
        if (level >= 3) {
            drawLine(Color.Black, eye - Offset(radius * 0.35f, 0f), eye + Offset(radius * 0.35f, 0f), 3.dp.toPx())
        } else {
            drawCircle(Color.Black, radius * 0.25f, eye)
        }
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
