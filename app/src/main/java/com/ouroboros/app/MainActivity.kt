package com.ouroboros.app

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var watcherEnabled by remember { mutableStateOf(isWatcherEnabled(this)) }
            // The user turns the service on in system Settings, so re-check on every return.
            LifecycleResumeEffect(Unit) {
                watcherEnabled = isWatcherEnabled(this@MainActivity)
                onPauseOrDispose {}
            }
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    if (watcherEnabled) {
                        ReadyScreen()
                    } else {
                        PermissionScreen(onOpenSettings = {
                            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionScreen(onOpenSettings: () -> Unit) = MessageScreen(
    title = stringResource(R.string.permission_title),
    stringResource(R.string.permission_reads),
    stringResource(R.string.permission_local),
) {
    Button(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.permission_button))
    }
}

@Composable
private fun ReadyScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val threshold by remember { thresholdMinutes(context) }
        .collectAsStateWithLifecycle(DEFAULT_THRESHOLD_MINUTES)
    MessageScreen(
        title = stringResource(R.string.ready_title),
        stringResource(R.string.ready_body),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.demo_mode), Modifier.weight(1f))
            Switch(
                checked = threshold == DEMO_THRESHOLD_MINUTES,
                onCheckedChange = { demo ->
                    val minutes = if (demo) DEMO_THRESHOLD_MINUTES else DEFAULT_THRESHOLD_MINUTES
                    scope.launch { setThresholdMinutes(context, minutes) }
                },
            )
        }
    }
}

@Composable
private fun MessageScreen(title: String, vararg paragraphs: String, action: @Composable () -> Unit = {}) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        paragraphs.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
        action()
    }
}

@Preview(showBackground = true)
@Composable
private fun PermissionScreenPreview() = PermissionScreen(onOpenSettings = {})
