package com.ouroboros.app

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

class SceneColors(
    val top: Color, val bottom: Color, val sun: Color, val back: Color, val front: Color, val petal: Color, val text: Color = Ink,
) {
    val sky = Brush.verticalGradient(listOf(top, bottom))
}

/** Morning to night, indexed by doom level 0..4. */
val Scenes = listOf(
    SceneColors(Color(0xFFA8E6E0), Color(0xFFEAF8DC), Color(0xFFF5FAEC), Color(0xFF7FD3A6), Color(0xFF3FAE84), Color(0xFF66C79E)),
    SceneColors(Color(0xFF9FD8F7), Color(0xFFFFEECC), Color(0xFFF7F8ED), Color(0xFF8CCF9A), Color(0xFF4FAF86), Color(0xFF74C69F)),
    SceneColors(Color(0xFFFFEFD0), Color(0xFFFFBFA0), Color(0xFFFFF0DC), Color(0xFFFFB65C), Color(0xFFF59A2E), Color(0xFFFFC26B)),
    SceneColors(Color(0xFFFF9A8A), Color(0xFFB8569C), Color(0xFFFDCEAF), Color(0xFF6E2A86), Color(0xFF2F1552), Color(0xFF5A2C80)),
    SceneColors(Color(0xFF130D35), Color(0xFF42307E), Color(0xFFE3DEFA), Color(0xFF2C2060), Color(0xFF1A1242), Color(0xFF372A6E), Cream),
)

/** Where the night's stars are, as shares of the width and height. Beside the big number, clear of the lines of text. */
private val STARS = listOf(0.12f to 0.25f, 0.87f to 0.25f, 0.24f to 0.31f, 0.8f to 0.31f, 0.08f to 0.38f, 0.93f to 0.36f)

// Drawn for a scene 360 wide and 612 high.
private const val HILL_BACK = "M0 35.2172C70 -8.78281 130 51.2172 200 27.2172C270 3.21719 320 -16.7828 360 21.2172V193.217H0V35.2172Z"
private const val HILL_FRONT = "M0 28.293C80 -9.70696 150 -1.70696 220 8.29304C290 18.293 320 26.293 360 8.29304V136.293H0V28.293Z"
private const val LEAF =
    "M13.3814 44.2992C14.859 42.9688 13.6601 39.2286 10.7037 35.9452C7.74729 32.6618 4.15286 31.0785 2.67532 32.4089C1.19778 33.7393 2.39664 37.4795 5.35305 40.7629C8.30945 44.0463 11.9039 45.6296 13.3814 44.2992Z" +
    "M16.6753 44.2992C18.1529 45.6296 21.7473 44.0463 24.7037 40.7629C27.6601 37.4795 28.859 33.7393 27.3814 32.4089C25.9039 31.0785 22.3095 32.6617 19.353 35.9452C16.3966 39.2286 15.1978 42.9688 16.6753 44.2992Z" +
    "M13.3814 34.2992C14.859 32.9688 13.6601 29.2286 10.7037 25.9452C7.74729 22.6618 4.15286 21.0785 2.67532 22.4089C1.19778 23.7393 2.39664 27.4795 5.35305 30.7629C8.30945 34.0463 11.9039 35.6296 13.3814 34.2992Z" +
    "M16.6753 34.2992C18.1529 35.6296 21.7473 34.0463 24.7037 30.7629C27.6601 27.4795 28.859 23.7393 27.3814 22.4089C25.9039 21.0785 22.3095 22.6617 19.353 25.9452C16.3966 29.2286 15.1978 32.9688 16.6753 34.2992Z" +
    "M13.3814 24.2992C14.859 22.9688 13.6601 19.2286 10.7037 15.9452C7.74729 12.6618 4.15286 11.0785 2.67532 12.4089C1.19778 13.7393 2.39664 17.4795 5.35305 20.7629C8.30945 24.0463 11.9039 25.6296 13.3814 24.2992Z" +
    "M16.6753 24.2992C18.1529 25.6296 21.7473 24.0463 24.7037 20.7629C27.6601 17.4795 28.859 13.7393 27.3814 12.4089C25.9039 11.0785 22.3095 12.6617 19.353 15.9452C16.3966 19.2286 15.1978 22.9688 16.6753 24.2992Z" +
    "M13.3814 14.2992C14.859 12.9688 13.6601 9.22859 10.7037 5.94517C7.74729 2.66175 4.15286 1.0785 2.67532 2.40889C1.19778 3.73927 2.39664 7.47949 5.35305 10.7629C8.30945 14.0463 11.9039 15.6296 13.3814 14.2992Z" +
    "M16.6753 14.2992C18.1529 15.6296 21.7473 14.0463 24.7037 10.7629C27.6601 7.47948 28.859 3.73926 27.3814 2.40888C25.9039 1.07849 22.3095 2.66174 19.353 5.94517C16.3966 9.22859 15.1978 12.9688 16.6753 14.2992Z"

private fun path(data: String) = PathParser().parsePathString(data).toPath()

/** Sky, sun and flower hills in the colours of [level]. The hills stand on the bottom edge. */
@Composable
fun Scene(level: Int, modifier: Modifier, sun: Dp = 0.dp, sunY: Float = 0.6f) {
    val scene = Scenes[level]
    val top by animateColorAsState(scene.top, tween(500), label = "sky top")
    val bottom by animateColorAsState(scene.bottom, tween(500), label = "sky bottom")
    val disc by animateColorAsState(scene.sun, tween(500), label = "sun")
    val back by animateColorAsState(scene.back, tween(500), label = "back hill")
    val front by animateColorAsState(scene.front, tween(500), label = "front hill")
    val petal by animateColorAsState(scene.petal, tween(500), label = "flowers")
    val night by animateFloatAsState(if (level == Scenes.lastIndex) 1f else 0f, tween(500), label = "stars")
    // Clipped: the outer leaves would show on the next tab. Offscreen: kept as a picture, not drawn again for every frame of the snake.
    Spacer(modifier.graphicsLayer(clip = true, compositingStrategy = CompositingStrategy.Offscreen).drawWithCache {
        val wide = size.width / 360f
        // Lower hills on a short scene, so that the sky is not covered.
        val tall = minOf(wide, size.height / 400f)
        // Built at their final size: before Android 9 a path drawn on a scaled canvas comes out blurred.
        fun placed(data: String, move: Matrix.() -> Unit) = path(data).apply {
            transform(Matrix().apply {
                translate(0f, size.height - 612f * tall)
                scale(wide, tall)
                move()
            })
        }
        fun leaf(middle: Offset, degrees: Float) = placed(LEAF) {
            translate(middle.x, middle.y)
            rotateZ(degrees)
            translate(-15f, -27f)
        }
        val hillBack = placed(HILL_BACK) { translate(0f, 418.783f) }
        val hillFront = placed(HILL_FRONT) { translate(0f, 475.707f) }
        val leaves = listOf(leaf(LEFT_LEAF, -8f), leaf(RIGHT_LEAF, 9f))
        onDrawBehind {
            drawRect(Brush.verticalGradient(listOf(top, bottom)))
            if (night > 0f) STARS.forEach { (x, y) ->
                drawCircle(Cream, 2.dp.toPx(), Offset(size.width * x, size.height * y), alpha = night)
            }
            drawCircle(disc, sun.toPx() / 2, Offset(center.x, size.height * sunY))
            fun DrawScope.asDrawn(block: DrawScope.() -> Unit) = withTransform({
                translate(0f, size.height - 612f * tall)
                scale(wide, tall, Offset.Zero)
            }, block)
            leaves.forEach { drawPath(it, back) }
            asDrawn {
                stem(back, LEFT_LEAF, -8f)
                stem(back, RIGHT_LEAF, 9f)
            }
            drawPath(hillBack, back)
            drawPath(hillFront, front)
            asDrawn {
                flower(petal, Offset(40f, 538f), 22f)
                flower(petal, Offset(318f, 530f), 26f)
            }
        }
    })
}

private val LEFT_LEAF = Offset(30f, 434f)
private val RIGHT_LEAF = Offset(345f, 415f)

private fun DrawScope.stem(color: Color, middle: Offset, degrees: Float) = rotate(degrees, middle) {
    drawLine(color, middle + Offset(0f, -19.6f), middle + Offset(0f, 26.4f), 2.5f, StrokeCap.Round)
}

/** Eight petals around a dot. */
fun DrawScope.flower(color: Color, middle: Offset, radius: Float) {
    repeat(8) {
        rotate(it * 45f, middle) {
            drawOval(color, Offset(middle.x - radius * 0.2f, middle.y - radius), Size(radius * 0.4f, radius * 0.76f))
        }
    }
    drawCircle(color, radius * 0.18f, middle)
}

/** Dark status bar icons on a light sky, light ones on a dark one. */
@Composable
fun StatusBarIcons(dark: Boolean) {
    val view = LocalView.current
    val window = LocalActivity.current?.window ?: return
    SideEffect { WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = dark }
}
