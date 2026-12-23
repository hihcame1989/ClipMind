package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.ExplainerSceneText
import com.example.ui.theme.LocalClipMindGradients
import kotlinx.coroutines.delay

data class ExplainerScene(
    val imageRes: Int,
    val accent: Color,
    val icon: ImageVector,
    val text: ExplainerSceneText
)

/**
 * Interactive multi-scene animated explainer video player built in Jetpack Compose.
 * Features smooth Ken Burns motion, story progress segments, live localized subtitles,
 * play/pause/replay/scrub controls, and fullscreen modal expansion.
 */
@Composable
fun ExplainerVideoCard(
    title: String,
    subtitle: String,
    scenes: List<ExplainerScene>,
    strings: AppStrings,
    testTagPrefix: String,
    modifier: Modifier = Modifier,
    sceneDurationMs: Long = 6000L,
    autoPlay: Boolean = false
) {
    val gradients = LocalClipMindGradients.current
    var fullscreenOpen by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, gradients.cardBorderGradient),
        modifier = modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { fullscreenOpen = true },
                    modifier = Modifier.testTag("${testTagPrefix}_fullscreen_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fullscreen,
                        contentDescription = strings.fullscreenLabel,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            ExplainerPlayerSurface(
                scenes = scenes,
                strings = strings,
                sceneDurationMs = sceneDurationMs,
                autoPlay = autoPlay,
                heightDp = 230,
                testTagPrefix = testTagPrefix
            )
        }
    }

    if (fullscreenOpen) {
        Dialog(
            onDismissRequest = { fullscreenOpen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.5.dp, gradients.cardBorderGradient),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { fullscreenOpen = false },
                            modifier = Modifier.testTag("${testTagPrefix}_close_fullscreen_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = strings.closeBtn
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    ExplainerPlayerSurface(
                        scenes = scenes,
                        strings = strings,
                        sceneDurationMs = sceneDurationMs,
                        autoPlay = true,
                        heightDp = 360,
                        testTagPrefix = "${testTagPrefix}_fs"
                    )
                }
            }
        }
    }
}

@Composable
private fun ExplainerPlayerSurface(
    scenes: List<ExplainerScene>,
    strings: AppStrings,
    sceneDurationMs: Long,
    autoPlay: Boolean,
    heightDp: Int,
    testTagPrefix: String
) {
    val totalMs = (scenes.size * sceneDurationMs).coerceAtLeast(sceneDurationMs)
    var playing by remember { mutableStateOf(autoPlay) }
    var elapsedMs by remember { mutableFloatStateOf(0f) }
    var ended by remember { mutableStateOf(false) }

    val currentIdx = ((elapsedMs / sceneDurationMs).toInt()).coerceIn(0, scenes.lastIndex)
    val activeScene = scenes[currentIdx]
    val totalSec = (totalMs / 1000L).toInt()
    val currentSec = (elapsedMs / 1000f).toInt().coerceIn(0, totalSec)

    LaunchedEffect(playing, totalMs) {
        while (playing) {
            delay(50L)
            val next = elapsedMs + 50f
            if (next >= totalMs.toFloat()) {
                elapsedMs = totalMs.toFloat()
                playing = false
                ended = true
            } else {
                elapsedMs = next
            }
        }
    }

    // Smooth Ken Burns zoom/pan animation while playing
    val infiniteTransition = rememberInfiniteTransition(label = "ken_burns")
    val kbScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5500, easing = FastOutSlowInEasing)
        ),
        label = "kb_scale"
    )
    val kbShiftX by infiniteTransition.animateFloat(
        initialValue = -10f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6200, easing = LinearEasing)
        ),
        label = "kb_shift_x"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(heightDp.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF0E1326))
                .clickable {
                    if (ended) {
                        elapsedMs = 0f
                        ended = false
                        playing = true
                    } else {
                        playing = !playing
                    }
                }
                .testTag("${testTagPrefix}_video_surface")
        ) {
            // Animated scene visual with crossfade + Ken Burns drift
            AnimatedContent(
                targetState = currentIdx,
                transitionSpec = {
                    (fadeIn(tween(420)) + slideInHorizontally(tween(420)) { it / 6 }) togetherWith
                        (fadeOut(tween(350)) + slideOutHorizontally(tween(350)) { -it / 6 })
                },
                label = "scene_transition"
            ) { idx ->
                val scene = scenes[idx]
                Image(
                    painter = painterResource(id = scene.imageRes),
                    contentDescription = scene.text.badge,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val s = if (playing) kbScale else 1.02f
                            scaleX = s
                            scaleY = s
                            translationX = if (playing) kbShiftX else 0f
                        }
                )
            }

            // Atmospheric gradient veil for crisp caption & HUD contrast
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0x990E1326),
                                Color(0x220E1326),
                                Color(0xE80E1326)
                            )
                        )
                    )
            )

            // Story-style scene progress segments at top
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                scenes.forEachIndexed { idx, scene ->
                    val segProgress = when {
                        idx < currentIdx -> 1f
                        idx == currentIdx -> ((elapsedMs - idx * sceneDurationMs) / sceneDurationMs)
                            .coerceIn(0f, 1f)
                        else -> 0f
                    }
                    LinearProgressIndicator(
                        progress = { segProgress },
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                elapsedMs = (idx * sceneDurationMs).toFloat()
                                ended = false
                                playing = true
                            },
                        color = scene.accent,
                        trackColor = Color(0x55FFFFFF),
                        strokeCap = StrokeCap.Round
                    )
                }
            }

            // Scene Badge + Floating HUD Pill
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = 22.dp, start = 12.dp, end = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xCC0E1326),
                    border = BorderStroke(1.dp, activeScene.accent.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = activeScene.icon,
                            contentDescription = null,
                            tint = activeScene.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = activeScene.text.badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = activeScene.accent.copy(alpha = 0.92f)
                ) {
                    Text(
                        text = activeScene.text.hudText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0E1326),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Center Play / Replay Button when paused or finished
            if (!playing) {
                Surface(
                    onClick = {
                        if (ended) {
                            elapsedMs = 0f
                            ended = false
                        }
                        playing = true
                    },
                    shape = CircleShape,
                    color = Color(0xEEFFFFFF),
                    border = BorderStroke(2.dp, activeScene.accent),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(62.dp)
                        .testTag("${testTagPrefix}_center_play_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (ended) Icons.Rounded.Replay else Icons.Rounded.PlayArrow,
                            contentDescription = if (ended) strings.replayLabel else strings.watchExplainerBtn,
                            tint = Color(0xFF0E1326),
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }

            // Bottom synced localized caption bar
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xCC0E1326),
                border = BorderStroke(1.dp, Color(0x33FFFFFF)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(10.dp)
            ) {
                Text(
                    text = activeScene.text.caption,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Player Controls Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                onClick = {
                    if (ended) {
                        elapsedMs = 0f
                        ended = false
                        playing = true
                    } else {
                        playing = !playing
                    }
                },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("${testTagPrefix}_play_toggle_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when {
                            ended -> Icons.Rounded.Replay
                            playing -> Icons.Rounded.Pause
                            else -> Icons.Rounded.PlayArrow
                        },
                        contentDescription = if (playing) "Pause" else strings.watchExplainerBtn,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                LinearProgressIndicator(
                    progress = { (elapsedMs / totalMs.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = activeScene.accent,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    strokeCap = StrokeCap.Round
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (playing) activeScene.text.badge else strings.watchExplainerBtn,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${formatVideoTime(currentSec)} / ${formatVideoTime(totalSec)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

private fun formatVideoTime(seconds: Int): String {
    val m = seconds / 60
    val s = seconds % 60
    return "%d:%02d".format(m, s)
}
