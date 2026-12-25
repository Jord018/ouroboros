package com.ouroboros.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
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
    val rows by remember(today) { ScrollDatabase.get(context).dao().since(today.minusDays(6).toString()) }
        .collectAsStateWithLifecycle(emptyList())
    val threshold by remember { thresholdMinutes(context) }
        .collectAsStateWithLifecycle(DEFAULT_THRESHOLD_MINUTES)
    fun save(minutes: Int) {
        scope.launch { setThresholdMinutes(context, minutes) }
    }

    val week = lastSevenDays(rows, today)
    val todaySeconds = week.last().second
    val level = doomLevel(todaySeconds, threshold)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.doom_level, level), style = MaterialTheme.typography.headlineMedium)
        Text(stringArrayResource(R.array.doom_moods)[level], style = MaterialTheme.typography.bodyLarge)
        Snake(level)
        Text(stringResource(R.string.today_minutes, todaySeconds / 60), style = MaterialTheme.typography.titleLarge)

        Text(stringResource(R.string.week_title), style = MaterialTheme.typography.titleMedium)
        WeekChart(week)

        Text(stringResource(R.string.threshold_title), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            THRESHOLD_CHOICES.forEach { minutes ->
                FilterChip(
                    selected = threshold == minutes,
                    onClick = { save(minutes) },
                    label = { Text(stringResource(R.string.minutes_short, minutes)) },
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.demo_mode), Modifier.weight(1f))
            Switch(
                checked = threshold == DEMO_THRESHOLD_MINUTES,
                onCheckedChange = { save(if (it) DEMO_THRESHOLD_MINUTES else DEFAULT_THRESHOLD_MINUTES) },
            )
        }
        Text(stringResource(R.string.ready_body), style = MaterialTheme.typography.bodySmall)
    }
}

/** Long and bright when fresh, short, grey, flat and sleepy when worn out. */
@Composable
private fun Snake(level: Int) {
    val description = stringResource(R.string.snake_description, level)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(140.dp)
            .semantics { contentDescription = description },
    ) {
        val segments = 36 - 6 * level
        val radius = 16.dp.toPx()
        val step = (size.width - 2 * radius) / 36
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
private fun WeekChart(week: List<Pair<LocalDate, Int>>) {
    val bar = MaterialTheme.colorScheme.primary
    val dayName = remember { DateTimeFormatter.ofPattern("EE", Locale.forLanguageTag("th")) }
    val most = maxOf(week.maxOf { it.second }, 60)
    Row(Modifier.fillMaxWidth()) {
        week.forEach { (day, seconds) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${seconds / 60}", style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                Canvas(Modifier.fillMaxWidth().height(96.dp).padding(horizontal = 6.dp, vertical = 4.dp)) {
                    val tall = (size.height * seconds / most).coerceAtLeast(2.dp.toPx())
                    drawRoundRect(bar, Offset(0f, size.height - tall), Size(size.width, tall), CornerRadius(4.dp.toPx()))
                }
                Text(dayName.format(day), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
