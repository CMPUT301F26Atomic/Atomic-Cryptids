package com.example.myapplication

import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Manages the uploading, retrieval, replacement and removal
 * of profile and campsite images stored in Firestore.
 *
 * The following code was written with assistance from OpenAI ChatGPT when prompted with:
 * "Please assist in creating the necessary functions to implement a user uploading images to the app"
 */
object ImageRepository {

    private const val COLLECTION = "images"
    private const val MAX_IMAGE_BYTES = 500_000

    /**
     * Generates a consistent document ID for an associated image.
     */
    fun getImageId(ownerId: String, ownerType: String): String {
        return "${ownerType}_${ownerId}"
    }

    /**
     * Uploads an image or replaces the existing image associated
     * with the specified profile or campsite.
     */
    fun uploadImage(
        ownerId: String,
        ownerType: String,
        imageBytes: ByteArray,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (ownerId.isBlank() ||
            ownerType !in listOf("profile", "campsite")
        ) {
            onError("Invalid image owner")
            return
        }

        if (imageBytes.isEmpty() ||
            imageBytes.size > MAX_IMAGE_BYTES
        ) {
            onError("Invalid image size")
            return
        }

        val imageId = getImageId(ownerId, ownerType)

        val data = mapOf(
            "ownerId" to ownerId,
            "ownerType" to ownerType,
            "imageData" to Blob.fromBytes(imageBytes),
            "uploadedAt" to System.currentTimeMillis()
        )

        FirebaseFirestore.getInstance()
            .collection(COLLECTION)
            .document(imageId)
            .set(data)
            .addOnSuccessListener {
                onSuccess()
            }
            .addOnFailureListener {
                onError("Image upload failed: ${it.message}")
            }
    }

    /**
     * Retrieves the image associated with a profile or campsite.
     * Returns null when no uploaded image exists.
     */
    fun getImage(
        ownerId: String,
        ownerType: String,
        onResult: (UploadedImage?) -> Unit,
        onError: (String) -> Unit
    ) {
        FirebaseFirestore.getInstance()
            .collection(COLLECTION)
            .document(getImageId(ownerId, ownerType))
            .get()
            .addOnSuccessListener { document ->
                onResult(fromDocument(document))
            }
            .addOnFailureListener {
                onError("Could not load image: ${it.message}")
            }
    }

    /**
     * Retrieves all uploaded images for the administrator gallery,
     * ordered from newest to oldest.
     */
    fun getAllImages(
        onResult: (List<UploadedImage>) -> Unit,
        onError: (String) -> Unit
    ) {
        FirebaseFirestore.getInstance()
            .collection(COLLECTION)
            .get()
            .addOnSuccessListener { result ->
                val images = result.documents
                    .mapNotNull { fromDocument(it) }
                    .sortedByDescending { it.uploadedAt }

                onResult(images)
            }
            .addOnFailureListener {
                onError("Could not load images: ${it.message}")
            }
    }

    /**
     * Permanently removes an uploaded image from Firestore.
     */
    fun removeImage(
        imageId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (imageId.isBlank()) {
            onError("Invalid image ID")
            return
        }

        FirebaseFirestore.getInstance()
            .collection(COLLECTION)
            .document(imageId)
            .delete()
            .addOnSuccessListener {
                onSuccess()
            }
            .addOnFailureListener {
                onError("Image removal failed: ${it.message}")
            }
    }

    /**
     * Converts a Firestore document into an UploadedImage object.
     * Returns null if required image fields are missing.
     */
    private fun fromDocument(
        document: DocumentSnapshot
    ): UploadedImage? {
        val ownerId =
            document.getString("ownerId") ?: return null

        val ownerType =
            document.getString("ownerType") ?: return null

        val imageData =
            document.getBlob("imageData") ?: return null

        val uploadedAt =
            document.getLong("uploadedAt") ?: 0L

        return UploadedImage(
            id = document.id,
            ownerId = ownerId,
            ownerType = ownerType,
            imageData = imageData,
            uploadedAt = uploadedAt
        )
    }
}