package com.example.myapplication

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Allows a campsite owner to select, preview, replace or
 * remove an optional image before saving a campsite.
 *
 * @param imageBytes Currently selected compressed image.
 * @param onImageChanged Callback receiving the selected image
 * or null when the selection is removed.
 * @param onProcessingChanged Callback indicating whether
 * image processing is in progress.
 * @param enabled Whether image selection is enabled.
 */
@Composable
fun CampsiteImagePicker(
    imageBytes: ByteArray?,
    onImageChanged: (ByteArray?) -> Unit,
    onProcessingChanged: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isProcessing by remember {
        mutableStateOf(false)
    }

    var status by remember {
        mutableStateOf("")
    }

    val bitmap = remember(imageBytes) {
        imageBytes?.let {
            ImageUtils.decodeImage(it)?.asImageBitmap()
        }
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isProcessing = true
            onProcessingChanged(true)
            status = ""

            scope.launch {
                try {
                    val bytes = withContext(Dispatchers.IO) {
                        ImageUtils.prepareImage(context, uri)
                    }

                    if (bytes != null) {
                        onImageChanged(bytes)
                    } else {
                        status = "Could not process selected image"
                    }
                } finally {
                    isProcessing = false
                    onProcessingChanged(false)
                }
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Campsite image (optional)",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    MaterialTheme.colorScheme.primaryContainer
                ),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "Selected campsite image",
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

        OutlinedButton(
            onClick = {
                picker.launch(
                    PickVisualMediaRequest(
                        ActivityResultContracts
                            .PickVisualMedia.ImageOnly
                    )
                )
            },
            enabled = enabled && !isProcessing,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("selectCampsiteImage")
        ) {
            Text(
                if (imageBytes == null) "Select image"
                else "Replace image"
            )
        }

        if (imageBytes != null) {
            TextButton(
                onClick = {
                    onImageChanged(null)
                    status = ""
                },
                enabled = enabled && !isProcessing,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Remove selected image",
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        if (isProcessing) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp)
            )
        }

        if (status.isNotBlank()) {
            Text(
                text = status,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}