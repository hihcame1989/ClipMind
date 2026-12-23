package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DAILY_PROJECT_LIMIT
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.effectiveQuotaUsed
import com.example.data.formatSeconds
import com.example.media.LocalVideoInfo
import com.example.media.RealVideoClipper
import com.example.ui.components.ClipMindFooter
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.QuotaProgressCard
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.LocalClipMindGradients
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkspaceScreen(
    strings: AppStrings,
    profile: UserProfile?,
    actionState: UiState<String>,
    selectedLocalVideo: LocalVideoInfo? = null,
    onLocalVideoSelected: (LocalVideoInfo?) -> Unit = {},
    onCreateProject: (url: String, hint: String, clipCount: Int, durationSec: Int, localVideo: LocalVideoInfo?) -> Unit,
    onOpenPricing: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gradients = LocalClipMindGradients.current
    var url by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf("") }
    var clipCount by remember { mutableFloatStateOf(4f) }
    var durationSec by remember { mutableIntStateOf(45) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var localThumb by remember { mutableStateOf<Bitmap?>(null) }

    val pickVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val res = RealVideoClipper.inspectVideo(context, uri)
                res.onSuccess { info ->
                    onLocalVideoSelected(info)
                    validationError = null
                    if (info.durationSec in 1L..44L) {
                        durationSec = (info.durationSec / 2L).coerceAtLeast(5L).toInt()
                    }
                }
            }
        }
    }

    LaunchedEffect(selectedLocalVideo?.uri) {
        localThumb = selectedLocalVideo?.uri?.let { uri ->
            RealVideoClipper.extractThumbnail(context, uri, 1L)
        }
    }

    val usedToday = effectiveQuotaUsed(profile)
    val quotaExhausted = usedToday >= DAILY_PROJECT_LIMIT
    val durationPresets = listOf(15, 30, 45, 60, 90)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(gradients.heroGlowGradient),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .padding(horizontal = 16.dp, vertical = 20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MovieCreation,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = strings.workspaceTitle,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = strings.workspaceSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(14.dp))

                // Friendly Cartoon AI Director Welcome Banner
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, gradients.cardBorderGradient),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_mascot_workspace),
                            contentDescription = strings.mascotTipTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(84.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.mascotTipTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = strings.mascotTipBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Daily UTC Quota Meter
                QuotaProgressCard(usedToday = usedToday, strings = strings)

                if (quotaExhausted) {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = strings.quotaExhaustedTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = strings.quotaExhaustedBody,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                // Main Studio Composer Card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, gradients.cardBorderGradient, RoundedCornerShape(22.dp))
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        // Zero-permission real local video picker card
                        LocalVideoPickerCard(
                            selectedVideo = selectedLocalVideo,
                            thumbnail = localThumb,
                            strings = strings,
                            onPickClick = {
                                pickVideoLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            onClearClick = { onLocalVideoSelected(null) },
                            testTagPrefix = "workspace"
                        )

                        Spacer(Modifier.height(14.dp))

                        OutlinedTextField(
                            value = url,
                            onValueChange = {
                                url = it
                                validationError = null
                            },
                            label = { Text(strings.pasteUrlLabel) },
                            placeholder = { Text(strings.urlPlaceholder) },
                            leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                            singleLine = true,
                            isError = validationError != null,
                            supportingText = validationError?.let { err -> { Text(err) } },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("workspace_url_input")
                        )

                        Spacer(Modifier.height(12.dp))

                        OutlinedTextField(
                            value = hint,
                            onValueChange = { hint = it },
                            label = { Text(strings.topicHintLabel) },
                            placeholder = { Text(strings.topicHintPlaceholder) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("workspace_hint_input")
                        )

                        Spacer(Modifier.height(18.dp))

                        // Clip Count (1 to 10)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.clipCountLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "${clipCount.toInt()} ${strings.clipsCountLabel}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Slider(
                            value = clipCount,
                            onValueChange = { clipCount = it },
                            valueRange = 1f..10f,
                            steps = 8,
                            modifier = Modifier.testTag("workspace_clip_count_slider")
                        )

                        Spacer(Modifier.height(14.dp))

                        // Target Duration in Seconds
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${strings.clipDurationLabel}: $durationSec ${strings.secondsUnit}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            durationPresets.forEach { preset ->
                                FilterChip(
                                    selected = durationSec == preset,
                                    onClick = { durationSec = preset },
                                    label = { Text("$preset ${strings.secondsUnit}") },
                                    modifier = Modifier.testTag("duration_chip_$preset")
                                )
                            }
                        }

                        Spacer(Modifier.height(18.dp))

                        if (actionState is UiState.Error) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                            ) {
                                Text(
                                    text = actionState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        GradientPrimaryButton(
                            text = if (actionState is UiState.Loading) strings.analyzingMsg else strings.startProjectBtn,
                            icon = Icons.Rounded.AutoAwesome,
                            enabled = !quotaExhausted && profile != null,
                            isLoading = actionState is UiState.Loading,
                            onClick = {
                                val trimmed = url.trim()
                                val hasValidUrl = trimmed.startsWith("http://") || trimmed.startsWith("https://")
                                if (!hasValidUrl && selectedLocalVideo == null) {
                                    validationError = strings.invalidUrlError
                                } else {
                                    onCreateProject(
                                        trimmed,
                                        hint.trim(),
                                        clipCount.toInt(),
                                        durationSec,
                                        selectedLocalVideo
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("workspace_start_project_button")
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // External Video API Architecture Note
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudSync,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = strings.apiArchitectureNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (profile?.planStatus != "LIFETIME") {
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        onClick = onOpenPricing,
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("workspace_upgrade_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.upgradeToLifetimeBtn,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = strings.lifetimePrice,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                ClipMindFooter(strings = strings)
            }
        }
    }
}

@Composable
fun LocalVideoPickerCard(
    selectedVideo: LocalVideoInfo?,
    thumbnail: Bitmap?,
    strings: AppStrings,
    onPickClick: () -> Unit,
    onClearClick: () -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    val gradients = LocalClipMindGradients.current
    if (selectedVideo == null) {
        Surface(
            onClick = onPickClick,
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = modifier
                .fillMaxWidth()
                .testTag("${testTagPrefix}_pick_video_card")
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VideoLibrary,
                        contentDescription = strings.pickRealVideoBtn,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.pickRealVideoBtn,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = strings.realVideoSelectedBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    } else {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = gradients.successAccent.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, gradients.successAccent.copy(alpha = 0.5f)),
            modifier = modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (thumbnail != null) {
                        Image(
                            bitmap = thumbnail.asImageBitmap(),
                            contentDescription = selectedVideo.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = gradients.successAccent.copy(alpha = 0.2f),
                            modifier = Modifier.size(64.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VideoFile,
                                contentDescription = selectedVideo.displayName,
                                tint = gradients.successAccent,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.realVideoSelectedBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = gradients.successAccent
                        )
                        Text(
                            text = selectedVideo.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val resLabel = if (selectedVideo.width > 0 && selectedVideo.height > 0) {
                            "${selectedVideo.width}×${selectedVideo.height} · "
                        } else ""
                        Text(
                            text = "$resLabel${formatSeconds(selectedVideo.durationSec)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = onClearClick,
                        modifier = Modifier.testTag("${testTagPrefix}_clear_video_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.closeBtn
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onPickClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("${testTagPrefix}_change_video_button")
                ) {
                    Text(strings.changeVideoBtn)
                }
            }
        }
    }
}
