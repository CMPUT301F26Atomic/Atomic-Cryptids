package com.example.myapplication

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Displays all uploaded images and allows administrators
 * to remove individual images after confirmation.
 *
 * @param navController Controller used to navigate between screens.
 *
 * The following code was written with assistance from OpenAI ChatGPT when prompted with:
 * "Please provide a framework for an image gallery screen, where an admin can view photos, and their associated references"
 */
@Composable
fun AdminImageGalleryScreen(navController: NavController) {
    var images by remember {
        mutableStateOf<List<UploadedImage>>(emptyList())
    }

    var isLoading by remember { mutableStateOf(true) }
    var isDeleting by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }

    var imageToDelete by remember {
        mutableStateOf<UploadedImage?>(null)
    }

    LaunchedEffect(Unit) {
        ImageRepository.getAllImages(
            onResult = {
                images = it
                isLoading = false
            },
            onError = {
                status = it
                isLoading = false
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TextButton(
            onClick = { navController.popBackStack() }
        ) {
            Text("Back")
        }

        Text(
            text = "Image gallery",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary
        )

        Text(
            text = "Browse and manage uploaded images.",
            style = MaterialTheme.typography.bodyMedium
        )

        if (isLoading) {
            CircularProgressIndicator()
        } else {
            Text(
                text = "${images.size} uploaded images",
                style = MaterialTheme.typography.bodyMedium
            )

            if (images.isEmpty() && status.isBlank()) {
                Text("No uploaded images found.")
            }
        }

        if (status.isNotBlank()) {
            Text(status)
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                items = images,
                key = { it.id }
            ) { image ->
                UploadedImageCard(
                    image = image,
                    isDeleting = isDeleting,
                    onRemove = {
                        imageToDelete = image
                    }
                )
            }
        }
    }

    imageToDelete?.let { image ->
        AlertDialog(
            onDismissRequest = {
                if (!isDeleting) {
                    imageToDelete = null
                }
            },
            title = {
                Text("Remove uploaded image?")
            },
            text = {
                Text(
                    "This image will be permanently deleted. " +
                            "The associated profile or campsite will " +
                            "return to its default placeholder."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = {
                        isDeleting = true

                        ImageRepository.removeImage(
                            imageId = image.id,
                            onSuccess = {
                                images = images.filterNot {
                                    it.id == image.id
                                }

                                imageToDelete = null
                                isDeleting = false
                                status = "Image removed successfully"
                            },
                            onError = {
                                status = it
                                imageToDelete = null
                                isDeleting = false
                            }
                        )
                    }
                ) {
                    Text(
                        text = if (isDeleting) {
                            "Removing..."
                        } else {
                            "Remove"
                        },
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = {
                        imageToDelete = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

/**
 * Displays an uploaded image, its associated owner
 * and an administrator removal button.
 *
 * @param image Uploaded image to display.
 * @param isDeleting Whether an image removal is in progress.
 * @param onRemove Callback requesting removal of the image.
 */
@Composable
private fun UploadedImageCard(
    image: UploadedImage,
    isDeleting: Boolean,
    onRemove: () -> Unit
) {
    var ownerName by remember(image.id) {
        mutableStateOf("Loading...")
    }

    val bitmap = remember(image) {
        ImageUtils.decodeImage(
            image.imageData.toBytes()
        )?.asImageBitmap()
    }

    LaunchedEffect(image.id) {
        val collection = when (image.ownerType) {
            "profile" -> "users"
            "campsite" -> "campsites"
            else -> null
        }

        if (collection == null) {
            ownerName = image.ownerId
        } else {
            FirebaseFirestore.getInstance()
                .collection(collection)
                .document(image.ownerId)
                .get()
                .addOnSuccessListener { document ->
                    ownerName = if (image.ownerType == "profile") {
                        document.getString("username")
                            ?: "Unknown profile"
                    } else {
                        document.getString("name")
                            ?: "Unknown campsite"
                    }
                }
                .addOnFailureListener {
                    ownerName = image.ownerId
                }
        }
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
                text = ownerName,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )

            Text(
                text = when (image.ownerType) {
                    "profile" -> "Profile image"
                    "campsite" -> "Campsite image"
                    else -> "Uploaded image"
                },
                style = MaterialTheme.typography.bodyMedium
            )

            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "Uploaded image",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Fit
                )
            } else {
                Text("Image unavailable")
            }

            OutlinedButton(
                onClick = onRemove,
                enabled = !isDeleting,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("removeUploadedImage")
            ) {
                Text(
                    text = "Remove image",
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}