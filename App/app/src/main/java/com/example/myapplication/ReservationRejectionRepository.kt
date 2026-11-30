package com.example.myapplication

import com.atomiccryptids.campsiteapp.Reservation
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Rejects an upcoming reservation and creates its inbox message
 * in the same transaction.
 */
object ReservationRejectionRepository {

    fun reject(
        ownerUid: String,
        reservationId: String,
        onResult: (String) -> Unit
    ) {
        val signedInUid = FirebaseAuth.getInstance().currentUser?.uid

        if (ownerUid.isBlank() || signedInUid != ownerUid) {
            onResult("Error: Please sign in as the campsite owner")
            return
        }

        if (reservationId.isBlank()) {
            onResult("Error: Reservation was never saved")
            return
        }

        val db = FirebaseFirestore.getInstance()

        val reservationRef = db.collection(Reservation.COLLECTION)
            .document(reservationId)

        // One fixed message ID per rejection prevents duplicate messages.
        val messageRef = db.collection("messages")
            .document("rejection_$reservationId")

        db.runTransaction { transaction ->
            val snapshot = transaction.get(reservationRef)

            val reservation = Reservation.fromMap(
                snapshot.id,
                snapshot.data ?: emptyMap()
            ) ?: error("Reservation not found")

            check(reservation.campsiteId.isNotBlank()) {
                "Reservation has no campsite ID"
            }

            val campsiteRef = db.collection("campsites")
                .document(reservation.campsiteId)

            val campsite = transaction.get(campsiteRef)

            check(campsite.getString("owner") == ownerUid) {
                "You do not own this campsite"
            }

            check(reservation.canBeRejected(System.currentTimeMillis())) {
                "Only upcoming active reservations can be rejected"
            }

            val message =
                "Your reservation for ${reservation.campsiteName}, " +
                        "${formatUtcDate(reservation.startDateMillis)} – " +
                        "${formatUtcDate(reservation.endDateMillis)}, " +
                        "was rejected by the campsite owner. " +
                        "These dates are now available for booking."

            transaction.update(
                reservationRef,
                mapOf(
                    "status" to Reservation.Status.REJECTED.name,
                    "rejectedBy" to ownerUid,
                    "rejectedAt" to FieldValue.serverTimestamp()
                )
            )

            transaction.set(
                messageRef,
                mapOf(
                    "senderId" to ownerUid,
                    "recipientId" to reservation.userId,
                    "campsiteId" to reservation.campsiteId,
                    "reservationId" to reservation.id,
                    "message" to message,
                    "sentAt" to System.currentTimeMillis(),
                    "type" to "RESERVATION_REJECTED"
                )
            )

            Unit
        }
            .addOnSuccessListener {
                onResult("Reservation rejected. Camper notified in Messages.")
            }
            .addOnFailureListener {
                onResult("Error: ${it.message}")
            }
    }
}