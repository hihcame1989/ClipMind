package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ClipRenderStatus
import com.example.data.GeneratedClip
import com.example.data.ProjectStatus
import com.example.data.UiState
import com.example.data.VideoProject
import com.example.ui.components.ClipMindFooter
import com.example.ui.components.ExtractedClipCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.LocalClipMindGradients

@Composable
fun ProjectsScreen(
    strings: AppStrings,
    projectsState: UiState<List<VideoProject>>,
    selectedProjectId: String?,
    clipsState: UiState<List<GeneratedClip>>,
    attachedSourceUri: Uri? = null,
    onAttachSourceVideo: (projectId: String, uri: Uri) -> Unit = { _, _ -> },
    onSelectProject: (String?) -> Unit,
    onDeleteProject: (String) -> Unit,
    onOpenWorkspace: () -> Unit,
    onPreviewClip: (GeneratedClip) -> Unit,
    onDownloadClip: (GeneratedClip) -> Unit,
    onShowMessage: (String) -> Unit,
    hasMoreProjects: Boolean = false,
    isLoadingMoreProjects: Boolean = false,
    onLoadMoreProjects: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val gradients = LocalClipMindGradients.current
    val clipboard = LocalClipboardManager.current

    val selectedProject = if (projectsState is UiState.Success && selectedProjectId != null) {
        projectsState.data.firstOrNull { it.id == selectedProjectId }
    } else {
        null
    }

    if (selectedProject != null) {
        BackHandler { onSelectProject(null) }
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
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 16.dp, vertical = 20.dp)
            ) {
                if (selectedProject != null) {
                    // Project Detail Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = { onSelectProject(null) },
                                modifier = Modifier.testTag("project_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = strings.backLabel
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedProject.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${selectedProject.parsedPlatform.label} · ${selectedProject.clipCount} ${strings.clipsCountLabel} · ${selectedProject.targetDurationSec}${strings.secondsUnit}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = { onDeleteProject(selectedProject.id) },
                            modifier = Modifier.testTag("project_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = strings.deleteProjectBtn,
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    if (selectedProject.summary.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = selectedProject.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }

                    val projectVideoPicker = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.PickVisualMedia()
                    ) { uri: Uri? ->
                        if (uri != null) {
                            onAttachSourceVideo(selectedProject.id, uri)
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    if (attachedSourceUri != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = gradients.successAccent.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, gradients.successAccent.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.VideoFile,
                                        contentDescription = null,
                                        tint = gradients.successAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = strings.realVideoSelectedBadge,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = gradients.successAccent
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        projectVideoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("project_change_source_video_button")
                                ) {
                                    Text(
                                        text = strings.changeVideoBtn,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = strings.noLocalVideoHint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        projectVideoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("project_pick_source_video_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VideoLibrary,
                                        contentDescription = strings.pickRealVideoBtn,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.pickRealVideoBtn)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    when (clipsState) {
                        is UiState.Loading, is UiState.Idle -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 40.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }

                        is UiState.Error -> {
                            Text(
                                text = clipsState.message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        is UiState.Success -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                clipsState.data.forEachIndexed { idx, clip ->
                                    val renderLabel = when {
                                        attachedSourceUri != null -> strings.realVideoSelectedBadge
                                        clip.parsedRenderStatus == ClipRenderStatus.AI_READY -> strings.clipAiReady
                                        clip.parsedRenderStatus == ClipRenderStatus.RENDERING -> strings.clipRendering
                                        else -> strings.clipMp4Ready
                                    }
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
                                        renderStatusLabel = renderLabel,
                                        strings = strings,
                                        onPreview = { onPreviewClip(clip) },
                                        onDownload = { onDownloadClip(clip) },
                                        onCopyTags = {
                                            clipboard.setText(
                                                AnnotatedString(clip.hashtags.joinToString(" "))
                                            )
                                            onShowMessage(strings.copiedMsg)
                                        }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Projects List Header
                    Text(
                        text = strings.projectsTitle,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = strings.projectsSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(18.dp))

                    when (projectsState) {
                        is UiState.Loading, is UiState.Idle -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }

                        is UiState.Error -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = projectsState.message,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }

                        is UiState.Success -> {
                            if (projectsState.data.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(32.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.img_mascot_empty),
                                            contentDescription = strings.emptyProjectsTitle,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(164.dp)
                                                .clip(RoundedCornerShape(24.dp))
                                                .border(1.dp, gradients.cardBorderGradient, RoundedCornerShape(24.dp))
                                        )
                                        Spacer(Modifier.height(16.dp))
                                        Text(
                                            text = strings.emptyProjectsTitle,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = strings.emptyProjectsSubtitle,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(Modifier.height(18.dp))
                                        GradientPrimaryButton(
                                            text = strings.createFirstProject,
                                            onClick = onOpenWorkspace,
                                            modifier = Modifier
                                                .widthIn(min = 200.dp)
                                                .testTag("empty_create_project_button")
                                        )
                                    }
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    projectsState.data.forEachIndexed { idx, project ->
                                        val statusLabel = when (project.parsedStatus) {
                                            ProjectStatus.ANALYZING -> strings.statusAnalyzing
                                            ProjectStatus.PROCESSING_API -> strings.statusProcessingApi
                                            ProjectStatus.COMPLETED -> strings.statusCompleted
                                            ProjectStatus.FAILED -> strings.statusFailed
                                        }
                                        val statusColor = when (project.parsedStatus) {
                                            ProjectStatus.COMPLETED -> gradients.successAccent
                                            ProjectStatus.FAILED -> MaterialTheme.colorScheme.error
                                            else -> MaterialTheme.colorScheme.secondary
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(20.dp))
                                                .border(
                                                    1.dp,
                                                    MaterialTheme.colorScheme.outlineVariant,
                                                    RoundedCornerShape(20.dp)
                                                )
                                                .clickable { onSelectProject(project.id) }
                                                .testTag("project_card_$idx")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(16.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(52.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(gradients.brandSubtleGradient),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.PlayCircle,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(28.dp)
                                                    )
                                                }
                                                Spacer(Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = project.title,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Spacer(Modifier.height(3.dp))
                                                    Text(
                                                        text = "${project.parsedPlatform.label} · ${project.clipCount} ${strings.clipsCountLabel} · ${project.targetDurationSec}${strings.secondsUnit}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Spacer(Modifier.height(6.dp))
                                                    Surface(
                                                        shape = RoundedCornerShape(999.dp),
                                                        color = statusColor.copy(alpha = 0.15f)
                                                    ) {
                                                        Text(
                                                            text = statusLabel,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = statusColor,
                                                            modifier = Modifier.padding(
                                                                horizontal = 8.dp,
                                                                vertical = 3.dp
                                                            )
                                                        )
                                                    }
                                                }
                                                IconButton(
                                                    onClick = { onDeleteProject(project.id) },
                                                    modifier = Modifier.testTag("project_list_delete_$idx")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Delete,
                                                        contentDescription = strings.deleteProjectBtn,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (hasMoreProjects) {
                                        Spacer(Modifier.height(4.dp))
                                        OutlinedButton(
                                            onClick = onLoadMoreProjects,
                                            enabled = !isLoadingMoreProjects,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("projects_load_more_button")
                                        ) {
                                            if (isLoadingMoreProjects) {
                                                CircularProgressIndicator(
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                            }
                                            Text(text = strings.loadMoreProjectsBtn)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                ClipMindFooter(strings = strings)
            }
        }
    }
}
