package com.example.myapplication

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * Allows a campsite owner to upload, replace or remove
 * an existing campsite image.
 *
 * @param campsiteId Unique ID of the campsite being edited.
 *
 * The following code was written with assistance from OpenAI ChatGPT when prompted with
 *
 * "Please provide assistance with editing(uploading, deleting, replacing, etc) images on already existing sites"
 */
@Composable
fun CampsiteImageEditor(campsiteId: String) {
    var existingImage by remember(campsiteId) {
        mutableStateOf<UploadedImage?>(null)
    }

    var selectedImageBytes by remember(campsiteId) {
        mutableStateOf<ByteArray?>(null)
    }

    var isProcessing by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }
    var refreshKey by remember { mutableIntStateOf(0) }
    var showRemoveDialog by remember { mutableStateOf(false) }

    LaunchedEffect(campsiteId, refreshKey) {
        ImageRepository.getImage(
            ownerId = campsiteId,
            ownerType = "campsite",
            onResult = {
                existingImage = it
                isBusy = false
            },
            onError = {
                status = it
                isBusy = false
            }
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Manage campsite image",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )

            CampsiteImagePicker(
                imageBytes = selectedImageBytes
                    ?: existingImage?.imageData?.toBytes(),
                onImageChanged = {
                    selectedImageBytes = it
                },
                onProcessingChanged = {
                    isProcessing = it
                },
                enabled = !isBusy
            )

            if (selectedImageBytes != null) {
                Button(
                    onClick = {
                        val bytes = selectedImageBytes

                        if (bytes != null) {
                            isBusy = true
                            status = "Uploading image..."

                            ImageRepository.uploadImage(
                                ownerId = campsiteId,
                                ownerType = "campsite",
                                imageBytes = bytes,
                                onSuccess = {
                                    selectedImageBytes = null
                                    status = "Campsite image saved"
                                    refreshKey++
                                },
                                onError = {
                                    status = it
                                    isBusy = false
                                }
                            )
                        }
                    },
                    enabled = !isBusy && !isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("saveCampsiteImage")
                ) {
                    Text("Save image")
                }
            }

            if (existingImage != null) {
                OutlinedButton(
                    onClick = {
                        showRemoveDialog = true
                    },
                    enabled = !isBusy && !isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("removeCampsiteImage")
                ) {
                    Text(
                        text = "Delete uploaded image",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp)
                )
            }

            if (status.isNotBlank()) {
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }

    if (showRemoveDialog) {
        AlertDialog(
            onDismissRequest = {
                showRemoveDialog = false
            },
            title = {
                Text("Remove campsite image?")
            },
            text = {
                Text(
                    "The uploaded image will be permanently " +
                            "deleted and replaced with the default " +
                            "campsite placeholder."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRemoveDialog = false
                        isBusy = true
                        status = "Removing image..."

                        ImageRepository.removeImage(
                            imageId = ImageRepository.getImageId(
                                campsiteId, "campsite"
                            ),
                            onSuccess = {
                                existingImage = null
                                selectedImageBytes = null
                                status = "Campsite image removed"
                                refreshKey++
                            },
                            onError = {
                                status = it
                                isBusy = false
                            }
                        )
                    }
                ) {
                    Text(
                        text = "Remove",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showRemoveDialog = false
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}