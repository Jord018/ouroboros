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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import kotlin.random.Random
import kotlinx.coroutines.delay

private const val GAME_SECONDS = 30
private const val READY_SECONDS = 3
private const val DOTS = 9

/** After a three second countdown, thirty seconds of tapping the dot that turned a different colour. */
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
    var round by rememberSaveable { mutableIntStateOf(0) }
    var ready by rememberSaveable { mutableIntStateOf(READY_SECONDS) }
    var left by rememberSaveable { mutableIntStateOf(GAME_SECONDS) }
    var score by rememberSaveable { mutableIntStateOf(0) }
    var odd by rememberSaveable { mutableIntStateOf(Random.nextInt(DOTS)) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val today = remember { LocalDate.now().toString() }
    val best by remember { bestScore(context, today) }.collectAsStateWithLifecycle(0)

    LaunchedEffect(round) {
        // Already over: the phone was turned on the result screen.
        if (left == 0) return@LaunchedEffect
        while (ready > 0) {
            delay(1_000)
            ready--
        }
        while (left > 0) {
            delay(1_000)
            left--
        }
        Sounds.play(R.raw.game_done)
        saveScore(context, today, score)
    }

    StatusBarIcons(dark = left == 0)
    if (left == 0) Result(score, best, onClose) {
        ready = READY_SECONDS
        left = GAME_SECONDS
        score = 0
        round++
    } else Column(
        Modifier
            .fillMaxSize()
            .background(GameNight)
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Time left.
        Box(Modifier.fillMaxWidth().height(12.dp).background(Cream.copy(alpha = 0.15f), CircleShape)) {
            Box(Modifier.fillMaxWidth(left / GAME_SECONDS.toFloat()).fillMaxHeight().background(TimeLeft, CircleShape))
        }
        Text(
            stringResource(R.string.game_instruction),
            Modifier.padding(top = 12.dp),
            style = MaterialTheme.typography.headlineSmall,
            color = Cream,
            textAlign = TextAlign.Center,
        )
        Text(
            if (ready > 0) stringResource(R.string.game_ready, ready) else stringResource(R.string.game_status, left, score),
            color = Cream,
        )
        // No dot is lit until the game starts.
        val lit = if (ready > 0) -1 else odd
        val description = stringResource(R.string.game_target)
        Column(Modifier.widthIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            for (row in 0 until 3) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    for (column in 0 until 3) {
                        val dot = row * 3 + column
                        Box(
                            Modifier
                                .weight(1f)
                                .gameDot(dot == lit)
                                .semantics { if (dot == lit) contentDescription = description }
                                .clickable {
                                    if (dot == lit) {
                                        score++
                                        Sounds.play(R.raw.game_hit)
                                        odd = (odd + 1 + Random.nextInt(DOTS - 1)) % DOTS
                                    }
                                },
                        )
                    }
                }
            }
        }
        // Small while playing, so a missed dot does not close the game.
        Button(
            onClick = onClose,
            colors = ButtonDefaults.buttonColors(containerColor = Cream.copy(alpha = 0.15f), contentColor = Cream),
        ) { Text(stringResource(R.string.game_close), Modifier.padding(horizontal = 24.dp)) }
        SnakeLoop("startled", Modifier.fillMaxWidth().weight(1f))
    }
}

/** The game's own purple, also on the Focus tab so that it is not mistaken for the sky on Home. */
val GameNight = Brush.verticalGradient(listOf(Color(0xFF3A206E), Color(0xFF2A164B), Ink))

/** Differs in lightness as well as hue when [lit], for colour-blind players. */
fun Modifier.gameDot(lit: Boolean) = aspectRatio(1f)
    .clip(CircleShape)
    .background(if (lit) Sunny else Color(0xFF4A2E86))
    .drawBehind { flower(if (lit) Cream else Color(0xFF5D3FA0), center, size.minDimension * 0.34f) }

private val TimeLeft = Brush.horizontalGradient(listOf(Color(0xFF5049DE), Color(0xFFAB2DB7), Color(0xFFF35266), Sunny))

@Composable
private fun Result(score: Int, best: Int, onClose: () -> Unit, onAgain: () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize().background(Sheet)) {
    // The sheet needs about 390 dp, or a short screen cuts off its last button.
    val sky = minOf(maxHeight * 0.49f, maxHeight - 390.dp).coerceIn(240.dp, 460.dp)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().height(sky), contentAlignment = Alignment.BottomCenter) {
            Scene(0, Modifier.matchParentSize(), sun = sky * 0.68f, sunY = 0.5f)
            SnakeLoop("heart", Modifier.fillMaxWidth().height(sky * 0.56f).offset(y = (-24).dp))
        }
        SheetBelow(0, Modifier.navigationBarsPadding()) {
            Column(
                Modifier.fillMaxWidth().padding(top = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.game_over), style = MaterialTheme.typography.titleLarge)
                BigNumber(score, 88.dp, Pink)
                Text(stringResource(R.string.game_points), fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.game_best, best), color = Muted, modifier = Modifier.padding(bottom = 12.dp))
                BouncyButton(stringResource(R.string.game_again), onAgain)
                TextButton(onClick = onClose, Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.game_close), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
