package com.ouroboros.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlin.random.Random
import kotlinx.coroutines.delay

private const val GAME_SECONDS = 30
private const val DOTS = 9

/** Thirty seconds of tapping the dot that turned a different colour. */
class GameActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Sounds.load(this, R.raw.game_hit, R.raw.game_done)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        setContent {
            OuroborosTheme {
                Surface(Modifier.fillMaxSize()) { Game(onClose = ::finish) }
            }
        }
    }
}

@Composable
private fun Game(onClose: () -> Unit) {
    var left by rememberSaveable { mutableIntStateOf(GAME_SECONDS) }
    var score by rememberSaveable { mutableIntStateOf(0) }
    var odd by rememberSaveable { mutableIntStateOf(Random.nextInt(DOTS)) }
    val context = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(Unit) {
        while (left > 0) {
            delay(1_000)
            left--
        }
        Sounds.play(R.raw.game_done)
        saveScore(context, LocalDate.now().toString(), score)
    }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.game_instruction), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.game_status, left, score), style = MaterialTheme.typography.headlineSmall)
        if (left > 0) {
            val description = stringResource(R.string.game_target)
            for (row in 0 until 3) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    for (column in 0 until 3) {
                        val dot = row * 3 + column
                        Box(
                            Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(CircleShape)
                                // Differs in lightness as well as hue, for colour-blind players.
                                .background(if (dot == odd) Color(0xFFFFC107) else Color(0xFFE4E4E8))
                                .semantics { if (dot == odd) contentDescription = description }
                                .clickable {
                                    if (dot == odd) {
                                        score++
                                        Sounds.play(R.raw.game_hit)
                                        odd = (odd + 1 + Random.nextInt(DOTS - 1)) % DOTS
                                    }
                                },
                        )
                    }
                }
            }
        } else {
            SnakeLoop("heart", Modifier.fillMaxWidth().aspectRatio(1.3f))
        }
        Button(onClick = onClose) { Text(stringResource(R.string.game_close)) }
    }
}
