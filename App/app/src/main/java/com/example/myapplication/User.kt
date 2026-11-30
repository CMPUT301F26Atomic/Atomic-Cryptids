package com.atomiccryptids.campsiteapp

import android.util.Log
import com.example.myapplication.ImageRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.FieldValue

interface User {
    val uid: String
    val username: String
    val role: String



    /**
     * Retrieves all campsites from Firestore.
     *
     * Converts each campsite document into a Campsite object,
     * including its location, capacity, and availability dates.
     * Campsites are returned without filtering.
     *
     * @param onResult Callback that receives the list of retrieved campsites.
     * @param onError Callback that receives an error message if retrieval fails.
     */
    fun searchCampsites(onResult: (List<Campsite>) -> Unit, onError: (String) -> Unit) {
        FirebaseFirestore.getInstance().collection("campsites").get()
            .addOnSuccessListener { result ->
                val campsites = result.documents.map { doc ->
                    Campsite(
                        id = doc.id,
                        capacity = (doc.getLong("capacity") ?: 0).toInt(),
                        name = doc.getString("name") ?: "",
                        owner = doc.getString("owner") ?: "",
                        description = doc.getString("description") ?: "",
                        rules = doc.getString("rules") ?: "",
                        location = doc.getString("location") ?: "",
                        availableStartDate = doc.getLong("availableStartDate"),
                        availableEndDate = doc.getLong("availableEndDate")
                    )
                }
                onResult(campsites)
            }
            .addOnFailureListener {
                onError("Error: ${it.message}")
            }
    }

    fun optNotification(boolean: Boolean): String {
        return if (boolean) "user will receive notification" else "user won't receive notifications"
        /*
        I am too tired and it's late. I'll fix this part later
         */
    }
    /**
     * Deletes the authenticated user's profile and associated
     * uploaded profile image using an atomic Firestore batch.
     */
    fun deleteProfile() {
        if (FirebaseAuth.getInstance().currentUser?.uid != uid) return

        val db = FirebaseFirestore.getInstance()
        val batch = db.batch()

        batch.delete(
            db.collection("users").document(uid)
        )

        batch.delete(
            db.collection("images").document(
                ImageRepository.getImageId(uid, "profile")
            )
        )

        batch.commit()
            .addOnFailureListener {
                Log.e("User", "deleteProfile failed", it)
            }
    }
}
