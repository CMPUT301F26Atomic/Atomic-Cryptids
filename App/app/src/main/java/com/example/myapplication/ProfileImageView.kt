package com.example.myapplication

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Retrieves and displays a user's profile image from Firestore.
 * Displays the default placeholder if no image is available.
 *
 * @param uid UID of the user whose image is displayed.
 * @param modifier Modifier applied to the image.
 * @param size Diameter of the profile image.
 */
@Composable
fun ProfileImageView(
    uid: String,
    modifier: Modifier = Modifier,
    size: Dp = 100.dp
) {
    var image by remember(uid) {
        mutableStateOf<UploadedImage?>(null)
    }

    LaunchedEffect(uid) {
        if (uid.isNotBlank()) {
            ImageRepository.getImage(
                ownerId = uid,
                ownerType = "profile",
                onResult = {
                    image = it
                },
                onError = {
                    image = null
                }
            )
        }
    }

    ProfileImage(
        image = image,
        modifier = modifier,
        size = size
    )
}