package com.example.myapplication

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore




/**
 * Handles the removal of user profiles and their associated
 * records from Firestore.
 *
 * US 03.02.01 - Remove profiles.
 *
 * This code was written with assistance from ChatGPT when prompted with
 *
 * "How can we allow a user to delete other users and assure all references to that user are deleted as well?"
 */
object ProfileRemovalRepository {


    /**
     * Removes a user profile and its associated records from Firestore.
     *
     * Cleans up username registrations, owned campsites, lottery
     * associations, reservations, ratings and reviews using an atomic
     * Firestore batch.
     *
     * Historical message logs are retained for administrative review.
     * This operation does not revoke Firebase authentication credentials
     * or prevent future account registration.
     *
     * @param uid The unique Firebase identifier of the user to remove.
     * @param onSuccess Callback invoked after the deletion batch succeeds.
     * @param onError Callback that receives an error message if retrieval
     * or deletion fails.
     */
    fun removeProfile(
        uid: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (uid.isBlank()) {
            onError("Invalid user ID")
            return
        }

        val db = FirebaseFirestore.getInstance()
        val userRef = db.collection("users").document(uid)

        userRef.get()
            .addOnSuccessListener { userDoc ->

                if (!userDoc.exists()) {
                    onError("Profile not found")
                    return@addOnSuccessListener
                }

                val batch = db.batch()

                batch.delete(userRef)

                // Remove the user's uploaded profile image.
                batch.delete(
                    db.collection("images")
                        .document(
                            ImageRepository.getImageId(uid, "profile")
                        )
                )

                // Remove the username registration.
                val usernameKey = userDoc.getString("usernameKey")

                if (!usernameKey.isNullOrBlank()) {
                    batch.delete(
                        db.collection("usernames")
                            .document(usernameKey)
                    )
                }

                // Remove campsites belonging to the user.
                db.collection("campsites")
                    .whereEqualTo("owner", uid)
                    .get()
                    .addOnSuccessListener { campsites ->

                        val campsiteIds = campsites.documents
                            .map { it.id }
                            .toSet()

                        campsites.documents.forEach {
                            batch.delete(it.reference)

                            // Remove the associated campsite image.
                            batch.delete(
                                db.collection("images")
                                    .document(
                                        ImageRepository.getImageId(it.id, "campsite")
                                    )
                            )
                        }

                        // Remove lottery associations.
                        db.collection("lotteries")
                            .get()
                            .addOnSuccessListener { lotteries ->

                                lotteries.documents.forEach { lottery ->

                                    val ownerId =
                                        lottery.getString("ownerId")

                                    val listedCampsites =
                                        (lottery.get("campsiteIds") as? List<*>)
                                            .orEmpty()
                                            .filterIsInstance<String>()

                                    val remainingCampsites =
                                        listedCampsites.filterNot {
                                            it in campsiteIds
                                        }

                                    if (ProfileRemovalUtils.shouldRemoveLottery(
                                            uid, ownerId, listedCampsites, campsiteIds
                                        )
                                    ) {
                                        batch.delete(lottery.reference)
                                    } else {
                                        val updates = mutableMapOf<String, Any>()

                                        listOf("entrants", "waitlist", "winners").forEach { field ->
                                            val users = (lottery.get(field) as? List<*>).orEmpty()

                                            if (uid in users) {
                                                updates[field] = FieldValue.arrayRemove(uid)
                                            }
                                        }

                                        val removedCampsites =
                                            ProfileRemovalUtils.getRemovedCampsites(
                                                listedCampsites, campsiteIds
                                            )

                                        if (removedCampsites.isNotEmpty()) {
                                            updates["campsiteIds"] =
                                                FieldValue.arrayRemove(*removedCampsites.toTypedArray())
                                        }

                                        if (updates.isNotEmpty()) {
                                            batch.update(lottery.reference, updates)
                                        }
                                    }
                                }

                                // Remove associated reservations.
                                db.collection("reservations")
                                    .get()
                                    .addOnSuccessListener { reservations ->

                                        reservations.documents.forEach { reservation ->

                                            val userId = reservation.getString("userId")
                                            val campsiteId = reservation.getString("campsiteId")

                                            if (ProfileRemovalUtils.shouldRemoveRecord(
                                                    uid, userId, campsiteId, campsiteIds
                                                )
                                            ) {
                                                batch.delete(reservation.reference)
                                            }
                                        }

                                        // Remove associated ratings and reviews.
                                        db.collection("reviews")
                                            .get()
                                            .addOnSuccessListener { reviews ->

                                                reviews.documents.forEach { review ->

                                                    val userId = review.getString("user_id")
                                                    val campsiteId = review.getString("campsite_id")

                                                    if (ProfileRemovalUtils.shouldRemoveRecord(
                                                            uid, userId, campsiteId, campsiteIds
                                                        )
                                                    ) {
                                                        batch.delete(review.reference)
                                                    }
                                                }

                                                batch.commit()
                                                    .addOnSuccessListener {
                                                        onSuccess()
                                                    }
                                                    .addOnFailureListener {
                                                        onError(
                                                            "Profile removal failed: ${it.message}"
                                                        )
                                                    }
                                            }
                                            .addOnFailureListener {
                                                onError("Could not load reviews: ${it.message}")
                                            }
                                    }
                                    .addOnFailureListener {
                                        onError("Could not load reservations: ${it.message}")
                                    }
                            }
                            .addOnFailureListener {
                                onError("Could not load lotteries: ${it.message}")
                            }
                    }
                    .addOnFailureListener {
                        onError("Could not load campsites: ${it.message}")
                    }
            }
            .addOnFailureListener {
                onError("Could not load profile: ${it.message}")
            }
    }
}