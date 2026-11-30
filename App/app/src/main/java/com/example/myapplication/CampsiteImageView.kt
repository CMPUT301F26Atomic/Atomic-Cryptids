package com.example.myapplication

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Retrieves and displays a campsite's uploaded image.
 * Displays a default placeholder when no image is available.
 *
 * @param campsiteId Unique ID of the campsite.
 * @param modifier Modifier applied to the image container.
 * @param height Height of the displayed image.
 * @param refreshKey Value that can be changed to reload the image.
 */
@Composable
fun CampsiteImageView(
    campsiteId: String,
    modifier: Modifier = Modifier,
    height: Dp = 220.dp,
    refreshKey: Int = 0
) {
    var image by remember(campsiteId) {
        mutableStateOf<UploadedImage?>(null)
    }

    LaunchedEffect(campsiteId, refreshKey) {
        if (campsiteId.isNotBlank()) {
            ImageRepository.getImage(
                ownerId = campsiteId,
                ownerType = "campsite",
                onResult = {
                    image = it
                },
                onError = {
                    image = null
                }
            )
        }
    }

    val bitmap = remember(image) {
        image?.let {
            ImageUtils.decodeImage(
                it.imageData.toBytes()
            )?.asImageBitmap()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(12.dp))
            .background(
                MaterialTheme.colorScheme.primaryContainer
            ),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "Campsite image",
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Fit
            )
        } else {
            Icon(
                imageVector = Icons.Default.Image,
                contentDescription = "Default campsite image",
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}