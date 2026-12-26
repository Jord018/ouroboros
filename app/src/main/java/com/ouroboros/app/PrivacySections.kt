package com.ouroboros.app

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import java.time.LocalDate
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val APP_NAMES = mapOf(
    "com.instagram.android" to "Instagram",
    "com.facebook.katana" to "Facebook",
    "com.twitter.android" to "X",
    "com.reddit.frontpage" to "Reddit",
    // Two packages: worldwide, and parts of Asia.
    "com.zhiliaoapp.musically" to "TikTok",
    "com.ss.android.ugc.trill" to "TikTok",
)

/** Only what the user ticks leaves the app, and they read it first. [rows] cover the last 14 days. */
@Composable
fun ShareSection(rows: List<ScrollMinute>, scores: List<Pair<LocalDate, Int>>, today: LocalDate) {
    val context = LocalContext.current
    val change = weekChange(rows, today)
    val week = lastSevenDays(rows, today)
    val from = week.first().first.toString()

    var shareChange by remember { mutableStateOf(false) }
    var shareMinutes by remember { mutableStateOf(false) }
    var shareApps by remember { mutableStateOf(false) }
    var shareFocus by remember { mutableStateOf(false) }

    val changeLine = change?.let {
        when {
            it < 0 -> stringResource(R.string.share_down, abs(it))
            it > 0 -> stringResource(R.string.share_up, it)
            else -> stringResource(R.string.share_same)
        }
    }
    val minutesLine = stringResource(R.string.share_minutes_line, week.sumOf { it.second } / 60)
    val apps = rows.filter { it.date >= from }.map { APP_NAMES[it.app] ?: it.app }.distinct().sorted()
    val appsLine = stringResource(R.string.share_apps_line, apps.joinToString())
    val focusLine = stringResource(R.string.share_focus_line, scores.maxOfOrNull { it.second } ?: 0)

    val lines = listOfNotNull(
        changeLine.takeIf { shareChange },
        minutesLine.takeIf { shareMinutes },
        appsLine.takeIf { shareApps && apps.isNotEmpty() },
        focusLine.takeIf { shareFocus },
    )

    Section {
        Text(stringResource(R.string.share_title), style = MaterialTheme.typography.titleMedium)
        Tick(R.string.share_change, shareChange && change != null, change != null) { shareChange = it }
        if (change == null) Text(stringResource(R.string.share_no_change), style = MaterialTheme.typography.bodySmall)
        Tick(R.string.share_minutes, shareMinutes) { shareMinutes = it }
        Tick(R.string.share_apps, shareApps && apps.isNotEmpty(), apps.isNotEmpty()) { shareApps = it }
        Tick(R.string.share_focus, shareFocus) { shareFocus = it }
        Text(
            if (lines.isEmpty()) stringResource(R.string.share_nothing) else lines.joinToString("\n"),
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(
            onClick = {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, lines.joinToString("\n") + "\n— Ouroboros")
                context.startActivity(Intent.createChooser(send, null))
            },
            enabled = lines.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.share_button)) }
    }
}

@Composable
fun ExportButton(today: LocalDate) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // The system file picker: the user chooses where it goes, so no storage permission.
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch {
            val csv = toCsv(ScrollDatabase.get(context).dao().since("").first())
            withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray()) }
            }
        }
    }
    SecondaryButton(stringResource(R.string.export_csv)) { export.launch("ouroboros-$today.csv") }
}

@Composable
private fun Tick(label: Int, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChange)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Text(stringResource(label), Modifier.padding(start = 12.dp))
    }
}

/** Erases the history this app recorded, after asking. Settings and permissions stay. */
@Composable
fun DeleteDataButton() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var asking by remember { mutableStateOf(false) }

    SecondaryButton(stringResource(R.string.delete_data), MaterialTheme.colorScheme.error) { asking = true }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.delete_title)) },
            text = { Text(stringResource(R.string.delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    asking = false
                    scope.launch {
                        ScrollWatcherService.forgetUnsaved()
                        ScrollDatabase.get(context).dao().clear()
                        clearHistory(context)
                        Toast.makeText(context, R.string.delete_done, Toast.LENGTH_SHORT).show()
                    }
                }) { Text(stringResource(R.string.delete_confirm), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { asking = false }) { Text(stringResource(R.string.delete_cancel)) }
            },
        )
    }
}
