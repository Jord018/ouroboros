package com.ouroboros.app

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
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
private fun PermissionScreen(onOpenSettings: () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize().background(Sheet)) {
    val sky = (maxHeight * 0.43f).coerceIn(240.dp, 420.dp)
    StatusBarIcons(dark = true)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().height(sky), contentAlignment = Alignment.BottomCenter) {
            Scene(0, Modifier.matchParentSize(), sun = sky * 0.68f, sunY = 0.58f)
            SnakeLoop("heart", Modifier.fillMaxWidth().height(sky * 0.56f).offset(y = (-20).dp))
        }
        SheetBelow(0, Modifier.navigationBarsPadding()) {
            Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    stringResource(R.string.permission_title),
                    Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                Promise(R.drawable.ic_eye, Color(0xFFFFDFA8), R.string.permission_reads)
                Promise(R.drawable.ic_lock, Color(0xFFCDEFE2), R.string.permission_local)
                BouncyButton(stringResource(R.string.permission_button), onOpenSettings)
                // Restricted settings only exist from Android 13; on older phones the hint leads to a page without the switch.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Text(
                        stringResource(R.string.permission_blocked_help),
                        Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun Promise(icon: Int, circle: Color, text: Int) = Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
    Box(Modifier.size(42.dp).background(circle, CircleShape), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(22.dp))
    }
    Text(stringResource(text), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
}

@Preview(showBackground = true)
@Composable
private fun PermissionScreenPreview() = PermissionScreen(onOpenSettings = {})
