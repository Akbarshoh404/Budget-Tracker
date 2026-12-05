package uz.angrykitten.pulchi.ui.screens.transactions.entry

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import uz.angrykitten.pulchi.R
import uz.angrykitten.pulchi.ui.components.GlassIconButton
import uz.angrykitten.pulchi.ui.components.PulchiDialog
import uz.angrykitten.pulchi.ui.glass.glass
import uz.angrykitten.pulchi.ui.theme.PulchiTheme
import java.io.File

/**
 * Receipt photos for [viewModel]'s transaction: a row of thumbnails with camera / gallery
 * buttons, and a full-screen viewer (pinch to zoom, swipe between photos, delete).
 * Camera goes through ACTION_IMAGE_CAPTURE (no CAMERA permission); the gallery through the
 * system photo picker (no storage permission).
 */
@Composable
fun ReceiptsBlock(
    viewModel: ReceiptsViewModel,
    modifier: Modifier = Modifier,
    /** Hide the caption (the host already shows a title). */
    showTitle: Boolean = true
) {
    val photos by viewModel.photos.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val noCamera = stringResource(R.string.share_receipt_no_camera)
    var viewerIndex by remember { mutableStateOf<Int?>(null) }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        viewModel.onCaptured(ok)
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_PICK)) { uris ->
        viewModel.addFromUris(uris)
    }

    ReceiptStrip(
        photos = photos,
        busy = busy,
        showTitle = showTitle,
        modifier = modifier,
        onCamera = {
            try {
                camera.launch(viewModel.newCaptureUri())
            } catch (e: ActivityNotFoundException) {
                viewModel.onCaptured(false)
                Toast.makeText(context, noCamera, Toast.LENGTH_SHORT).show()
            }
        },
        onGallery = {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onOpen = { viewerIndex = it }
    )

    viewerIndex?.let { start ->
        if (photos.isEmpty()) {
            viewerIndex = null
        } else {
            ReceiptViewer(
                photos = photos,
                startIndex = start.coerceIn(0, photos.lastIndex),
                onDelete = { viewModel.delete(it) },
                onDismiss = { viewerIndex = null }
            )
        }
    }
}

@Composable
fun ReceiptStrip(
    photos: List<File>,
    busy: Boolean,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onOpen: (Int) -> Unit,
    modifier: Modifier = Modifier,
    showTitle: Boolean = true
) {
    val colors = PulchiTheme.colors
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (showTitle) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ReceiptLong, null, tint = colors.contentTertiary, modifier = Modifier.size(16.dp))
                Text(
                    stringResource(R.string.share_receipts_title) + if (photos.isNotEmpty()) " · ${photos.size}" else "",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.contentSecondary
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "camera") {
                AddTile(Icons.Rounded.PhotoCamera, stringResource(R.string.share_receipt_add_camera), onCamera)
            }
            item(key = "gallery") {
                AddTile(Icons.Rounded.AddPhotoAlternate, stringResource(R.string.share_receipt_add_gallery), onGallery)
            }
            if (busy) {
                item(key = "busy") {
                    Box(Modifier.size(THUMB).clip(ThumbShape).glass(shape = ThumbShape, elevation = 0.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = colors.accentPrimary)
                    }
                }
            }
            itemsIndexed(photos, key = { _, f -> f.absolutePath }) { i, file ->
                val cd = stringResource(R.string.share_receipt_cd_open, i + 1)
                AsyncImage(
                    model = file,
                    contentDescription = cd,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(THUMB)
                        .clip(ThumbShape)
                        .border(0.75.dp, colors.contentTertiary.copy(alpha = 0.3f), ThumbShape)
                        .clickable(role = Role.Image) { onOpen(i) }
                )
            }
        }
    }
}

@Composable
private fun AddTile(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    val colors = PulchiTheme.colors
    Box(
        modifier = Modifier
            .size(THUMB)
            .glass(shape = ThumbShape, elevation = 0.dp, tint = colors.accentPrimary.copy(alpha = 0.06f))
            .clip(ThumbShape)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = colors.accentPrimary, modifier = Modifier.size(24.dp))
    }
}

/** Full-screen photo viewer: swipe between receipts, pinch / double-tap to zoom, delete. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReceiptViewer(
    photos: List<File>,
    startIndex: Int,
    onDelete: ((File) -> Unit)?,
    onDismiss: () -> Unit
) {
    val pager = rememberPagerState(initialPage = startIndex) { photos.size }
    var zoomed by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<File?>(null) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(
                state = pager,
                userScrollEnabled = !zoomed,
                key = { photos.getOrNull(it)?.absolutePath ?: it },
                modifier = Modifier.fillMaxSize()
            ) { page ->
                ZoomableImage(
                    file = photos[page],
                    contentDescription = stringResource(R.string.share_receipt_cd_open, page + 1),
                    onZoomChanged = { if (page == pager.currentPage) zoomed = it }
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassIconButton(icon = Icons.Rounded.Close, contentDescription = stringResource(R.string.main_cd_close), onClick = onDismiss)
                Text(
                    stringResource(R.string.share_receipt_counter, pager.currentPage + 1, photos.size),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                if (onDelete != null) {
                    GlassIconButton(
                        icon = Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = PulchiTheme.colors.negative,
                        onClick = { confirmDelete = photos.getOrNull(pager.currentPage) }
                    )
                }
            }
        }
        confirmDelete?.let { file ->
            PulchiDialog(
                title = stringResource(R.string.share_receipt_delete_title),
                message = stringResource(R.string.share_receipt_delete_msg),
                icon = Icons.Rounded.Delete,
                destructive = true,
                confirmLabel = stringResource(R.string.action_delete),
                onConfirm = {
                    confirmDelete = null
                    onDelete?.invoke(file)
                    if (photos.size <= 1) onDismiss()
                },
                onDismissRequest = { confirmDelete = null }
            )
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun ZoomableImage(file: File, contentDescription: String, onZoomChanged: (Boolean) -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val state = rememberTransformableState { _, zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(1f, 5f)
        offset = if (scale == 1f) Offset.Zero else offset + panChange
    }
    LaunchedEffect(scale > 1.01f) { onZoomChanged(scale > 1.01f) }
    AsyncImage(
        model = file,
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = {
                    if (scale > 1f) { scale = 1f; offset = Offset.Zero } else scale = 2.5f
                })
            }
            .transformable(state, canPan = { scale > 1.01f })
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            }
    )
}

private val THUMB = 64.dp
private val ThumbShape = RoundedCornerShape(16.dp)
private const val MAX_PICK = 10
