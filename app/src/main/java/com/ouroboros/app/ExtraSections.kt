package com.ouroboros.app

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import notifai.Label

@Composable
fun GameSection(today: LocalDate, running: () -> Boolean) {
    val context = LocalContext.current
    val best by remember(today) { bestScore(context, today.toString()) }.collectAsStateWithLifecycle(0)
    Section(color = LevelBackground[1]) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SnakeLoop("ball", Modifier.size(140.dp, 113.dp), running = running)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.game_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.game_best, best))
            }
        }
        BouncyButton(stringResource(R.string.game_play)) {
            context.startActivity(Intent(context, GameActivity::class.java))
        }
    }
}

@Composable
private fun CountTile(count: Int, label: Int, color: Color, modifier: Modifier) {
    Column(modifier.background(color, RoundedCornerShape(16.dp)).padding(12.dp).semantics(mergeDescendants = true) {}) {
        Text("$count", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text(stringResource(label), style = MaterialTheme.typography.bodyMedium)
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
    val hide by remember { hideReels(context) }.collectAsStateWithLifecycle(false)
    Section {
        Text(stringResource(R.string.notif_title), style = MaterialTheme.typography.titleMedium)
        if (access) {
            Text(stringResource(R.string.today), style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CountTile(counts[Label.WORK] ?: 0, R.string.notif_work, LevelFill[1], Modifier.weight(1f))
                CountTile(counts[Label.FUN] ?: 0, R.string.notif_play, LevelFill[0], Modifier.weight(1f))
                CountTile(counts[Label.UNSURE] ?: 0, R.string.notif_unsure, LevelFill[4], Modifier.weight(1f))
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .toggleable(value = hide, role = Role.Switch) { scope.launch { setHideReels(context, it) } }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.hide_reels), Modifier.weight(1f))
                Switch(checked = hide, onCheckedChange = null)
            }
            Text(stringResource(R.string.hide_reels_note), style = MaterialTheme.typography.bodySmall)
        } else {
            Text(stringResource(R.string.notif_explain), style = MaterialTheme.typography.bodyMedium)
            SecondaryButton(stringResource(R.string.notif_allow)) {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }
    }
}
