package com.ouroboros.app

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import notifai.Label

@Composable
fun GameSection(today: LocalDate, modifier: Modifier, running: () -> Boolean) {
    val context = LocalContext.current
    val best by remember(today) { bestScore(context, today.toString()) }.collectAsStateWithLifecycle(0)
    val play = { context.startActivity(Intent(context, GameActivity::class.java)) }
    Column(
        modifier
            .background(GameNight, RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.game_title), style = MaterialTheme.typography.headlineSmall, color = Cream)
                Text(stringResource(R.string.game_instruction), color = Cream)
                Text(stringResource(R.string.game_best, best), color = Sunny, fontWeight = FontWeight.SemiBold)
                SnakeLoop("ball", Modifier.fillMaxWidth().height(100.dp), running = running)
            }
            // A picture of the board. It looks playable, so a touch starts the game too.
            Column(
                Modifier
                    .width(144.dp)
                    .clickable(interactionSource = null, indication = null, onClickLabel = stringResource(R.string.game_play), role = Role.Button, onClick = play),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(3) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(3) { column -> Box(Modifier.weight(1f).gameDot(row == 1 && column == 2)) }
                    }
                }
            }
        }
        BouncyButton(stringResource(R.string.game_play), play)
    }
}

@Composable
private fun CountTile(count: Int, label: Int, color: Color, modifier: Modifier) {
    Column(modifier.background(color, RoundedCornerShape(24.dp)).padding(horizontal = 16.dp, vertical = 12.dp).semantics(mergeDescendants = true) {}) {
        Text("$count", style = MaterialTheme.typography.headlineMedium, fontSize = 36.sp)
        Text(stringResource(label), fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun NotificationSection(today: LocalDate) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var access by remember { mutableStateOf(isNotificationAccessOn(context)) }
    LifecycleResumeEffect(Unit) {
        access = isNotificationAccessOn(context)
        onPauseOrDispose {}
    }
    val counts by remember(today) { notificationCounts(context, today.toString()) }
        .collectAsStateWithLifecycle(emptyMap())
    val hide by remember { hidePlay(context) }.collectAsStateWithLifecycle(false)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.notif_title), style = MaterialTheme.typography.titleMedium)
        if (access) {
            Text(stringResource(R.string.today), style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CountTile(counts[Label.WORK] ?: 0, R.string.notif_work, Color(0xFFFFDFA8), Modifier.weight(1f).fillMaxHeight())
                CountTile(counts[Label.FUN] ?: 0, R.string.notif_play, Color(0xFFFFCFDC), Modifier.weight(1f).fillMaxHeight())
                CountTile(counts[Label.UNSURE] ?: 0, R.string.notif_unsure, Sand, Modifier.weight(1f).fillMaxHeight())
            }
            SwitchRow(stringResource(R.string.hide_play), hide) { scope.launch { setHidePlay(context, it) } }
            Text(stringResource(R.string.hide_play_note), style = MaterialTheme.typography.bodySmall, color = Muted)
        } else {
            var more by rememberSaveable { mutableStateOf(false) }
            Text(stringResource(R.string.notif_explain), style = MaterialTheme.typography.bodyMedium)
            if (more) Text(stringResource(R.string.notif_explain_more), style = MaterialTheme.typography.bodyMedium)
            // Not a TextButton: its padding would push the word out of line with the text above.
            Text(
                stringResource(if (more) R.string.show_less else R.string.show_more),
                Modifier.clickable(role = Role.Button) { more = !more }.padding(top = 14.dp, end = 24.dp, bottom = 14.dp),
                style = MaterialTheme.typography.labelLarge,
                textDecoration = TextDecoration.Underline,
            )
            SecondaryButton(stringResource(R.string.notif_allow)) {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }
    }
}
