package com.example.myapplication

import com.google.firebase.firestore.Blob

/**
 * Represents an uploaded image stored in Firestore.
 *
 * @property id Unique identifier of the image document.
 * @property ownerId ID of the associated profile or campsite.
 * @property ownerType Type of owner ("profile" or "campsite").
 * @property imageData Compressed binary image data.
 * @property uploadedAt Time of upload in milliseconds.
 */
data class UploadedImage(
    val id: String,
    val ownerId: String,
    val ownerType: String,
    val imageData: Blob,
    val uploadedAt: Long
)