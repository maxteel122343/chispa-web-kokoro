package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.reader.EyeTrackingUiStatus
import kotlin.math.roundToInt

/**
 * Discreet, draggable local-only front-camera preview popup rendered over the entire reader screen.
 * Hiding this popup never stops the active MediaPipe eye-tracking session.
 */
@Composable
fun ReaderEyePreviewPopup(
    bitmap: Bitmap?,
    status: EyeTrackingUiStatus,
    faceDetected: Boolean,
    containerWidth: Dp,
    containerHeight: Dp,
    palette: ReaderPalette,
    onHidePreview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewWidth = 92.dp
    val previewHeight = 120.dp
    val margin = 8.dp
    val density = LocalDensity.current

    val maxX = with(density) { (containerWidth - previewWidth - margin).coerceAtLeast(0.dp).toPx() }
    val maxY = with(density) { (containerHeight - previewHeight - margin).coerceAtLeast(0.dp).toPx() }
    val minX = with(density) { margin.toPx().coerceAtMost(maxX) }
    val minY = with(density) { margin.toPx().coerceAtMost(maxY) }
    val currentMinX by rememberUpdatedState(minX)
    val currentMaxX by rememberUpdatedState(maxX)
    val currentMinY by rememberUpdatedState(minY)
    val currentMaxY by rememberUpdatedState(maxY)

    // Default to bottom-end area above the footer buttons; user can drag anywhere on screen.
    var offsetX by remember { mutableFloatStateOf(maxX) }
    var offsetY by remember { mutableFloatStateOf((maxY - with(density) { 52.dp.toPx() }).coerceIn(minY, maxY)) }
    val clampedX = offsetX.coerceIn(minX, maxX)
    val clampedY = offsetY.coerceIn(minY, maxY)

    val dotColor = when {
        status == EyeTrackingUiStatus.ACTIVE && faceDetected -> Color(0xFF22C55E)
        status == EyeTrackingUiStatus.CALIBRATING -> Color(0xFFF59E0B)
        status == EyeTrackingUiStatus.ERROR -> Color(0xFFEF4444)
        else -> Color(0xFF94A3B8)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF0F172A),
        shadowElevation = 6.dp,
        border = BorderStroke(1.5.dp, palette.activeBorder.copy(alpha = 0.85f)),
        modifier = modifier
            .offset { IntOffset(clampedX.roundToInt(), clampedY.roundToInt()) }
            .size(width = previewWidth, height = previewHeight)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    offsetX = (offsetX + dragAmount.x).coerceIn(currentMinX, currentMaxX)
                    offsetY = (offsetY + dragAmount.y).coerceIn(currentMinY, currentMaxY)
                }
            }
            .testTag("reader_eye_camera_preview"),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (bitmap != null && !bitmap.isRecycled) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Prévia local da câmera frontal",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF1E293B)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Videocam,
                        contentDescription = null,
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            // Top discreet overlay bar: status dot + hide preview button (keeps tracking ON).
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(start = 6.dp, end = 0.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(dotColor, CircleShape),
                    )
                    Text(
                        text = if (faceDetected) "Local" else "Sem rosto",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color.White,
                            fontSize = 9.sp,
                        ),
                        maxLines = 1,
                    )
                }
                IconButton(
                    onClick = onHidePreview,
                    modifier = Modifier.testTag("reader_eye_preview_close"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Ocultar prévia da câmera (mantém o rastreamento ativo)",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
