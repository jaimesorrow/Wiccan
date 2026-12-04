package com.jaimesorrow.wiccan.ui.coven

import android.text.format.DateUtils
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaimesorrow.wiccan.core.error.toUserMessage
import com.jaimesorrow.wiccan.domain.model.AltarPresenceDot
import com.jaimesorrow.wiccan.domain.model.CommunityActivityRecord
import com.jaimesorrow.wiccan.domain.model.CommunityReportReason
import com.jaimesorrow.wiccan.domain.model.ForumPostRecord
import com.jaimesorrow.wiccan.ui.brand.WiccanEmblem
import com.jaimesorrow.wiccan.ui.theme.GrimoireFloralBackdrop
import com.jaimesorrow.wiccan.ui.theme.GrimoireOrnamentalDivider
import com.jaimesorrow.wiccan.ui.theme.MidnightGrimoireTheme
import com.jaimesorrow.wiccan.ui.theme.WiccanPaletteColors
import com.wiccan.app.R
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

private const val PRESENCE_HEARTBEAT_INTERVAL_MS = 60_000L

/**
 * Coven & Community Altar experience screen.
 * Wired to live server-verified community focus, ephemeral presence heartbeats,
 * lifecycle-managed ambient candle audio, and moderated Circle Forum callables.
 */
@Composable
fun CovenScreen(
    onBack: () -> Unit,
    onOpenPaywall: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CovenViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    val audioPlayer = remember { AmbientCandleAudioPlayer() }
    LaunchedEffect(state.isAudioPlaying) {
        audioPlayer.setPlaying(state.isAudioPlaying)
    }
    LaunchedEffect(state.audioVolume) {
        audioPlayer.setVolume(state.audioVolume)
    }
    DisposableEffect(Unit) {
        onDispose {
            audioPlayer.release()
            viewModel.onEvent(CovenUiEvent.LeavePresence)
        }
    }

    LaunchedEffect(state.focusActive, state.subscriptionRequired) {
        if (state.focusActive && !state.subscriptionRequired) {
            while (true) {
                delay(PRESENCE_HEARTBEAT_INTERVAL_MS)
                viewModel.onEvent(CovenUiEvent.HeartbeatPresence)
            }
        }
    }

    CovenScreenContent(
        state = state,
        effects = viewModel.effects,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        onOpenPaywall = onOpenPaywall,
        modifier = modifier,
    )
}

@Composable
internal fun CovenScreenContent(
    state: CovenUiState,
    effects: Flow<CovenUiEffect> = emptyFlow(),
    onEvent: (CovenUiEvent) -> Unit,
    onBack: () -> Unit,
    onOpenPaywall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val snackbars = remember { SnackbarHostState() }

    LaunchedEffect(effects) {
        effects.collect { effect ->
            when (effect) {
                is CovenUiEffect.ShowError -> snackbars.showSnackbar(effect.error.toUserMessage(resources))
                is CovenUiEffect.ShowMessage -> {
                    val text = if (effect.arg != null) {
                        resources.getString(effect.messageRes, effect.arg)
                    } else {
                        resources.getString(effect.messageRes)
                    }
                    snackbars.showSnackbar(text)
                }
            }
        }
    }

    MidnightGrimoireTheme {
        val scrollState = rememberScrollState()
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = WiccanPaletteColors.Grimoire.Background,
            snackbarHost = { SnackbarHost(snackbars) },
        ) { insets ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(insets)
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
                            text = stringResource(R.string.settings_back),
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

                    if (state.subscriptionRequired) {
                        SubscriptionRequiredCard(onOpenPaywall = onOpenPaywall)
                    } else {
                        LiveCandleAltarCard(
                            isPlaying = state.isAudioPlaying,
                            volume = state.audioVolume,
                            onToggleAudio = { onEvent(CovenUiEvent.ToggleAudio) },
                            onVolumeChange = { onEvent(CovenUiEvent.VolumeChanged(it)) },
                        )

                        InteractivePresenceGlobeCard(
                            activeSparks = state.presenceDots,
                            activePresenceCount = state.activePresenceCount,
                            sampleCapped = state.presenceSampleCapped,
                        )

                        GlobalFocusAltarCard(
                            isLoading = state.isLoading,
                            focusActive = state.focusActive,
                            focusTitle = state.focusTitle,
                            focusSummary = state.focusSummary,
                            sparksCount = state.sparksCount,
                            hasIgnited = state.hasIgnited,
                            isIgniting = state.isIgniting,
                            recentActivity = state.recentActivity,
                            hasError = state.error != null,
                            onIgnite = { onEvent(CovenUiEvent.IgniteSpark) },
                            onRetry = { onEvent(CovenUiEvent.Refresh) },
                        )

                        CovenCommunityForumCard(
                            posts = state.forumPosts,
                            hasMore = state.forumHasMore,
                            isLoading = state.isForumLoading,
                            isPosting = state.isPosting,
                            newPostText = state.newPostText,
                            onPostTextChange = { onEvent(CovenUiEvent.PostTextChanged(it)) },
                            onSubmitPost = { onEvent(CovenUiEvent.SubmitPost) },
                            onLoadMore = { onEvent(CovenUiEvent.LoadMorePosts) },
                            onDeleteOwnPost = { onEvent(CovenUiEvent.DeleteOwnPost(it)) },
                            onReportPost = { onEvent(CovenUiEvent.OpenReportDialog(it)) },
                            onBlockPostAuthor = { onEvent(CovenUiEvent.OpenBlockDialog(it)) },
                        )
                    }

                    PrivacyDisclosureCard()
                }
            }
        }

        state.reportingPostId?.let { targetPostId ->
            ReportPostDialog(
                onSelectReason = { reason -> onEvent(CovenUiEvent.SubmitReport(targetPostId, reason)) },
                onDismiss = { onEvent(CovenUiEvent.DismissReportDialog) },
            )
        }

        state.blockingPost?.let { postToBlock ->
            AlertDialog(
                onDismissRequest = { onEvent(CovenUiEvent.DismissBlockDialog) },
                title = {
                    Text(stringResource(R.string.coven_forum_block_confirm_title, postToBlock.authorUsername))
                },
                text = {
                    Text(stringResource(R.string.coven_forum_block_confirm_body, postToBlock.authorUsername))
                },
                confirmButton = {
                    TextButton(onClick = { onEvent(CovenUiEvent.ConfirmBlockAuthor(postToBlock.id)) }) {
                        Text(stringResource(R.string.coven_forum_block_confirm_action))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { onEvent(CovenUiEvent.DismissBlockDialog) }) {
                        Text(stringResource(R.string.settings_delete_cancel))
                    }
                },
            )
        }
    }
}

@Composable
private fun SubscriptionRequiredCard(onOpenPaywall: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(WiccanPaletteColors.Grimoire.CardFill, RoundedCornerShape(8.dp))
            .border(1.dp, WiccanPaletteColors.Grimoire.Gold, RoundedCornerShape(8.dp))
            .padding(18.dp)
            .testTag("coven-subscription-required"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(R.string.coven_subscription_required_title),
            style = MaterialTheme.typography.titleMedium,
            color = WiccanPaletteColors.Grimoire.Gold,
        )
        Text(
            text = stringResource(R.string.coven_subscription_required_body),
            style = MaterialTheme.typography.bodyMedium,
            color = WiccanPaletteColors.Grimoire.Muted,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(WiccanPaletteColors.Grimoire.Gold.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                .border(1.dp, WiccanPaletteColors.Grimoire.Gold, RoundedCornerShape(6.dp))
                .clickable(onClick = onOpenPaywall)
                .padding(14.dp)
                .testTag("coven-open-paywall-button"),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.coven_subscription_open_paywall),
                color = WiccanPaletteColors.Grimoire.Gold,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun GlobalFocusAltarCard(
    isLoading: Boolean,
    focusActive: Boolean,
    focusTitle: String,
    focusSummary: String,
    sparksCount: Int,
    hasIgnited: Boolean,
    isIgniting: Boolean,
    recentActivity: List<CommunityActivityRecord>,
    hasError: Boolean,
    onIgnite: () -> Unit,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(WiccanPaletteColors.Grimoire.CardFill, RoundedCornerShape(8.dp))
            .border(1.dp, WiccanPaletteColors.Grimoire.Border, RoundedCornerShape(8.dp))
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.coven_focus_header),
            style = MaterialTheme.typography.titleMedium,
            color = WiccanPaletteColors.Grimoire.Gold,
        )

        if (isLoading) {
            CircularProgressIndicator(
                color = WiccanPaletteColors.Grimoire.Gold,
                modifier = Modifier.size(28.dp),
            )
        } else if (!focusActive) {
            Text(
                text = stringResource(R.string.coven_focus_inactive_title),
                style = MaterialTheme.typography.headlineSmall,
                color = WiccanPaletteColors.Grimoire.Gold,
            )
            Text(
                text = stringResource(R.string.coven_focus_inactive_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = WiccanPaletteColors.Grimoire.Muted,
            )
            if (hasError) {
                TextButton(onClick = onRetry) {
                    Text(stringResource(R.string.coven_retry_button), color = WiccanPaletteColors.Grimoire.Gold)
                }
            }
        } else {
            Text(
                text = focusTitle.ifBlank { stringResource(R.string.coven_focus_current_title) },
                style = MaterialTheme.typography.headlineSmall,
                color = WiccanPaletteColors.Grimoire.Gold,
            )

            Text(
                text = focusSummary.ifBlank { stringResource(R.string.coven_focus_current_desc) },
                style = MaterialTheme.typography.bodyMedium,
                color = WiccanPaletteColors.Grimoire.Muted,
            )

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
                    modifier = Modifier.testTag("coven-sparks-count"),
                )
            }

            Spacer(Modifier.height(4.dp))

            val buttonBg = if (hasIgnited) {
                WiccanPaletteColors.Grimoire.Border.copy(alpha = 0.3f)
            } else {
                WiccanPaletteColors.Grimoire.Gold.copy(alpha = 0.2f)
            }
            val buttonBorder = if (hasIgnited) {
                WiccanPaletteColors.Grimoire.Border
            } else {
                WiccanPaletteColors.Grimoire.Gold
            }
            val buttonLabel = if (hasIgnited) {
                stringResource(R.string.coven_spark_ignited)
            } else {
                stringResource(R.string.coven_ignite_spark_button)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(color = buttonBg, shape = RoundedCornerShape(6.dp))
                    .border(width = 1.dp, color = buttonBorder, shape = RoundedCornerShape(6.dp))
                    .clickable(enabled = !hasIgnited && !isIgniting, onClick = onIgnite)
                    .padding(14.dp)
                    .testTag("coven-ignite-spark-button"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = buttonLabel,
                    color = WiccanPaletteColors.Grimoire.Gold,
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            if (recentActivity.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.coven_recent_activity_header),
                        style = MaterialTheme.typography.labelMedium,
                        color = WiccanPaletteColors.Grimoire.Gold,
                    )
                    recentActivity.take(5).forEach { item ->
                        Text(
                            text = stringResource(R.string.coven_activity_spark_ignited, item.username),
                            style = MaterialTheme.typography.bodySmall,
                            color = WiccanPaletteColors.Grimoire.Muted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveCandleAltarCard(
    isPlaying: Boolean,
    volume: Float,
    onToggleAudio: () -> Unit,
    onVolumeChange: (Float) -> Unit,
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
            .background(WiccanPaletteColors.Grimoire.CardFill, RoundedCornerShape(8.dp))
            .border(1.dp, WiccanPaletteColors.Grimoire.Border, RoundedCornerShape(8.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(R.string.coven_ambient_candle_title),
            style = MaterialTheme.typography.titleMedium,
            color = WiccanPaletteColors.Grimoire.Gold,
        )

        Box(
            modifier = Modifier
                .size(100.dp)
                .background(WiccanPaletteColors.Grimoire.Background, CircleShape)
                .border(1.dp, WiccanPaletteColors.Grimoire.Border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            val haloColor = WiccanPaletteColors.Grimoire.Gold
            val coreColor = WiccanPaletteColors.Grimoire.Text
            Canvas(modifier = Modifier.size(60.dp)) {
                val center = Offset(size.width / 2, size.height / 2)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            haloColor.copy(alpha = 0.55f * flameScale),
                            haloColor.copy(alpha = 0.25f * flameScale),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = 28.dp.toPx() * flameScale,
                    ),
                    center = center,
                    radius = 28.dp.toPx() * flameScale,
                )
                drawCircle(
                    color = coreColor,
                    center = center,
                    radius = 6.dp.toPx() * flameScale,
                )
            }
        }

        val toggleBg = if (isPlaying) {
            WiccanPaletteColors.Grimoire.Gold.copy(alpha = 0.25f)
        } else {
            WiccanPaletteColors.Grimoire.Border.copy(alpha = 0.2f)
        }
        val toggleLabel = if (isPlaying) {
            stringResource(R.string.coven_ambient_candle_playing)
        } else {
            stringResource(R.string.coven_ambient_candle_muted)
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(toggleBg)
                .border(1.dp, WiccanPaletteColors.Grimoire.Border, RoundedCornerShape(6.dp))
                .clickable(onClick = onToggleAudio)
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .testTag("coven-audio-toggle"),
        ) {
            Text(
                text = toggleLabel,
                color = WiccanPaletteColors.Grimoire.Gold,
                style = MaterialTheme.typography.labelMedium,
            )
        }

        if (isPlaying) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                Text(
                    text = stringResource(R.string.coven_volume_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = WiccanPaletteColors.Grimoire.Muted,
                )
                Slider(
                    value = volume,
                    onValueChange = onVolumeChange,
                    colors = SliderDefaults.colors(
                        thumbColor = WiccanPaletteColors.Grimoire.Gold,
                        activeTrackColor = WiccanPaletteColors.Grimoire.Gold,
                        inactiveTrackColor = WiccanPaletteColors.Grimoire.Border,
                    ),
                    modifier = Modifier.testTag("coven-audio-volume"),
                )
            }
        }
    }
}

@Composable
private fun InteractivePresenceGlobeCard(
    activeSparks: List<AltarPresenceDot>,
    activePresenceCount: Int,
    sampleCapped: Boolean,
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
            .background(WiccanPaletteColors.Grimoire.CardFill, RoundedCornerShape(8.dp))
            .border(1.dp, WiccanPaletteColors.Grimoire.Border, RoundedCornerShape(8.dp))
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

        val presenceLabel = when {
            activePresenceCount <= 0 -> stringResource(R.string.coven_presence_empty)
            sampleCapped -> stringResource(R.string.coven_presence_count_capped, activePresenceCount)
            else -> stringResource(R.string.coven_presence_count, activePresenceCount)
        }
        Text(
            text = presenceLabel,
            style = MaterialTheme.typography.labelMedium,
            color = WiccanPaletteColors.Grimoire.Gold,
            modifier = Modifier.testTag("coven-presence-count"),
        )

        val sphereOuter = WiccanPaletteColors.Grimoire.Background
        val sphereInner = WiccanPaletteColors.Grimoire.CardFill
        val borderColor = WiccanPaletteColors.Grimoire.Border
        val goldColor = WiccanPaletteColors.Grimoire.Gold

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

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(sphereInner, sphereOuter),
                        center = center,
                        radius = radius,
                    ),
                    radius = radius,
                    center = center,
                )

                drawCircle(
                    color = borderColor.copy(alpha = 0.6f),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 1.5f),
                )
                drawOval(
                    color = borderColor.copy(alpha = 0.35f),
                    topLeft = Offset(center.x - radius, center.y - radius * 0.45f),
                    size = Size(radius * 2, radius * 0.9f),
                    style = Stroke(width = 1f),
                )

                activeSparks.forEach { spark ->
                    val angle = spark.baseLng + rotationAngle
                    val x = center.x + radius * cos(angle) * cos(spark.baseLat)
                    val y = center.y + radius * sin(spark.baseLat)
                    val depth = sin(angle)

                    if (depth >= -0.2f) {
                        val sparkAlpha = ((depth + 0.2f) / 1.2f) * pulseAlpha
                        drawCircle(
                            color = goldColor.copy(alpha = sparkAlpha * 0.45f),
                            radius = 7.dp.toPx(),
                            center = Offset(x, y),
                        )
                        drawCircle(
                            color = goldColor.copy(alpha = sparkAlpha),
                            radius = 3.dp.toPx(),
                            center = Offset(x, y),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CovenCommunityForumCard(
    posts: List<ForumPostRecord>,
    hasMore: Boolean,
    isLoading: Boolean,
    isPosting: Boolean,
    newPostText: String,
    onPostTextChange: (String) -> Unit,
    onSubmitPost: () -> Unit,
    onLoadMore: () -> Unit,
    onDeleteOwnPost: (String) -> Unit,
    onReportPost: (String) -> Unit,
    onBlockPostAuthor: (ForumPostRecord) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(WiccanPaletteColors.Grimoire.CardFill, RoundedCornerShape(8.dp))
            .border(1.dp, WiccanPaletteColors.Grimoire.Border, RoundedCornerShape(8.dp))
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

        OutlinedTextField(
            value = newPostText,
            onValueChange = onPostTextChange,
            placeholder = {
                Text(
                    text = stringResource(R.string.coven_forum_post_hint),
                    color = WiccanPaletteColors.Grimoire.Muted,
                )
            },
            modifier = Modifier.fillMaxWidth().testTag("coven-forum-input"),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = WiccanPaletteColors.Grimoire.Gold,
                unfocusedBorderColor = WiccanPaletteColors.Grimoire.Border,
                focusedTextColor = WiccanPaletteColors.Grimoire.Gold,
                unfocusedTextColor = WiccanPaletteColors.Grimoire.Gold,
            ),
        )

        Box(
            modifier = Modifier
                .align(Alignment.End)
                .background(WiccanPaletteColors.Grimoire.Gold.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                .border(1.dp, WiccanPaletteColors.Grimoire.Gold, RoundedCornerShape(6.dp))
                .clickable(enabled = !isPosting && newPostText.isNotBlank(), onClick = onSubmitPost)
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

        if (isLoading && posts.isEmpty()) {
            Text(
                text = stringResource(R.string.coven_forum_loading),
                style = MaterialTheme.typography.bodySmall,
                color = WiccanPaletteColors.Grimoire.Muted,
            )
        } else if (posts.isEmpty()) {
            Text(
                text = stringResource(R.string.coven_forum_empty),
                style = MaterialTheme.typography.bodySmall,
                color = WiccanPaletteColors.Grimoire.Muted,
                modifier = Modifier.testTag("coven-forum-empty"),
            )
        } else {
            val justNowLabel = stringResource(R.string.coven_just_now)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                posts.forEach { post ->
                    ForumPostCard(
                        post = post,
                        justNowLabel = justNowLabel,
                        onDeleteOwnPost = { onDeleteOwnPost(post.id) },
                        onReportPost = { onReportPost(post.id) },
                        onBlockAuthor = { onBlockPostAuthor(post) },
                    )
                }
            }
            if (hasMore) {
                TextButton(
                    onClick = onLoadMore,
                    enabled = !isLoading,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(
                        text = stringResource(R.string.coven_forum_load_more),
                        color = WiccanPaletteColors.Grimoire.Gold,
                    )
                }
            }
        }
    }
}

@Composable
private fun ForumPostCard(
    post: ForumPostRecord,
    justNowLabel: String,
    onDeleteOwnPost: () -> Unit,
    onReportPost: () -> Unit,
    onBlockAuthor: () -> Unit,
) {
    val relativeTime = remember(post.createdAtMillis, justNowLabel) {
        val now = System.currentTimeMillis()
        if (post.createdAtMillis <= 0L || (now - post.createdAtMillis) < 60_000L) {
            justNowLabel
        } else {
            DateUtils.getRelativeTimeSpanString(
                post.createdAtMillis,
                now,
                DateUtils.MINUTE_IN_MILLIS,
                DateUtils.FORMAT_ABBREV_RELATIVE,
            ).toString()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = WiccanPaletteColors.Grimoire.Background.copy(alpha = 0.6f),
                shape = RoundedCornerShape(6.dp),
            )
            .border(1.dp, WiccanPaletteColors.Grimoire.Border.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
            .padding(10.dp)
            .testTag("coven-forum-post-${post.id}"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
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
                text = relativeTime,
                style = MaterialTheme.typography.labelSmall,
                color = WiccanPaletteColors.Grimoire.Muted.copy(alpha = 0.7f),
            )
        }
        Text(
            text = post.message,
            style = MaterialTheme.typography.bodySmall,
            color = WiccanPaletteColors.Grimoire.Text,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (post.isOwnPost) {
                Text(
                    text = stringResource(R.string.coven_forum_delete_post),
                    style = MaterialTheme.typography.labelSmall,
                    color = WiccanPaletteColors.Grimoire.Muted,
                    modifier = Modifier
                        .clickable(onClick = onDeleteOwnPost)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("coven-forum-delete-${post.id}"),
                )
            } else {
                Text(
                    text = stringResource(R.string.coven_forum_report_post),
                    style = MaterialTheme.typography.labelSmall,
                    color = WiccanPaletteColors.Grimoire.Muted,
                    modifier = Modifier
                        .clickable(onClick = onReportPost)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("coven-forum-report-${post.id}"),
                )
                Text(
                    text = stringResource(R.string.coven_forum_block_user),
                    style = MaterialTheme.typography.labelSmall,
                    color = WiccanPaletteColors.Grimoire.Muted,
                    modifier = Modifier
                        .clickable(onClick = onBlockAuthor)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("coven-forum-block-${post.id}"),
                )
            }
        }
    }
}

@Composable
private fun ReportPostDialog(
    onSelectReason: (CommunityReportReason) -> Unit,
    onDismiss: () -> Unit,
) {
    val options = listOf(
        CommunityReportReason.HARASSMENT to R.string.coven_forum_report_reason_harassment,
        CommunityReportReason.HATE_SPEECH to R.string.coven_forum_report_reason_hate_speech,
        CommunityReportReason.SPAM to R.string.coven_forum_report_reason_spam,
        CommunityReportReason.UNSAFE_ADVICE to R.string.coven_forum_report_reason_unsafe_advice,
        CommunityReportReason.OTHER to R.string.coven_forum_report_reason_other,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.coven_forum_report_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { (reason, labelRes) ->
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectReason(reason) }
                            .padding(vertical = 8.dp),
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.settings_delete_cancel))
            }
        },
    )
}

@Composable
private fun PrivacyDisclosureCard() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(WiccanPaletteColors.Grimoire.CardFill.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
            .border(1.dp, WiccanPaletteColors.Grimoire.Border.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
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
