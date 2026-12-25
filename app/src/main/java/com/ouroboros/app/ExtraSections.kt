package com.ouroboros.app

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The plan's "if there is time" features: focus game, work notifications and CSV export. */
@Composable
fun ExtraSections(today: LocalDate) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val best by remember(today) { bestScore(context, today.toString()) }.collectAsStateWithLifecycle(0)
    Section {
        Text(stringResource(R.string.game_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.game_best, best))
        Button(onClick = { context.startActivity(Intent(context, GameActivity::class.java)) }, Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.game_play))
        }
    }

    var access by remember { mutableStateOf(isNotificationAccessOn(context)) }
    LifecycleResumeEffect(Unit) {
        access = isNotificationAccessOn(context)
        onPauseOrDispose {}
    }
    val counts by remember(today) { notificationCounts(context, today.toString()) }
        .collectAsStateWithLifecycle(0 to 0)
    // Loaded once, so saving while typing does not move the cursor.
    var keywords by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { keywords = workKeywords(context).first() }
    val snooze by remember { snooze(context) }.collectAsStateWithLifecycle(Snooze())
    fun save(value: Snooze) {
        scope.launch { setSnooze(context, value) }
    }
    Section {
        Text(stringResource(R.string.notif_title), style = MaterialTheme.typography.titleMedium)
        if (access) {
            Text(stringResource(R.string.notif_counts, counts.first, counts.second))
            Row(
                Modifier
                    .fillMaxWidth()
                    .toggleable(value = snooze.on, role = Role.Switch) { save(snooze.copy(on = it)) }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.snooze_play), Modifier.weight(1f))
                Switch(checked = snooze.on, onCheckedChange = null)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SNOOZE_CHOICES.forEach { minutes ->
                    FilterChip(
                        selected = snooze.minutes == minutes,
                        onClick = { save(snooze.copy(minutes = minutes)) },
                        label = {
                            val id = if (minutes == 1) R.string.snooze_demo else R.string.minutes_short
                            Text(stringResource(id, minutes))
                        },
                    )
                }
            }
            Text(stringResource(R.string.snooze_note), style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(
                value = keywords.orEmpty(),
                onValueChange = {
                    keywords = it
                    scope.launch { setWorkKeywords(context, it) }
                },
                label = { Text(stringResource(R.string.notif_keywords)) },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Text(stringResource(R.string.notif_explain), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(
                onClick = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.notif_allow)) }
        }
    }

    // The system file picker: the user chooses where it goes, so no storage permission.
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch {
            val csv = toCsv(ScrollDatabase.get(context).dao().since("").first())
            withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray()) }
            }
        }
    }
    OutlinedButton(onClick = { export.launch("ouroboros-$today.csv") }, Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.export_csv))
    }
}
