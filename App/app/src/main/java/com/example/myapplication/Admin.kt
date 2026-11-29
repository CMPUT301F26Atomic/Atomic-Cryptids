package com.example.myapplication

import android.util.Log
import com.atomiccryptids.campsiteapp.Campsite
import com.atomiccryptids.campsiteapp.User
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

/*
Admin is an instance of interface User. Will be completed in the second sprint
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
     * Removes a camper profile from Firestore using their unique ID.
     *
     * @param camper The camper whose profile will be removed.
     * @param onSuccess Callback invoked when deletion succeeds.
     * @param onError Callback that receives an error message if deletion fails.
     */
    fun removeCamper(
        camper: Camper,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        FirebaseFirestore.getInstance()
            .collection("users")
            .document(camper.id)
            .delete()
            .addOnSuccessListener {
                onSuccess()
            }
            .addOnFailureListener {
                Log.e("Admin", "removeCamper failed", it)
                onError("Error: ${it.message}")
            }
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
     * Removes a campsite owner's profile and all of their campsites in one batch,
     * so the owner's listings no longer appear to entrants.
     *
     * @param ownerId The uid of the owner to remove.
     * @param onSuccess Callback invoked when deletion succeeds.
     * @param onError Callback that receives an error message if deletion fails.
     */
    fun removeOwner(
        ownerId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val db = FirebaseFirestore.getInstance()
        db.collection("campsites")
            .whereEqualTo("owner", ownerId)
            .get()
            .addOnSuccessListener { snap ->
                val batch = db.batch()
                snap.documents.forEach { batch.delete(it.reference) }
                batch.delete(db.collection("users").document(ownerId))
                batch.commit()
                    .addOnSuccessListener { onSuccess() }
                    .addOnFailureListener {
                        Log.e("Admin", "removeOwner failed", it)
                        onError("Error: ${it.message}")
                    }
            }
            .addOnFailureListener { onError("Error: ${it.message}") }
    }

    /**
     * Removes a campsite from Firestore using its unique ID.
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
        FirebaseFirestore.getInstance()
            .collection("campsites")
            .document(campsite.id)
            .delete()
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
