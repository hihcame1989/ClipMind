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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AiClipDraft
import com.example.data.AiVideoAnalysis
import com.example.data.UiState
import com.example.media.LocalVideoInfo
import com.example.media.RealVideoClipper
import com.example.ui.components.ClipMindFooter
import com.example.ui.components.ExtractedClipCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.LocalClipMindGradients
import kotlinx.coroutines.launch

@Composable
fun DemoScreen(
    strings: AppStrings,
    demoState: UiState<AiVideoAnalysis>,
    selectedLocalVideo: LocalVideoInfo? = null,
    onLocalVideoSelected: (LocalVideoInfo?) -> Unit = {},
    onRunDemo: (url: String, hint: String) -> Unit,
    onSignInToSave: () -> Unit,
    onOpenPricing: () -> Unit = onSignInToSave,
    onShowMessage: (String) -> Unit,
    onPreviewDraft: (AiClipDraft) -> Unit = {},
    onExportDraft: (AiClipDraft) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gradients = LocalClipMindGradients.current
    val clipboard = LocalClipboardManager.current
    var url by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var localThumb by remember { mutableStateOf<Bitmap?>(null) }
    var showLockedDialog by remember { mutableStateOf(false) }

    val pickVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val res = RealVideoClipper.inspectVideo(context, uri)
                res.onSuccess { info ->
                    onLocalVideoSelected(info)
                    validationError = null
                }
            }
        }
    }

    LaunchedEffect(selectedLocalVideo?.uri) {
        localThumb = selectedLocalVideo?.uri?.let { uri ->
            RealVideoClipper.extractThumbnail(context, uri, 1L)
        }
    }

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
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = gradients.successAccent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, gradients.successAccent.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LockOpen,
                            contentDescription = null,
                            tint = gradients.successAccent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = strings.demoBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = gradients.successAccent
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = strings.demoTitle,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = strings.demoSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(16.dp))

                // Quick sample thumbnails
                Text(
                    text = strings.samplePromptTitle,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SampleVideoCard(
                        imageRes = R.drawable.img_thumb_podcast,
                        label = strings.sampleUrlLabel1,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("demo_sample_podcast"),
                        onClick = {
                            url = "https://www.youtube.com/watch?v=clipmind-startup-podcast"
                            hint = strings.sampleUrlLabel1
                            validationError = null
                        }
                    )
                    SampleVideoCard(
                        imageRes = R.drawable.img_thumb_creator,
                        label = strings.sampleUrlLabel2,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("demo_sample_tech"),
                        onClick = {
                            url = "https://www.youtube.com/watch?v=clipmind-ai-tech-review"
                            hint = strings.sampleUrlLabel2
                            validationError = null
                        }
                    )
                }

                Spacer(Modifier.height(16.dp))

                // Input card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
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
                            testTagPrefix = "demo"
                        )

                        Spacer(Modifier.height(12.dp))

                        OutlinedTextField(
                            value = url,
                            onValueChange = {
                                url = it
                                validationError = null
                            },
                            label = { Text(strings.pasteUrlLabel) },
                            placeholder = { Text(strings.urlPlaceholder) },
                            leadingIcon = {
                                Icon(Icons.Outlined.Link, contentDescription = null)
                            },
                            singleLine = true,
                            isError = validationError != null,
                            supportingText = validationError?.let { err -> { Text(err) } },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("demo_url_input")
                        )

                        Spacer(Modifier.height(10.dp))

                        OutlinedTextField(
                            value = hint,
                            onValueChange = { hint = it },
                            label = { Text(strings.topicHintLabel) },
                            placeholder = { Text(strings.topicHintPlaceholder) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("demo_hint_input")
                        )

                        Spacer(Modifier.height(14.dp))

                        GradientPrimaryButton(
                            text = strings.generateDemoBtn,
                            icon = Icons.Outlined.AutoAwesome,
                            isLoading = demoState is UiState.Loading,
                            onClick = {
                                val trimmed = url.trim()
                                val hasValidUrl = trimmed.startsWith("http://") || trimmed.startsWith("https://")
                                if (!hasValidUrl && selectedLocalVideo == null) {
                                    validationError = strings.invalidUrlError
                                } else {
                                    onRunDemo(trimmed, hint.trim())
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("demo_generate_button")
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                when (demoState) {
                    is UiState.Idle -> {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, gradients.cardBorderGradient),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_mascot_workspace),
                                    contentDescription = strings.mascotTipTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.demoNoticeNoLogin,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = strings.mascotTipBody,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    is UiState.Loading -> {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, gradients.cardBorderGradient),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = strings.analyzingMsg,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    is UiState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = demoState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Spacer(Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = {
                                        if (url.trim().startsWith("http") || selectedLocalVideo != null) {
                                            onRunDemo(url.trim(), hint.trim())
                                        }
                                    },
                                    modifier = Modifier.testTag("demo_retry_button")
                                ) {
                                    Text(strings.retryBtn)
                                }
                            }
                        }
                    }

                    is UiState.Success -> {
                        val analysis = demoState.data
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, gradients.cardBorderGradient),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = analysis.projectTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                if (analysis.summary.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = analysis.summary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        // Prominent notice that Free Demo shows timestamps only
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = strings.demoLockedNoticeBadge,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            analysis.clips.forEachIndexed { idx, clip ->
                                ExtractedClipCard(
                                    index = idx,
                                    title = clip.title,
                                    hookText = clip.hookText,
                                    startTimeSec = clip.startTimeSec,
                                    endTimeSec = clip.endTimeSec,
                                    durationSec = clip.durationSec,
                                    viralScore = clip.viralScore,
                                    viralReason = clip.viralReason,
                                    hashtags = clip.hashtags,
                                    platforms = clip.platforms,
                                    renderStatusLabel = strings.demoLockedNoticeBadge.substringBefore("(").trim(),
                                    strings = strings,
                                    isMediaLocked = true,
                                    onPreview = { showLockedDialog = true },
                                    onDownload = { showLockedDialog = true },
                                    onCopyTags = {
                                        clipboard.setText(AnnotatedString(clip.hashtags.joinToString(" ")))
                                        onShowMessage(strings.copiedMsg)
                                    }
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        GradientPrimaryButton(
                            text = strings.demoUnlockCta,
                            onClick = onOpenPricing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("demo_unlock_button")
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                ClipMindFooter(strings = strings)
            }
        }
    }

    if (showLockedDialog) {
        AlertDialog(
            onDismissRequest = { showLockedDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = strings.demoLockedDialogTitle,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = strings.demoLockedDialogBody,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                GradientPrimaryButton(
                    text = strings.demoLockedUpgradeCta,
                    onClick = {
                        showLockedDialog = false
                        onOpenPricing()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("demo_locked_upgrade_button")
                )
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            showLockedDialog = false
                            onSignInToSave()
                        },
                        modifier = Modifier.testTag("demo_locked_signin_button")
                    ) {
                        Text(strings.demoLockedSignInCta)
                    }
                    TextButton(onClick = { showLockedDialog = false }) {
                        Text(strings.closeBtn)
                    }
                }
            }
        )
    }
}

@Composable
private fun SampleVideoCard(
    imageRes: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(92.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Image(
            painter = painterResource(id = imageRes),
            contentDescription = label,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0xCC090D16))
                    )
                )
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
        )
    }
}
