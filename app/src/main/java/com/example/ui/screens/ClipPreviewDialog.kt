package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.formatSeconds
import com.example.media.LocalMp4Exporter
import com.example.media.Mp4ExportSpec
import com.example.media.RealVideoClipper
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.ViralScoreBadge
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.LocalClipMindGradients
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

data class ClipPreviewPayload(
    val title: String,
    val hookText: String,
    val transcriptExcerpt: String,
    val startTimeSec: Long,
    val endTimeSec: Long,
    val durationSec: Long,
    val viralScore: Long,
    val hashtags: List<String>,
    val videoDownloadUrl: String = "",
    val sourceVideoUri: Uri? = null,
    val autoStartExport: Boolean = false
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClipPreviewDialog(
    payload: ClipPreviewPayload,
    strings: AppStrings,
    isRtl: Boolean,
    onDismiss: () -> Unit,
    onDownloadExternalUrl: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    onSourceVideoAttached: (Uri) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gradients = LocalClipMindGradients.current

    var activeSourceUri by remember(payload.sourceVideoUri) { mutableStateOf(payload.sourceVideoUri) }
    var thumbnailBitmap by remember { mutableStateOf<Bitmap?>(null) }

    var playing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    var isProcessing by remember { mutableStateOf(false) }
    var processingLabel by remember { mutableStateOf(strings.cuttingRealVideoLabel) }
    var exportProgress by remember { mutableFloatStateOf(0f) }
    var exportedFile by remember { mutableStateOf<File?>(null) }
    var exportedIsRealCut by remember { mutableStateOf(false) }
    var exportError by remember { mutableStateOf<String?>(null) }
    var savedToGallery by remember { mutableStateOf(false) }

    // Reference to active VideoView for cleanup
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

    val pickVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            activeSourceUri = uri
            exportedFile = null
            exportedIsRealCut = false
            exportError = null
            savedToGallery = false
            playing = false
            onSourceVideoAttached(uri)
        }
    }

    LaunchedEffect(activeSourceUri, payload.startTimeSec) {
        thumbnailBitmap = activeSourceUri?.let { uri ->
            RealVideoClipper.extractThumbnail(context, uri, payload.startTimeSec)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
        }
    }

    val saveAsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("video/mp4")
    ) { destUri: Uri? ->
        val file = exportedFile
        if (destUri != null && file != null && file.exists()) {
            scope.launch {
                val res = LocalMp4Exporter.copyToDocumentUri(context, file, destUri)
                res.fold(
                    onSuccess = {
                        savedToGallery = true
                        onShowMessage(strings.mp4SavedGalleryMsg)
                    },
                    onFailure = {
                        onShowMessage(strings.mp4SaveFailedMsg)
                    }
                )
            }
        }
    }

    val startRealVideoCut: (Uri) -> Unit = { sourceUri ->
        if (!isProcessing) {
            isProcessing = true
            processingLabel = strings.cuttingRealVideoLabel
            exportError = null
            exportProgress = 0.02f
            savedToGallery = false
            playing = false
            scope.launch {
                val result = RealVideoClipper.trimVideoSegment(
                    context = context,
                    sourceUri = sourceUri,
                    startTimeSec = payload.startTimeSec,
                    endTimeSec = payload.endTimeSec,
                    title = payload.title,
                    onProgress = { p -> exportProgress = p }
                )
                isProcessing = false
                result.fold(
                    onSuccess = { file ->
                        exportedFile = file
                        exportedIsRealCut = true
                        exportProgress = 1f
                        playing = true
                    },
                    onFailure = { err ->
                        exportError = err.localizedMessage ?: strings.mp4SaveFailedMsg
                    }
                )
            }
        }
    }

    val startHookCardExport: () -> Unit = {
        if (!isProcessing) {
            isProcessing = true
            processingLabel = strings.mp4ExportingLabel
            exportError = null
            exportProgress = 0.02f
            savedToGallery = false
            playing = false
            scope.launch {
                val spec = Mp4ExportSpec(
                    title = payload.title,
                    hookText = payload.hookText,
                    transcriptExcerpt = payload.transcriptExcerpt,
                    startTimeSec = payload.startTimeSec,
                    endTimeSec = payload.endTimeSec,
                    durationSec = payload.durationSec,
                    viralScore = payload.viralScore,
                    hashtags = payload.hashtags,
                    isRtl = isRtl
                )
                val result = LocalMp4Exporter.exportClipToCacheMp4(
                    context = context,
                    spec = spec,
                    onProgress = { p -> exportProgress = p }
                )
                isProcessing = false
                result.fold(
                    onSuccess = { file ->
                        exportedFile = file
                        exportedIsRealCut = false
                        exportProgress = 1f
                        playing = true
                    },
                    onFailure = { err ->
                        exportError = err.localizedMessage ?: strings.mp4SaveFailedMsg
                    }
                )
            }
        }
    }

    LaunchedEffect(payload.autoStartExport, activeSourceUri) {
        if (payload.autoStartExport && exportedFile == null && !isProcessing) {
            val uri = activeSourceUri
            if (uri != null) {
                startRealVideoCut(uri)
            }
        }
    }

    val playableUri: Uri? = remember(exportedFile, activeSourceUri, playing) {
        when {
            exportedFile != null && exportedFile!!.exists() -> Uri.fromFile(exportedFile)
            playing && activeSourceUri != null -> activeSourceUri
            else -> null
        }
    }

    LaunchedEffect(playing, playableUri, payload.durationSec) {
        if (playableUri == null) {
            while (playing) {
                delay(100L)
                progress = (progress + (0.1f / payload.durationSec.coerceAtLeast(10L).toFloat()))
                    .let { if (it >= 1f) 0f else it }
            }
        }
    }

    val hasDirectHttpVideo = payload.videoDownloadUrl.startsWith("http://") ||
        payload.videoDownloadUrl.startsWith("https://")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, gradients.cardBorderGradient)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.clipmind_logo_fg),
                            contentDescription = strings.appName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Text(
                            text = payload.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("preview_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.closeBtn
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Real video player OR real frame thumbnail preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF0E1326))
                ) {
                    if (playableUri != null) {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    val controller = MediaController(ctx)
                                    controller.setAnchorView(this)
                                    setMediaController(controller)
                                    setOnPreparedListener { mp ->
                                        mp.isLooping = true
                                        if (exportedFile == null) {
                                            val startMs = (payload.startTimeSec * 1000L).toInt().coerceAtLeast(0)
                                            if (startMs < mp.duration) {
                                                seekTo(startMs)
                                            }
                                        }
                                        start()
                                    }
                                    videoViewRef = this
                                }
                            },
                            update = { view ->
                                val currentTag = view.tag as? String
                                val targetTag = playableUri.toString()
                                if (currentTag != targetTag) {
                                    view.tag = targetTag
                                    view.setVideoURI(playableUri)
                                }
                                if (playing && !view.isPlaying) {
                                    runCatching { view.start() }
                                } else if (!playing && view.isPlaying) {
                                    runCatching { view.pause() }
                                }
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("preview_real_video_player")
                        )

                        // Top overlay badges above real playback
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xCC0E1326)
                            ) {
                                Text(
                                    text = if (exportedIsRealCut) {
                                        "MP4 · ${formatSeconds(payload.startTimeSec)} – ${formatSeconds(payload.endTimeSec)}"
                                    } else {
                                        "${formatSeconds(payload.startTimeSec)} – ${formatSeconds(payload.endTimeSec)}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            ViralScoreBadge(score = payload.viralScore)
                        }
                    } else {
                        val bmp = thumbnailBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = payload.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.img_mascot_workspace),
                                contentDescription = payload.title,
                                contentScale = ContentScale.Crop,
                                alpha = 0.45f,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color(0x660E1326),
                                            Color(0x551E1B4B),
                                            Color(0xCC0E1326)
                                        )
                                    )
                                )
                        )

                        Row(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xCC1E293B)
                            ) {
                                Text(
                                    text = "${formatSeconds(payload.startTimeSec)} – ${formatSeconds(payload.endTimeSec)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            ViralScoreBadge(score = payload.viralScore)
                        }

                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xCC6D28D9),
                                border = BorderStroke(1.dp, Color(0x8838BDF8))
                            ) {
                                Text(
                                    text = payload.hookText,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            Surface(
                                onClick = { playing = !playing },
                                shape = CircleShape,
                                color = Color(0xEEFFFFFF),
                                modifier = Modifier
                                    .size(54.dp)
                                    .testTag("preview_play_pause_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (playing) "Pause" else "Play",
                                        tint = Color(0xFF0E1326),
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(14.dp)
                        ) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = Color(0xFF8B5CF6),
                                trackColor = Color(0x55FFFFFF),
                                strokeCap = StrokeCap.Round
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Real source video badge / picker shortcut when a video is already attached
                if (activeSourceUri != null && !isProcessing) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = gradients.successAccent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, gradients.successAccent.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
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
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = strings.realVideoSelectedBadge,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = gradients.successAccent
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    pickVideoLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("preview_change_video_button")
                            ) {
                                Text(
                                    text = strings.changeVideoBtn,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                Text(
                    text = strings.transcriptLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = payload.transcriptExcerpt,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    payload.hashtags.forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Export / Real Video Cutting Controls
                when {
                    isProcessing -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = processingLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${(exportProgress * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { exportProgress.coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                    strokeCap = StrokeCap.Round
                                )
                            }
                        }
                    }

                    exportedFile != null -> {
                        val file = exportedFile!!
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = gradients.successAccent.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, gradients.successAccent.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = gradients.successAccent
                                    )
                                    Column {
                                        Text(
                                            text = if (exportedIsRealCut) {
                                                strings.realClipReadyTitle
                                            } else {
                                                strings.mp4ReadyTitle
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = gradients.successAccent
                                        )
                                        val sizeKb = (file.length() / 1024L).coerceAtLeast(1L)
                                        val sizeLabel = if (sizeKb >= 1024L) {
                                            String.format("%.1f MB", sizeKb / 1024f)
                                        } else {
                                            "$sizeKb KB"
                                        }
                                        Text(
                                            text = if (exportedIsRealCut) {
                                                "${formatSeconds(payload.startTimeSec)} – ${formatSeconds(payload.endTimeSec)} · MP4 · $sizeLabel"
                                            } else {
                                                "544×960 H.264 MP4 · $sizeLabel"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    GradientPrimaryButton(
                                        text = if (savedToGallery) strings.mp4SavedGalleryBtnSafe() else strings.mp4SaveToGalleryBtn,
                                        icon = Icons.Rounded.Download,
                                        onClick = {
                                            scope.launch {
                                                val res = LocalMp4Exporter.saveToMoviesGallery(
                                                    context = context,
                                                    sourceFile = file,
                                                    title = payload.title
                                                )
                                                res.fold(
                                                    onSuccess = {
                                                        savedToGallery = true
                                                        onShowMessage(strings.mp4SavedGalleryMsg)
                                                    },
                                                    onFailure = {
                                                        saveAsLauncher.launch(
                                                            LocalMp4Exporter.suggestedFileName(payload.title)
                                                        )
                                                    }
                                                )
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("preview_save_gallery_button")
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                LocalMp4Exporter.shareMp4(context, file, payload.title)
                                            }.onFailure {
                                                onShowMessage(strings.mp4SaveFailedMsg)
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .height(52.dp)
                                            .testTag("preview_share_mp4_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Share,
                                            contentDescription = strings.mp4ShareBtn,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = strings.mp4ShareBtn,
                                            maxLines = 1
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        saveAsLauncher.launch(
                                            LocalMp4Exporter.suggestedFileName(payload.title)
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("preview_save_as_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.FolderOpen,
                                        contentDescription = strings.mp4SaveAsBtn,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(text = strings.mp4SaveAsBtn)
                                }
                            }
                        }
                    }

                    activeSourceUri != null -> {
                        val uri = activeSourceUri!!
                        GradientPrimaryButton(
                            text = strings.cutRealClipBtn,
                            icon = Icons.Rounded.ContentCut,
                            onClick = { startRealVideoCut(uri) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("preview_cut_real_clip_button")
                        )
                        if (exportError != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = exportError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    hasDirectHttpVideo -> {
                        GradientPrimaryButton(
                            text = strings.downloadMp4Btn,
                            icon = Icons.Rounded.Download,
                            onClick = { onDownloadExternalUrl(payload.videoDownloadUrl) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("preview_download_mp4_button")
                        )
                    }

                    else -> {
                        // Honest notice: real cutting requires a local video file (or external backend)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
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
                        }

                        Spacer(Modifier.height(10.dp))

                        GradientPrimaryButton(
                            text = strings.pickRealVideoBtn,
                            icon = Icons.Rounded.VideoLibrary,
                            onClick = {
                                pickVideoLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("preview_pick_real_video_button")
                        )

                        Spacer(Modifier.height(8.dp))

                        OutlinedButton(
                            onClick = startHookCardExport,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("preview_export_hook_card_button")
                        ) {
                            Text(
                                text = strings.exportHookCardBtn,
                                maxLines = 1
                            )
                        }

                        if (exportError != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = exportError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun AppStrings.mp4SavedGalleryBtnSafe(): String = "✓ $mp4SaveToGalleryBtn"
