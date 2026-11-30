package com.atomiccryptids.campsiteapp

import com.google.firebase.firestore.FirebaseFirestore
/**
 * A booking of one campsite by one user for a date range.
 *
 * Purpose: the shared model for reservation user stories
 *
 * Design rationale: an immutable data class, state changes produce a copy,
 * so a reservation held by the UI can never be mutated.
 * Date ranges are half-open i.e. start is included but end date is excluded,
 * so one user's checkout day can be the next user's check-in day.
 * A campsite is identified uniquely by (name + location).
 *
 * @param id Firestore document id
 * @param campsiteName name of the reserved campsite
 * @param campsiteLocation location of the reserved campsite
 * @param userId Firebase uid of the user
 * @param startDateMillis first reserved day
 * @param endDateMillis day the reservation ends
 * @param status lifecycle state
 */
data class Reservation(
    val id: String = "",
    val campsiteId: String = "",
    val campsiteName: String,
    val campsiteLocation: String,
    val userId: String,
    val startDateMillis: Long,
    val endDateMillis: Long,
    val status: Status = Status.ACTIVE,
) {

    enum class Status { ACTIVE, CANCELLED, COMPLETED, REJECTED }

    init {
        require(endDateMillis > startDateMillis) { "Reservation must end after it starts" }
        require(userId.isNotBlank()) { "Reservation needs a userId" }
    }

    fun isActive(): Boolean = status == Status.ACTIVE

    fun overlaps(other: Reservation): Boolean =
        sameCampsite(other) &&
            isActive() && other.isActive() &&
            startDateMillis < other.endDateMillis && other.startDateMillis < endDateMillis

    private fun sameCampsite(other: Reservation): Boolean =
        if (campsiteId.isNotBlank() && other.campsiteId.isNotBlank()) {
            campsiteId == other.campsiteId
        } else {
            campsiteName == other.campsiteName && campsiteLocation == other.campsiteLocation
        }

    fun toMap(): Map<String, Any> = mapOf(
        "campsiteId" to campsiteId,
        "campsiteName" to campsiteName,
        "campsiteLocation" to campsiteLocation,
        "userId" to userId,
        "startDateMillis" to startDateMillis,
        "endDateMillis" to endDateMillis,
        "status" to status.name,
    )

    fun save(onResult: (String) -> Unit) {
        FirebaseFirestore.getInstance().collection(COLLECTION).add(toMap())
            .addOnSuccessListener { onResult("Saved") }
            .addOnFailureListener { onResult("Error: ${it.message}") }
    }

    fun cancel(onResult: (String) -> Unit) {
        if (id.isBlank()) {
            onResult("Error: reservation was never saved")
            return
        }

        val uid = com.google.firebase.auth.FirebaseAuth
            .getInstance().currentUser?.uid

        if (uid == null) {
            onResult("Error: Please sign in")
            return
        }

        val db = FirebaseFirestore.getInstance()
        val ref = db.collection(COLLECTION).document(id)

        db.runTransaction { transaction ->
            val snapshot = transaction.get(ref)

            check(snapshot.getString("userId") == uid) {
                "You can only cancel your own reservation"
            }

            check(snapshot.getString("status") == Status.ACTIVE.name) {
                "Reservation is no longer active"
            }

            transaction.update(ref, "status", Status.CANCELLED.name)
            Unit
        }
            .addOnSuccessListener {
                onResult("Cancelled")
            }
            .addOnFailureListener {
                onResult("Error: ${it.message}")
            }
    }
    fun canBeRejected(nowMillis: Long): Boolean =
        status == Status.ACTIVE && startDateMillis > nowMillis

    fun isHistory(nowMillis: Long): Boolean =
        status == Status.REJECTED ||
                status == Status.CANCELLED ||
                status == Status.COMPLETED ||
                endDateMillis <= nowMillis

    companion object {
        const val COLLECTION = "reservations"

        /** Rebuilds a reservation from Firestore data */
        fun fromMap(id: String, data: Map<String, Any?>): Reservation? = runCatching {
            Reservation(
                id = id,
                campsiteId = data["campsiteId"] as? String ?: "",
                campsiteName = data["campsiteName"] as? String ?: "",
                campsiteLocation = data["campsiteLocation"] as? String ?: "",
                userId = data["userId"] as String,
                startDateMillis = data["startDateMillis"] as Long,
                endDateMillis = data["endDateMillis"] as Long,
                status = Status.valueOf(data["status"] as String),
            )
        }.getOrNull()

        fun fetchAllForCampsite(
            campsiteId: String,
            onResult: (List<Reservation>) -> Unit,
            onError: (String) -> Unit,
        ) {
            FirebaseFirestore.getInstance().collection(COLLECTION)
                .whereEqualTo("campsiteId", campsiteId)
                .get()
                .addOnSuccessListener { result ->
                    val reservations = result.documents
                        .mapNotNull { fromMap(it.id, it.data ?: return@mapNotNull null) }
                        .sortedByDescending { it.startDateMillis }
                    onResult(reservations)
                }
                .addOnFailureListener { onError("Error: ${it.message}") }
        }

        fun fetchActiveForCampsite(
            campsiteId: String,
            onResult: (List<Reservation>) -> Unit,
            onError: (String) -> Unit,
        ) {
            FirebaseFirestore.getInstance().collection(COLLECTION)
                .whereEqualTo("campsiteId", campsiteId)
                .whereEqualTo("status", Status.ACTIVE.name)
                .get()
                .addOnSuccessListener { result ->
                    val reservations = result.documents
                        .mapNotNull { fromMap(it.id, it.data ?: return@mapNotNull null) }
                        .sortedBy { it.startDateMillis }
                    onResult(reservations)
                }
                .addOnFailureListener { onError("Error: ${it.message}") }
        }

        fun fetchActiveForUser(
            userId: String,
            onResult: (List<Reservation>) -> Unit,
            onError: (String) -> Unit,
        ) {
            FirebaseFirestore.getInstance().collection(COLLECTION)
                .whereEqualTo("userId", userId)
                .whereEqualTo("status", Status.ACTIVE.name)
                .get()
                .addOnSuccessListener { result ->
                    val reservations = result.documents
                        .mapNotNull { fromMap(it.id, it.data ?: return@mapNotNull null) }
                        .filter { it.endDateMillis > System.currentTimeMillis() }
                        .sortedByDescending { it.startDateMillis }
                    onResult(reservations)
                }
                .addOnFailureListener { onError("Error: ${it.message}") }
        }
        // similar to the function above but shows reservations that are not active
        fun fetchPastForUser(
            userId: String,
            onResult: (List<Reservation>) -> Unit,
            onError: (String) -> Unit,
        ) {
            FirebaseFirestore.getInstance().collection(COLLECTION)
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener { result ->
                    val reservations = result.documents
                        .mapNotNull { fromMap(it.id, it.data ?: return@mapNotNull null) }
                        .filter {
                            it.endDateMillis <= System.currentTimeMillis() && it.status != Status.CANCELLED
                        }
                        .sortedByDescending { it.startDateMillis }
                    onResult(reservations)
                }
                .addOnFailureListener { onError("Error: ${it.message}") }
        }
        fun observe(
            field: String,
            value: String,
            onResult: (List<Reservation>) -> Unit,
            onError: (String) -> Unit
        ): com.google.firebase.firestore.ListenerRegistration {
            return FirebaseFirestore.getInstance()
                .collection(COLLECTION)
                .whereEqualTo(field, value)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        onError("Error: ${error.message}")
                    } else if (snapshot != null) {
                        val reservations = snapshot.documents
                            .mapNotNull { document ->
                                fromMap(
                                    document.id,
                                    document.data ?: emptyMap()
                                )
                            }
                            .sortedByDescending { it.startDateMillis }

                        onResult(reservations)
                    }
                }
        }


    }
}
