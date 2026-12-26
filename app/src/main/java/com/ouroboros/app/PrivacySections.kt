package com.ouroboros.app

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.io.IOException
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

    var open by rememberSaveable { mutableStateOf(false) }
    SettingRow(R.drawable.ic_share, Color(0xFFCDEFE2), stringResource(R.string.share_title)) { open = !open }
    if (open) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pick(R.string.share_minutes, shareMinutes) { shareMinutes = it }
            Pick(R.string.share_apps, shareApps && apps.isNotEmpty(), apps.isNotEmpty()) { shareApps = it }
            Pick(R.string.share_focus, shareFocus) { shareFocus = it }
            Pick(R.string.share_change, shareChange && change != null, change != null) { shareChange = it }
        }
        if (change == null) Text(stringResource(R.string.share_no_change), style = MaterialTheme.typography.bodySmall)
        Text(
            if (lines.isEmpty()) stringResource(R.string.share_nothing) else lines.joinToString("\n"),
            style = MaterialTheme.typography.bodyMedium,
        )
        if (lines.isNotEmpty()) BouncyButton(stringResource(R.string.share_button)) {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, lines.joinToString("\n") + "\n— Ouroboros")
            context.startActivity(Intent.createChooser(send, null))
        }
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
            // The chosen place may be full, or a cloud folder that is offline.
            val saved = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray()) } != null
                } catch (_: IOException) {
                    false
                }
            }
            Toast.makeText(context, if (saved) R.string.export_done else R.string.export_failed, Toast.LENGTH_SHORT).show()
        }
    }
    SettingRow(R.drawable.ic_export, Color(0xFFD9E6FB), stringResource(R.string.export_csv)) { export.launch("ouroboros-$today.csv") }
}

@Composable
private fun Pick(label: Int, picked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) =
    FilterChip(picked, onClick = { onChange(!picked) }, label = { Text(stringResource(label)) }, enabled = enabled, colors = chipColors(), border = null)

/** Erases the history this app recorded, after asking. Settings and permissions stay. */
@Composable
fun DeleteDataButton() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var asking by remember { mutableStateOf(false) }

    SettingRow(R.drawable.ic_delete, Color(0xFFFFD9DC), stringResource(R.string.delete_data), MaterialTheme.colorScheme.error) { asking = true }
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
