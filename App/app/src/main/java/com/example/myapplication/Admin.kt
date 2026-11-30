package com.example.myapplication

import android.util.Log
import com.atomiccryptids.campsiteapp.Campsite
import com.atomiccryptids.campsiteapp.User
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Represents an administrator within the campsite reservation
 * application and implements the User interface.
 *
 * Provides administrative functionality for browsing and removing
 * camper, campsite owner and administrator profiles, managing
 * campsite listings, and moderating ratings and reviews.
 *
 * Profile removal delegates associated record cleanup to
 * ProfileRemovalRepository, including uploaded images, owned
 * campsites, reservations, lottery associations and reviews.
 *
 * Administrators cannot remove their own administrator profile
 * through the admin dashboard.
 *
 * Database operations are performed asynchronously using
 * Firebase Firestore, with callbacks reporting successful
 * operations or errors.
 *
 * @property uid The administrator's unique Firebase user identifier.
 * @property username The administrator's registered username.
 * @property role The user's assigned role, fixed to "admin".
 */
class Admin(
    override val uid: String,
    override val username: String
) : User {
    override val role = "admin"

    /**
     * Gets all camper profiles from Firestore
     *
     * Converts each camper user to a camper object
     *
     * @param onResult Callback that receives the list of retrieved campsites.
     * @param onError Callback that receives an error message if retrieval fails.
     */
    fun getCampers(
        onResult: (List<Camper>) -> Unit,
        onError: (String) -> Unit,
    ) {
        FirebaseFirestore
            .getInstance()
            .collection("users")
            .whereEqualTo("role", "camper")
            .get()
            .addOnSuccessListener { result ->
                val campers =
                    result.documents.map { doc ->
                        Camper(
                            uid = doc.id,
                            username = doc.getString("username") ?: "",
                            name = doc.getString("name") ?: "",
                            email = doc.getString("email") ?: "",
                            phone = doc.getString("phone") ?: "",
                        )
                    }
                onResult(campers)
            }.addOnFailureListener {
                onError("Error: ${it.message}")
            }
    }

    /**
     * Removes a camper's profile and associated records from Firestore.
     *
     * Delegates database cleanup to ProfileRemovalRepository, including
     * reservations, lottery entries, waitlist entries, reviews and
     * username registration records.
     *
     * @param camper The camper whose profile will be removed.
     * @param onSuccess Callback invoked when removal succeeds.
     * @param onError Callback that receives an error message if removal fails.
     */
    fun removeCamper(
        camper: Camper,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        ProfileRemovalRepository.removeProfile(
            uid = camper.id,
            onSuccess = onSuccess,
            onError = onError
        )
    }

    /**
     * Gets all campsite owner profiles from Firestore as (uid, display name) pairs.
     *
     * @param onResult Callback that receives the list of owners.
     * @param onError Callback that receives an error message if retrieval fails.
     */
    fun getOwners(
        onResult: (List<Pair<String, String>>) -> Unit,
        onError: (String) -> Unit,
    ) {
        FirebaseFirestore
            .getInstance()
            .collection("users")
            .whereEqualTo("role", "campsite owner")
            .get()
            .addOnSuccessListener { result ->
                val owners = result.documents.map { doc ->
                    doc.id to (doc.getString("username") ?: doc.getString("name") ?: "")
                }
                onResult(owners)
            }.addOnFailureListener {
                onError("Error: ${it.message}")
            }
    }

    /**
     * Retrieves all administrator profiles except the currently
     * authenticated administrator.
     *
     * Excludes the current administrator to prevent accidental
     * deletion of their own account.
     *
     * @param onResult Callback that receives a list of administrator
     * UID and username pairs.
     * @param onError Callback that receives an error message if
     * retrieval fails.
     */
    fun getAdmins(
        onResult: (List<Pair<String, String>>) -> Unit,
        onError: (String) -> Unit
    ) {
        FirebaseFirestore.getInstance()
            .collection("users")
            .whereEqualTo("role", "admin")
            .get()
            .addOnSuccessListener { result ->
                val admins = result.documents
                    .filter { it.id != uid }
                    .map { document ->
                        document.id to
                                (document.getString("username") ?: "Unknown admin")
                    }

                onResult(admins)
            }
            .addOnFailureListener {
                onError("Error: ${it.message}")
            }
    }

    /**
     * Removes another administrator's profile and associated
     * records from Firestore.
     *
     * Prevents the currently authenticated administrator from
     * deleting their own profile through the admin dashboard.
     *
     * @param adminId The UID of the administrator to remove.
     * @param onSuccess Callback invoked when removal succeeds.
     * @param onError Callback that receives an error message if
     * removal fails.
     */
    fun removeAdmin(
        adminId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (!ProfileRemovalUtils.canRemoveAdmin(uid, adminId)) {
            onError("You cannot remove your own administrator profile")
            return
        }

        ProfileRemovalRepository.removeProfile(
            uid = adminId,
            onSuccess = onSuccess,
            onError = onError
        )
    }

    /**
     * Removes a campsite owner's profile and associated records from Firestore.
     *
     * Delegates database cleanup to ProfileRemovalRepository, including
     * owned campsites, lottery associations, reservations, reviews and
     * username registration records.
     *
     * @param ownerId The UID of the campsite owner to remove.
     * @param onSuccess Callback invoked when removal succeeds.
     * @param onError Callback that receives an error message if removal fails.
     */
    fun removeOwner(
        ownerId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        ProfileRemovalRepository.removeProfile(
            uid = ownerId,
            onSuccess = onSuccess,
            onError = onError
        )
    }

    /**
     * Removes a campsite and its associated uploaded image
     * from Firestore using an atomic batch.
     *
     * @param campsite The campsite to be removed.
     * @param onSuccess Callback invoked when deletion succeeds.
     * @param onError Callback that receives an error message if deletion fails.
     */
    fun removeCampsite(
        campsite: Campsite,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val db = FirebaseFirestore.getInstance()
        val batch = db.batch()

        batch.delete(
            db.collection("campsites")
                .document(campsite.id)
        )

        // Remove the associated campsite image.
        batch.delete(
            db.collection("images")
                .document(
                    ImageRepository.getImageId(
                        campsite.id, "campsite"
                    )
                )
        )

        batch.commit()
            .addOnSuccessListener {
                onSuccess()
            }
            .addOnFailureListener {
                Log.e("Admin", "removeCampsite failed", it)
                onError("Error: ${it.message}")
            }
    }

    /**
     * Removes a review and rating from Firestore.
     *
     * @param reviewId Firestore document ID of the review.
     * @param onSuccess Callback invoked when deletion succeeds.
     * @param onError Callback that receives an error message if deletion fails.
     */
    fun deleteReview(
        reviewId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        FirebaseFirestore.getInstance()
            .collection("reviews")
            .document(reviewId)
            .delete()
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener {
                Log.e("Admin", "deleteReview failed", it)
                onError("Error: ${it.message}")
            }
    }
}
