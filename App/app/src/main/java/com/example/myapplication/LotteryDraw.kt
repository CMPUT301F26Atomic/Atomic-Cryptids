package com.example.myapplication

import com.google.firebase.firestore.FirebaseFirestore
import kotlin.random.Random

/**
 * Draws lottery winners once a lottery's registration period has ended.
 * The draw runs lazily whenever [runDraws] is called. A firestore transatcion 
 * on drawCompleted keeps the process atomic, so concurrent devices can never
 * draw the same lottery multiple times.
 *
 * Only people in the lottery's entrants list are drawn
 * People on the waiting list are not part of the draw
 */
object LotteryDraw {

    fun pickWinners(entrants: List<String>, numberOfWinners: Int, random: Random = Random.Default): List<String> =
        if (entrants.size <= numberOfWinners) entrants
        else entrants.shuffled(random).take(numberOfWinners)

    fun isDrawDue(nowMillis: Long, registrationEnd: Long?, drawCompleted: Boolean): Boolean =
        !drawCompleted && registrationEnd != null && nowMillis >= registrationEnd

    /**
    * Looks up the names of a lottery's campsites and joins them into one string,
    * so it can be used in the win and lose notifications.
    *
    * @param campsiteIds the ids of the campsites in the lottery
    * @param onResult called with the names, for example "Elk Island, Jasper Ridge"
    */
    fun getCampsiteNames(campsiteIds: List<String>, onResult: (String) -> Unit) {
        if (campsiteIds.isEmpty()) {
            onResult("a campsite")
            return
        }

        val db = FirebaseFirestore.getInstance()
        // This block of code was written with help from Claude AI, prompted with:
        // "How do I wait until multiple Firestore reads in a loop are all finished before using the results"
        val campsiteNames = mutableListOf<String>()
        var remaining = campsiteIds.size

        for (campsiteId in campsiteIds) {
            db.collection("campsites").document(campsiteId)
                .get()
                .addOnSuccessListener { campsiteDoc ->
                    val name = campsiteDoc.getString("name")
                    if (name != null) {
                        campsiteNames.add(name)
                    }
                }
                .addOnCompleteListener {
                    remaining -= 1
                    if (remaining == 0) {
                        onResult(campsiteNames.joinToString(", "))
                    }
                }
        }
    }

    fun runDraws(onComplete: (String) -> Unit = {}) {
        val db = FirebaseFirestore.getInstance()
        db.collection("lotteries")
            .whereEqualTo("drawCompleted", false)
            .get()
            .addOnSuccessListener { snap ->
                val due = snap.documents.filter {
                    isDrawDue(System.currentTimeMillis(), it.getLong("registrationEndDate"), false)
                }
                if (due.isEmpty()) {
                    onComplete("No draws due")
                    return@addOnSuccessListener
                }
                var remaining = due.size
                due.forEach { doc ->

                    var lotteryPool = listOf<String>()
                    var lotteryWinners = listOf<String>()

                    db.runTransaction { transaction ->
                        val fresh = transaction.get(doc.reference)
                        if (fresh.getBoolean("drawCompleted") != false) {
                            throw IllegalStateException("This lottery has already been drawn.")
                        }
                        if (!isDrawDue(System.currentTimeMillis(), fresh.getLong("registrationEndDate"), false)) {
                            throw IllegalStateException("Draw is not due yet.")
                        }
                        val entrants = (fresh.get("entrants") as? List<*>)
                            .orEmpty().filterIsInstance<String>()
                        val pool = entrants.distinct()
                        val winnersCount = (fresh.getLong("numberOfWinners") ?: 0L).toInt()

                        val winners = pickWinners(pool, winnersCount)
                        lotteryPool = pool
                        lotteryWinners = winners

                        transaction.update(
                            doc.reference, mapOf(
                                "winners" to winners,
                                "drawCompleted" to true,
                                "drawnAt" to System.currentTimeMillis(),
                            )
                        )
                        null

                    }.addOnSuccessListener {
                        val campsiteIds = (doc.get("campsiteIds") as? List<*>).orEmpty().filterIsInstance<String>()
                        getCampsiteNames(campsiteIds) { campsiteNames ->
                            for (uid in lotteryPool) {
                                if (uid in lotteryWinners) {
                                    Notification.send(uid, "system", "win", "You won the lottery for $campsiteNames! You can now reserve your campsite.")
                                } else {
                                    Notification.send(uid, "system", "lose", "You were not selected in the lottery for $campsiteNames.")
                                }
                            }
                        }

                    }.addOnCompleteListener {
                        remaining--
                        if (remaining == 0) onComplete("Draws completed")
                    }
                }
            }
            .addOnFailureListener { onComplete("Error: ${it.message}") }
    }
}
