package com.example.myapplication

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Allows a user to upload, replace or remove their
 * profile image.
 *
 * @param uid UID of the profile being edited.
 */
@Composable
fun ProfileImageEditor(uid: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var image by remember(uid) {
        mutableStateOf<UploadedImage?>(null)
    }

    var status by remember(uid) {
        mutableStateOf("")
    }

    var isBusy by remember(uid) {
        mutableStateOf(true)
    }

    var showRemoveDialog by remember(uid) {
        mutableStateOf(false)
    }

    LaunchedEffect(uid) {
        ImageRepository.getImage(
            ownerId = uid,
            ownerType = "profile",
            onResult = {
                image = it
                isBusy = false
            },
            onError = {
                status = it
                isBusy = false
            }
        )
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isBusy = true
            status = "Processing image..."

            scope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    ImageUtils.prepareImage(context, uri)
                }

                if (bytes == null) {
                    status = "Could not process selected image"
                    isBusy = false
                } else {
                    status = "Uploading image..."

                    ImageRepository.uploadImage(
                        ownerId = uid,
                        ownerType = "profile",
                        imageBytes = bytes,
                        onSuccess = {
                            image = UploadedImage(
                                id = ImageRepository.getImageId(
                                    uid, "profile"
                                ),
                                ownerId = uid,
                                ownerType = "profile",
                                imageData =
                                    com.google.firebase.firestore.Blob
                                        .fromBytes(bytes),
                                uploadedAt = System.currentTimeMillis()
                            )

                            status = "Profile image saved"
                            isBusy = false
                        },
                        onError = {
                            status = it
                            isBusy = false
                        }
                    )
                }
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Profile image",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )

            ProfileImage(
                image = image,
                size = 120.dp
            )

            Button(
                onClick = {
                    imagePicker.launch(
                        PickVisualMediaRequest(
                            ActivityResultContracts
                                .PickVisualMedia.ImageOnly
                        )
                    )
                },
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("selectProfileImage")
            ) {
                Text(
                    if (image == null) "Upload image"
                    else "Replace image"
                )
            }

            if (image != null) {
                OutlinedButton(
                    onClick = {
                        showRemoveDialog = true
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("removeProfileImage")
                ) {
                    Text(
                        text = "Remove image",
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
                Text("Remove profile image?")
            },
            text = {
                Text(
                    "Your uploaded image will be deleted " +
                            "and replaced with the default profile image."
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
                                uid, "profile"
                            ),
                            onSuccess = {
                                image = null
                                status = "Profile image removed"
                                isBusy = false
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