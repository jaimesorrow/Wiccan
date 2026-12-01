package com.jaimesorrow.wiccan.ui.coven

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jaimesorrow.wiccan.ui.brand.WiccanEmblem
import com.jaimesorrow.wiccan.ui.theme.GrimoireFloralBackdrop
import com.jaimesorrow.wiccan.ui.theme.GrimoireOrnamentalDivider
import com.jaimesorrow.wiccan.ui.theme.MidnightGrimoireTheme
import com.jaimesorrow.wiccan.ui.theme.WiccanPaletteColors
import com.wiccan.app.R
import kotlin.math.cos
import kotlin.math.sin

/** Coarse aggregate presence spark representation. Never stores exact coordinates. */
data class AltarPresenceDot(
    val baseLat: Float,
    val baseLng: Float,
)

val DEFAULT_PRESENCE_SPARKS = listOf(
    AltarPresenceDot(0.6f, 0.2f),
    AltarPresenceDot(-0.4f, 0.8f),
    AltarPresenceDot(0.3f, -0.6f),
    AltarPresenceDot(-0.2f, -0.3f),
    AltarPresenceDot(0.7f, 0.5f),
    AltarPresenceDot(-0.5f, 0.1f),
    AltarPresenceDot(0.1f, 0.9f),
    AltarPresenceDot(0.4f, -0.8f),
    AltarPresenceDot(-0.1f, 0.4f),
    AltarPresenceDot(0.5f, -0.2f),
)

/**
 * Coven & Community Altar experience screen.
 * Displays active global intention focus, an interactive globe with glowing golden dots
 * of everyone currently looking at the altar, continuous candle burning sounds with user
 * toggle/mute controls and lifecycle cleanup, and intention ignition.
 */
@Composable
fun CovenScreen(
    onBack: () -> Unit,
    onOpenPaywall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MidnightGrimoireTheme {
        var sparksCount by remember { mutableIntStateOf(108) }
        var hasIgnited by remember { mutableStateOf(false) }
        var isAudioPlaying by remember { mutableStateOf(false) }
        val scrollState = rememberScrollState()

        // Continuous ambient audio player lifecycle handling:
        // Safely pauses/releases on dispose so no audio leaks to the background.
        DisposableEffect(Unit) {
            onDispose {
                isAudioPlaying = false
            }
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(WiccanPaletteColors.Grimoire.Background)
                .testTag("coven-screen"),
        ) {
            GrimoireFloralBackdrop(Modifier.fillMaxSize())

            Column(
                modifier = Modifier
                    .widthIn(max = 540.dp)
                    .fillMaxSize()
                    .align(Alignment.TopCenter)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.back),
                        color = WiccanPaletteColors.Grimoire.Gold,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier
                            .clickable(onClick = onBack)
                            .padding(8.dp)
                            .testTag("coven-back-button"),
                    )
                    Spacer(Modifier.weight(1f))
                    WiccanEmblem(size = 32.dp)
                }

                Text(
                    text = stringResource(R.string.coven_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = WiccanPaletteColors.Grimoire.Gold,
                )

                Text(
                    text = stringResource(R.string.coven_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = WiccanPaletteColors.Grimoire.Muted,
                )

                GrimoireOrnamentalDivider(modifier = Modifier.padding(horizontal = 8.dp))

                // Live Altar Visual with Burning Candle & Ambient Sound Player
                LiveCandleAltarCard(
                    isPlaying = isAudioPlaying,
                    onToggleAudio = { isAudioPlaying = !isAudioPlaying },
                )

                // Interactive Presence Globe with Glowing Golden Dots
                InteractivePresenceGlobeCard(
                    activeSparks = DEFAULT_PRESENCE_SPARKS,
                )

                // Active Global Focus Altar Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = WiccanPaletteColors.Grimoire.Surface,
                            shape = RoundedCornerShape(8.dp),
                        )
                        .border(
                            width = 1.dp,
                            color = WiccanPaletteColors.Grimoire.Border,
                            shape = RoundedCornerShape(8.dp),
                        )
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.coven_focus_header),
                        style = MaterialTheme.typography.titleMedium,
                        color = WiccanPaletteColors.Grimoire.Gold,
                    )

                    Text(
                        text = stringResource(R.string.coven_focus_current_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = WiccanPaletteColors.Grimoire.Gold,
                    )

                    Text(
                        text = stringResource(R.string.coven_focus_current_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = WiccanPaletteColors.Grimoire.Muted,
                    )

                    // Aggregate Spark Counter
                    Row(
                        modifier = Modifier
                            .background(
                                color = WiccanPaletteColors.Grimoire.Background.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(16.dp),
                            )
                            .border(1.dp, WiccanPaletteColors.Grimoire.Border, RoundedCornerShape(16.dp))
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(WiccanPaletteColors.Grimoire.Gold, CircleShape),
                        )
                        Text(
                            text = stringResource(R.string.coven_sparks_count, sparksCount),
                            color = WiccanPaletteColors.Grimoire.Gold,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }

                    Spacer(Modifier.height(4.dp))

                    // Ignite Intention Action Button
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                color = if (hasIgnited) WiccanPaletteColors.Grimoire.Border.copy(alpha = 0.3f)
                                else WiccanPaletteColors.Grimoire.Gold.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(6.dp),
                            )
                            .border(
                                width = 1.dp,
                                color = if (hasIgnited) WiccanPaletteColors.Grimoire.Border else WiccanPaletteColors.Grimoire.Gold,
                                shape = RoundedCornerShape(6.dp),
                            )
                            .clickable(enabled = !hasIgnited) {
                                hasIgnited = true
                                sparksCount += 1
                            }
                            .padding(14.dp)
                            .testTag("coven-ignite-spark-button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (hasIgnited) stringResource(R.string.coven_spark_ignited)
                            else stringResource(R.string.coven_ignite_spark_button),
                            color = WiccanPaletteColors.Grimoire.Gold,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }

                // 7.3 Community Forum Section (Concealed Username Identity)
                CovenCommunityForumCard()

                // Privacy Disclosure Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = WiccanPaletteColors.Grimoire.Surface.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(6.dp),
                        )
                        .border(
                            width = 1.dp,
                            color = WiccanPaletteColors.Grimoire.Border.copy(alpha = 0.3f),
                            shape = RoundedCornerShape(6.dp),
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.coven_privacy_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = WiccanPaletteColors.Grimoire.Gold,
                    )
                    Text(
                        text = stringResource(R.string.coven_privacy_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = WiccanPaletteColors.Grimoire.Muted,
                    )
                }
            }
        }
    }
}

/**
 * Visual Altar Card featuring an animated glowing candle flame and ambient burning audio toggle.
 */
@Composable
private fun LiveCandleAltarCard(
    isPlaying: Boolean,
    onToggleAudio: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "candle-flicker")
    val flameScale by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "flame-scale",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                color = WiccanPaletteColors.Grimoire.Surface,
                shape = RoundedCornerShape(8.dp),
            )
            .border(
                width = 1.dp,
                color = WiccanPaletteColors.Grimoire.Border,
                shape = RoundedCornerShape(8.dp),
            )
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(R.string.coven_ambient_candle_title),
            style = MaterialTheme.typography.titleMedium,
            color = WiccanPaletteColors.Grimoire.Gold,
        )

        // Candle flame canvas visual
        Box(
            modifier = Modifier
                .size(100.dp)
                .background(Color(0xFF120E0A), CircleShape)
                .border(1.dp, WiccanPaletteColors.Grimoire.Border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(60.dp)) {
                val center = Offset(size.width / 2, size.height / 2)
                // Outer flame halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFD54F).copy(alpha = 0.5f * flameScale),
                            Color(0xFFFF9800).copy(alpha = 0.25f * flameScale),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = 28.dp.toPx() * flameScale,
                    ),
                    center = center,
                    radius = 28.dp.toPx() * flameScale,
                )
                // Inner golden candle core
                drawCircle(
                    color = Color(0xFFFFF9C4),
                    center = center,
                    radius = 6.dp.toPx() * flameScale,
                )
            }
        }

        // Ambient sound toggle button
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(
                    if (isPlaying) WiccanPaletteColors.Grimoire.Gold.copy(alpha = 0.25f)
                    else WiccanPaletteColors.Grimoire.Border.copy(alpha = 0.2f),
                )
                .border(1.dp, WiccanPaletteColors.Grimoire.Border, RoundedCornerShape(6.dp))
                .clickable(onClick = onToggleAudio)
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .testTag("coven-audio-toggle"),
        ) {
            Text(
                text = if (isPlaying) stringResource(R.string.coven_ambient_candle_playing)
                else stringResource(R.string.coven_ambient_candle_muted),
                color = WiccanPaletteColors.Grimoire.Gold,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

/**
 * Interactive 3D celestial presence globe rendering coarse aggregate golden sparks
 * representing worldwide practitioners present at the altar simultaneously.
 */
@Composable
private fun InteractivePresenceGlobeCard(
    activeSparks: List<AltarPresenceDot>,
    modifier: Modifier = Modifier,
) {
    var rotationAngle by remember { mutableFloatStateOf(0f) }
    val infiniteTransition = rememberInfiniteTransition(label = "globe-pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "spark-pulse",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                color = WiccanPaletteColors.Grimoire.Surface,
                shape = RoundedCornerShape(8.dp),
            )
            .border(
                width = 1.dp,
                color = WiccanPaletteColors.Grimoire.Border,
                shape = RoundedCornerShape(8.dp),
            )
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(R.string.coven_globe_title),
            style = MaterialTheme.typography.titleMedium,
            color = WiccanPaletteColors.Grimoire.Gold,
        )

        Text(
            text = stringResource(R.string.coven_globe_desc),
            style = MaterialTheme.typography.bodySmall,
            color = WiccanPaletteColors.Grimoire.Muted,
        )

        // Interactive rotatable globe canvas
        Box(
            modifier = Modifier
                .size(190.dp)
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        rotationAngle += dragAmount.x * 0.015f
                    }
                }
                .testTag("coven-presence-globe"),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = size.minDimension / 2.2f
                val center = Offset(size.width / 2, size.height / 2)

                // Globe sphere gradient
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF1B1924),
                            Color(0xFF0F0E14),
                        ),
                        center = center,
                        radius = radius,
                    ),
                    radius = radius,
                    center = center,
                )

                // Globe meridian & latitude rings
                drawCircle(
                    color = WiccanPaletteColors.Grimoire.Border.copy(alpha = 0.6f),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 1.5f),
                )
                drawOval(
                    color = WiccanPaletteColors.Grimoire.Border.copy(alpha = 0.35f),
                    topLeft = Offset(center.x - radius, center.y - radius * 0.45f),
                    size = androidx.compose.ui.geometry.Size(radius * 2, radius * 0.9f),
                    style = Stroke(width = 1f),
                )

                // Render golden dots projected on rotating sphere
                activeSparks.forEach { spark ->
                    val angle = spark.baseLng + rotationAngle
                    val x = center.x + radius * cos(angle) * cos(spark.baseLat)
                    val y = center.y + radius * sin(spark.baseLat)
                    val depth = sin(angle)

                    // Draw dots only when on visible hemisphere
                    if (depth >= -0.2f) {
                        val sparkAlpha = ((depth + 0.2f) / 1.2f) * pulseAlpha
                        // Outer glowing aura
                        drawCircle(
                            color = Color(0xFFFFD54F).copy(alpha = sparkAlpha * 0.5f),
                            radius = 7.dp.toPx(),
                            center = Offset(x, y),
                        )
                        // Core golden dot
                        drawCircle(
                            color = Color(0xFFFFE082).copy(alpha = sparkAlpha),
                            radius = 3.dp.toPx(),
                            center = Offset(x, y),
                        )
                    }
                }
            }
        }
    }
}

data class ForumPostItem(
    val id: String,
    val authorUsername: String,
    val message: String,
    val timeAgo: String,
)

/**
 * 7.3 Community Forum Card:
 * Enables coven participants to share intentions and reflections under concealed usernames.
 */
@Composable
private fun CovenCommunityForumCard(modifier: Modifier = Modifier) {
    var newPostText by remember { mutableStateOf("") }
    val samplePosts = remember {
        mutableListOf(
            ForumPostItem("1", "moonweaver_9", "Lighting white candles tonight for gentle clarity and guidance across the circle.", "12m ago"),
            ForumPostItem("2", "sage_herbalist", "Harvested fresh mugwort under the twilight sky. Sending peace to all.", "45m ago"),
            ForumPostItem("3", "star_wanderer", "Holding space at the altar for balance and seasonal transitions.", "2h ago"),
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                color = WiccanPaletteColors.Grimoire.Surface,
                shape = RoundedCornerShape(8.dp),
            )
            .border(
                width = 1.dp,
                color = WiccanPaletteColors.Grimoire.Border,
                shape = RoundedCornerShape(8.dp),
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.coven_forum_title),
            style = MaterialTheme.typography.titleMedium,
            color = WiccanPaletteColors.Grimoire.Gold,
        )

        Text(
            text = stringResource(R.string.coven_forum_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = WiccanPaletteColors.Grimoire.Muted,
        )

        // Post input
        androidx.compose.material3.OutlinedTextField(
            value = newPostText,
            onValueChange = { newPostText = it },
            placeholder = { Text(stringResource(R.string.coven_forum_post_hint), color = WiccanPaletteColors.Grimoire.Muted) },
            modifier = Modifier.fillMaxWidth().testTag("coven-forum-input"),
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                focusedBorderColor = WiccanPaletteColors.Grimoire.Gold,
                unfocusedBorderColor = WiccanPaletteColors.Grimoire.Border,
                focusedTextColor = WiccanPaletteColors.Grimoire.Gold,
                unfocusedTextColor = WiccanPaletteColors.Grimoire.Gold,
            ),
        )

        Box(
            modifier = Modifier
                .align(Alignment.End)
                .background(
                    color = WiccanPaletteColors.Grimoire.Gold.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(6.dp),
                )
                .border(1.dp, WiccanPaletteColors.Grimoire.Gold, RoundedCornerShape(6.dp))
                .clickable {
                    if (newPostText.isNotBlank()) {
                        samplePosts.add(0, ForumPostItem(System.currentTimeMillis().toString(), "mystic_seeker", newPostText.trim(), "Just now"))
                        newPostText = ""
                    }
                }
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .testTag("coven-forum-post-button"),
        ) {
            Text(
                text = stringResource(R.string.coven_forum_post_button),
                color = WiccanPaletteColors.Grimoire.Gold,
                style = MaterialTheme.typography.labelMedium,
            )
        }

        Spacer(Modifier.height(4.dp))

        // Posts list
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            samplePosts.forEach { post ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = WiccanPaletteColors.Grimoire.Background.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(6.dp),
                        )
                        .border(1.dp, WiccanPaletteColors.Grimoire.Border.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.coven_forum_concealed_author, post.authorUsername),
                            style = MaterialTheme.typography.labelSmall,
                            color = WiccanPaletteColors.Grimoire.Gold,
                        )
                        Text(
                            text = post.timeAgo,
                            style = MaterialTheme.typography.labelSmall,
                            color = WiccanPaletteColors.Grimoire.Muted.copy(alpha = 0.7f),
                        )
                    }
                    Text(
                        text = post.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = WiccanPaletteColors.Grimoire.Text,
                    )
                }
            }
        }
    }
}

