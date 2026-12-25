package com.ouroboros.app

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Light bars even on dark-mode phones: the app is light only, so status icons stay dark.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        setContent {
            var watcherEnabled by remember { mutableStateOf(isWatcherEnabled(this)) }
            // The user turns the service on in system Settings, so re-check on every return.
            LifecycleResumeEffect(Unit) {
                watcherEnabled = isWatcherEnabled(this@MainActivity)
                onPauseOrDispose {}
            }
            OuroborosTheme {
                Surface(Modifier.fillMaxSize()) {
                    if (watcherEnabled) {
                        HomeScreen()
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
    header = {
        Image(painterResource(R.drawable.snake_0), contentDescription = null, modifier = Modifier.size(220.dp))
    },
) {
    BouncyButton(stringResource(R.string.permission_button), onOpenSettings)
    // Restricted settings only exist from Android 13; on older phones the hint leads to a page without the switch.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Text(
            stringResource(R.string.permission_blocked_help),
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun MessageScreen(
    title: String,
    vararg paragraphs: String,
    header: @Composable () -> Unit = {},
    action: @Composable () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LevelBackground[0])
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        header()
        Text(title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        paragraphs.forEach { Text(it, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center) }
        action()
    }
}

@Preview(showBackground = true)
@Composable
private fun PermissionScreenPreview() = PermissionScreen(onOpenSettings = {})
