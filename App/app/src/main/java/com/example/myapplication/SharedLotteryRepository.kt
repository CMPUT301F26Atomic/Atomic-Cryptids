package com.example.myapplication

import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source

/**
 * Model for lotteries
 */
object SharedLotteryRepository {
    private val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    private fun requireSignedInOwner(ownerUid: String) {
        require(
            ownerUid.isNotBlank() &&
                    FirebaseAuth.getInstance().currentUser?.uid == ownerUid
        ) {
            "Please sign in as the campsite owner."
        }
    }

    private fun membershipVersion(
        campsite: DocumentSnapshot
    ): Long {
        return campsite.getLong("lotteryMembershipVersion") ?: 0L
    }

    private fun campsiteIds(
        lottery: DocumentSnapshot
    ): List<String> {
        return (lottery.get("campsiteIds") as? List<*>)
            ?.filterIsInstance<String>()
            .orEmpty()
    }

    private fun overlaps(
        lottery: DocumentSnapshot,
        start: Long,
        end: Long
    ): Boolean {
        if (
            !lottery.exists() ||
            lottery.getBoolean("drawCompleted") == true
        ) {
            return false
        }

        val otherStart =
            lottery.getLong("registrationStartDate")
                ?: lottery.getLong("startDate")
                ?: return false

        val otherEnd =
            lottery.getLong("registrationEndDate")
                ?: lottery.getLong("endDate")
                ?: return false

        return start <= otherEnd && end >= otherStart
    }

    fun changeCampsite(
        ownerUid: String,
        lotteryId: String,
        campsiteId: String,
        add: Boolean,
        onResult: (String) -> Unit
    ) {
        try {
            requireSignedInOwner(ownerUid)
            require(lotteryId.isNotBlank() && campsiteId.isNotBlank()) {
                "Missing lottery or campsite ID."
            }
        } catch (error: Exception) {
            onResult("Error: ${error.message}")
            return
        }

        val campsiteRef = db.collection("campsites")
            .document(campsiteId)

        val lotteryRef = db.collection("lotteries")
            .document(lotteryId)

        // Read before checking other lotteries so concurrent campsite
        // membership changes can be detected inside the transaction.
        campsiteRef.get(Source.SERVER)
            .addOnSuccessListener { baseline ->
                db.collection("lotteries")
                    .whereArrayContains("campsiteIds", campsiteId)
                    .get(Source.SERVER)
                    .addOnSuccessListener { candidates ->
                        db.runTransaction { transaction ->
                            val campsite = transaction.get(campsiteRef)
                            val lottery = transaction.get(lotteryRef)

                            val otherLotteries = candidates.documents
                                .filter { it.id != lotteryId }
                                .map {
                                    transaction.get(it.reference)
                                }

                            check(campsite.exists() && lottery.exists()) {
                                "Campsite or lottery no longer exists."
                            }

                            check(
                                membershipVersion(campsite) ==
                                        membershipVersion(baseline)
                            ) {
                                "Campsite changed. Please retry."
                            }

                            val start =
                                lottery.getLong("registrationStartDate")

                            val end =
                                lottery.getLong("registrationEndDate")

                            val currentIds = campsiteIds(lottery)

                            val updatedIds =
                                SharedLotteryPolicy.changeMembership(
                                    currentIds = currentIds,
                                    campsiteId = campsiteId,
                                    campsiteOwner =
                                        campsite.getString("owner"),
                                    actingOwner = ownerUid,
                                    add = add,
                                    drawCompleted =
                                        lottery.getBoolean("drawCompleted") == true,
                                    registrationEnd = end,
                                    now = System.currentTimeMillis()
                                )

                            if (add && campsiteId !in currentIds) {
                                check(start != null && end != null) {
                                    "Lottery registration dates are missing."
                                }

                                check(
                                    otherLotteries.none {
                                        overlaps(it, start, end)
                                    }
                                ) {
                                    "This campsite already belongs to another " +
                                            "lottery during these dates."
                                }
                            }

                            if (updatedIds != currentIds) {
                                transaction.update(
                                    lotteryRef,
                                    "campsiteIds",
                                    updatedIds
                                )

                                transaction.update(
                                    campsiteRef,
                                    "lotteryMembershipVersion",
                                    membershipVersion(campsite) + 1
                                )
                            }

                            Unit
                        }
                            .addOnSuccessListener {
                                onResult(
                                    if (add) {
                                        "Campsite added to shared lottery."
                                    } else {
                                        "Your campsite was removed."
                                    }
                                )
                            }
                            .addOnFailureListener {
                                onResult("Error: ${it.message}")
                            }
                    }
                    .addOnFailureListener {
                        onResult("Error: ${it.message}")
                    }
            }
            .addOnFailureListener {
                onResult("Error: ${it.message}")
            }
    }

    fun create(
        ownerUid: String,
        campsiteIds: List<String>,
        winners: Int,
        capacity: Int,
        waitlistCapacity: Int?,
        start: Long,
        end: Long,
        onResult: (String) -> Unit
    ) {
        try {
            requireSignedInOwner(ownerUid)

            require(campsiteIds.isNotEmpty()) {
                "Select at least one campsite."
            }

            require(winners > 0 && capacity > 0) {
                "Winner count and capacity must be positive."
            }

            require(
                waitlistCapacity == null || waitlistCapacity >= 0
            ) {
                "Invalid waitlist capacity."
            }

            require(start < end && end > System.currentTimeMillis()) {
                "Choose valid dates with a future closing date."
            }
        } catch (error: Exception) {
            onResult("Error: ${error.message}")
            return
        }

        val campsiteRefs = campsiteIds.distinct().map {
            db.collection("campsites").document(it)
        }

        Tasks.whenAllSuccess<DocumentSnapshot>(
            campsiteRefs.map { it.get(Source.SERVER) }
        )
            .addOnSuccessListener { baselines ->
                val conflictQueries = campsiteRefs.map { campsiteRef ->
                    db.collection("lotteries")
                        .whereArrayContains(
                            "campsiteIds",
                            campsiteRef.id
                        )
                        .get(Source.SERVER)
                }

                Tasks.whenAllSuccess<
                        com.google.firebase.firestore.QuerySnapshot
                        >(conflictQueries)
                    .addOnSuccessListener { results ->
                        val otherLotteryRefs = results
                            .flatMap { it.documents }
                            .distinctBy { it.id }
                            .map { it.reference }

                        val newLotteryRef =
                            db.collection("lotteries").document()

                        db.runTransaction { transaction ->
                            val campsites = campsiteRefs.map {
                                transaction.get(it)
                            }

                            val otherLotteries = otherLotteryRefs.map {
                                transaction.get(it)
                            }

                            campsites.forEachIndexed { index, campsite ->
                                check(
                                    campsite.exists() &&
                                            campsite.getString("owner") == ownerUid
                                ) {
                                    "You can only create lotteries " +
                                            "with your own campsites."
                                }

                                check(
                                    membershipVersion(campsite) ==
                                            membershipVersion(baselines[index])
                                ) {
                                    "Campsite changed. Please retry."
                                }
                            }

                            check(
                                otherLotteries.none {
                                    overlaps(it, start, end)
                                }
                            ) {
                                "A selected campsite already has a " +
                                        "lottery during these dates."
                            }

                            val data = mutableMapOf<String, Any>(
                                "ownerId" to ownerUid,
                                "campsiteIds" to campsiteRefs.map { it.id },
                                "numberOfWinners" to winners,
                                "capacity" to capacity,
                                "registrationStartDate" to start,
                                "registrationEndDate" to end,
                                "startDate" to start,
                                "endDate" to end,
                                "entrants" to emptyList<String>(),
                                "waitlist" to emptyList<String>(),
                                "drawCompleted" to false
                            )

                            if (waitlistCapacity != null) {
                                data["waitlistCapacity"] = waitlistCapacity
                            }

                            transaction.set(newLotteryRef, data)

                            campsites.forEach { campsite ->
                                transaction.update(
                                    campsite.reference,
                                    "lotteryMembershipVersion",
                                    membershipVersion(campsite) + 1
                                )
                            }

                            Unit
                        }
                            .addOnSuccessListener {
                                onResult("Lottery created.")
                            }
                            .addOnFailureListener {
                                onResult("Error: ${it.message}")
                            }
                    }
                    .addOnFailureListener {
                        onResult("Error: ${it.message}")
                    }
            }
            .addOnFailureListener {
                onResult("Error: ${it.message}")
            }
    }

    fun updateSettings(
        ownerUid: String,
        lotteryId: String,
        winners: Int,
        capacity: Int,
        waitlistCapacity: Int?,
        onResult: (String) -> Unit
    ) {
        try {
            requireSignedInOwner(ownerUid)

            require(
                winners > 0 &&
                        capacity > 0 &&
                        (waitlistCapacity == null || waitlistCapacity >= 0)
            ) {
                "Invalid winner count or capacity."
            }
        } catch (error: Exception) {
            onResult("Error: ${error.message}")
            return
        }

        val lotteryRef = db.collection("lotteries")
            .document(lotteryId)

        db.runTransaction { transaction ->
            val lottery = transaction.get(lotteryRef)

            check(lottery.getString("ownerId") == ownerUid) {
                "Only the creator can edit lottery settings."
            }

            check(
                SharedLotteryPolicy.canChange(
                    lottery.getBoolean("drawCompleted") == true,
                    lottery.getLong("registrationEndDate"),
                    System.currentTimeMillis()
                )
            ) {
                "Lottery is closed."
            }

            val campsites = campsiteIds(lottery).map {
                transaction.get(
                    db.collection("campsites").document(it)
                )
            }

            check(campsites.all { it.getString("owner") == ownerUid }) {
                "Settings are fixed while another owner's campsite is included."
            }

            val entrantCount =
                (lottery.get("entrants") as? List<*>)?.size ?: 0

            val waitingCount =
                (lottery.get("waitlist") as? List<*>)?.size ?: 0

            check(
                capacity >= entrantCount &&
                        (waitlistCapacity == null ||
                                waitlistCapacity >= waitingCount)
            ) {
                "Capacity cannot be below the number of current entrants."
            }

            transaction.update(
                lotteryRef,
                mapOf(
                    "numberOfWinners" to winners,
                    "capacity" to capacity,
                    "waitlistCapacity" to (
                            waitlistCapacity
                                ?: com.google.firebase.firestore.FieldValue.delete()
                            )
                )
            )

            Unit
        }
            .addOnSuccessListener {
                onResult("Lottery settings updated.")
            }
            .addOnFailureListener {
                onResult("Error: ${it.message}")
            }
    }
    fun updateDates(
        ownerUid: String,
        lotteryId: String,
        start: Long,
        end: Long,
        onResult: (String) -> Unit
    ) {
        if (
            ownerUid.isBlank() ||
            FirebaseAuth.getInstance().currentUser?.uid != ownerUid
        ) {
            onResult("Error: Please sign in as the lottery creator.")
            return
        }

        if (start >= end || end <= System.currentTimeMillis()) {
            onResult("Error: Choose valid dates with a future closing date.")
            return
        }

        val lotteryRef = db.collection("lotteries").document(lotteryId)

        lotteryRef.get(Source.SERVER)
            .addOnSuccessListener { original ->
                if (original.getString("ownerId") != ownerUid) {
                    onResult("Error: Only the original creator can change dates.")
                    return@addOnSuccessListener
                }

                val originalIds = (original.get("campsiteIds") as? List<*>)
                    .orEmpty()
                    .filterIsInstance<String>()

                val campsiteRefs = originalIds.distinct().map {
                    db.collection("campsites").document(it)
                }

                Tasks.whenAllSuccess<DocumentSnapshot>(
                    campsiteRefs.map { it.get(Source.SERVER) }
                ).addOnSuccessListener { baselines ->

                    db.collection("lotteries")
                        .get(Source.SERVER)
                        .addOnSuccessListener { allLotteries ->
                            val conflictRefs = allLotteries.documents
                                .filter { candidate ->
                                    candidate.id != lotteryId &&
                                            (candidate.get("campsiteIds") as? List<*>)
                                                .orEmpty()
                                                .any { it in originalIds }
                                }
                                .map { it.reference }

                            db.runTransaction { transaction ->
                                val lottery = transaction.get(lotteryRef)

                                val campsites = campsiteRefs.map {
                                    transaction.get(it)
                                }

                                val conflicts = conflictRefs.map {
                                    transaction.get(it)
                                }

                                val currentIds =
                                    (lottery.get("campsiteIds") as? List<*>)
                                        .orEmpty()
                                        .filterIsInstance<String>()

                                check(lottery.getString("ownerId") == ownerUid) {
                                    "Only the original creator can change dates."
                                }

                                check(
                                    SharedLotteryPolicy.canChange(
                                        lottery.getBoolean("drawCompleted") == true,
                                        lottery.getLong("registrationEndDate"),
                                        System.currentTimeMillis()
                                    )
                                ) {
                                    "Closed or completed lotteries cannot be rescheduled."
                                }

                                check(end > System.currentTimeMillis()) {
                                    "The new closing date must be in the future."
                                }

                                check(currentIds.toSet() == originalIds.toSet()) {
                                    "Lottery membership changed. Please retry."
                                }

                                campsites.forEachIndexed { index, campsite ->
                                    check(campsite.exists()) {
                                        "A campsite no longer exists."
                                    }

                                    val currentVersion =
                                        campsite.getLong("lotteryMembershipVersion") ?: 0L

                                    val originalVersion =
                                        baselines[index]
                                            .getLong("lotteryMembershipVersion") ?: 0L

                                    check(currentVersion == originalVersion) {
                                        "A campsite's lotteries changed. Please retry."
                                    }
                                }

                                check(
                                    conflicts.none { candidate ->
                                        val candidateIds =
                                            (candidate.get("campsiteIds") as? List<*>)
                                                .orEmpty()

                                        candidateIds.any { it in currentIds } &&
                                                overlaps(candidate, start, end)
                                    }
                                ) {
                                    "These dates overlap another lottery " +
                                            "for an included campsite."
                                }

                                transaction.update(
                                    lotteryRef,
                                    mapOf(
                                        "registrationStartDate" to start,
                                        "registrationEndDate" to end,
                                        "startDate" to start,
                                        "endDate" to end
                                    )
                                )

                                // Coordinate with concurrent membership/date changes.
                                campsites.forEach { campsite ->
                                    transaction.update(
                                        campsite.reference,
                                        "lotteryMembershipVersion",
                                        (
                                                campsite.getLong("lotteryMembershipVersion")
                                                    ?: 0L
                                                ) + 1
                                    )
                                }

                                Unit
                            }
                                .addOnSuccessListener {
                                    onResult(
                                        "Lottery dates updated for all participants."
                                    )
                                }
                                .addOnFailureListener {
                                    onResult("Error: ${it.message}")
                                }
                        }
                        .addOnFailureListener {
                            onResult("Error: ${it.message}")
                        }
                }
                    .addOnFailureListener {
                        onResult("Error: ${it.message}")
                    }
            }
            .addOnFailureListener {
                onResult("Error: ${it.message}")
            }
    }
}