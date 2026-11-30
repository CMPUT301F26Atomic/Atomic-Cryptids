package com.example.myapplication

import android.util.Log
import com.atomiccryptids.campsiteapp.Campsite
import com.atomiccryptids.campsiteapp.User
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions


/**
 * Represents a campsite owner and provides operations for managing
 * campsite postings, lotteries, reservations and camper notifications.
 *
 * Database operations are performed asynchronously using Firebase
 * Firestore, with callbacks reporting results for most operations.
 *
 * @property uid The campsite owner's unique Firebase user identifier.
 * @property username The campsite owner's registered username.
 * @property role The user's assigned role, fixed to "campsite owner".
 */

class CampsiteOwner(
    override val uid: String,
    override val username: String
) : User {
    override val role= "campsite owner"
    override fun optNotification (boolean: Boolean): String {
        if (boolean) {
            return "user will receive notification"
        }else { return " user wont receive notifications"}
    }


    /**
     * Creates a campsite with the specified details and availability dates.
     *
     * Associates the campsite with the currently authenticated Firebase user.
     * The availability start date is inclusive and the end date is exclusive.
     *
     * @param name Name of the campsite.
     * @param description Description of the campsite.
     * @param location Location of the campsite.
     * @param capacity Maximum number of guests.
     * @param rules Rules associated with the campsite.
     * @param availableStartDate First available date in UTC milliseconds.
     * @param availableEndDate Exclusive end date in UTC milliseconds.
     * @return The newly created Campsite object.
     */
    fun createCampsite(
        name: String,
        description: String,
        location: String,
        capacity: Int,
        rules: String,
        availableStartDate: Long,
        availableEndDate: Long
    ): Campsite {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: ""

        return Campsite(
            capacity = capacity,
            name = name,
            owner = uid,
            description = description,
            location = location,
            rules = rules,
            availableStartDate = availableStartDate,
            availableEndDate = availableEndDate
        )
    }


    fun addPhoto (){
        //todo: when function is called and picture is given an image will be added to the campsite (linked via location possibly)
    }
    fun postCampsite(campsite: Campsite, onResult: (String) -> Unit) {
        FirebaseFirestore.getInstance().collection("campsites").add(campsite.campsiteToMap)
            .addOnSuccessListener { documentReference ->
                campsite.id = documentReference.id
                onResult("Saved")
            }
            .addOnFailureListener { onResult("Error: ${it.message}") }
    }
    /**
     * The following function was provided by OpenAI, ChatGPT when prompted with
     * "How do I retrieve a list of the sites belonging to a specific site owner?"
     *
     * Retrieves all campsites belonging to the authenticated campsite owner.
     *
     * @param onResult Callback receiving the owner's campsites.
     * @param onError Callback receiving an error message if retrieval fails.
     */
    fun getOwnedCampsites(
        onResult: (List<Campsite>) -> Unit,
        onError: (String) -> Unit
    ) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid

        if (uid == null) {
            onError("No authenticated user found.")
            return
        }

        FirebaseFirestore.getInstance()
            .collection("campsites")
            .whereEqualTo("owner", uid)
            .get()
            .addOnSuccessListener { snapshot ->
                val campsites = snapshot.documents.map { doc ->
                    Campsite(
                        id = doc.id,
                        name = doc.getString("name") ?: "",
                        capacity = (doc.getLong("capacity") ?: 0).toInt(),
                        owner = doc.getString("owner") ?: "",
                        description = doc.getString("description") ?: "",
                        location = doc.getString("location") ?: "",
                        rules = doc.getString("rules") ?: "",
                        availableStartDate = doc.getLong("availableStartDate"),
                        availableEndDate = doc.getLong("availableEndDate")
                    )
                }

                onResult(campsites)
            }
            .addOnFailureListener { exception ->
                onError("Failed to load campsites: ${exception.message}")
            }
    }

    /**
     * The following function was provided by OpenAI, ChatGPT when prompted with
     * "How do we make it so that a campsite can be updated by its owner"
     *
     * Updates an existing campsite in Firestore.
     *
     * Only allows the authenticated owner of the campsite to update it.
     *
     * @param campsiteId Firestore document ID of the campsite.
     * @param updatedFields Map containing the campsite fields to update.
     * @param onResult Callback receiving the result of the operation.
     */
    fun updateCampsite(
        campsiteId: String,
        updatedFields: Map<String, Any>,
        onResult: (String) -> Unit
    ) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid

        if (uid == null) {
            onResult("Error: User is not authenticated.")
            return
        }

        val document = FirebaseFirestore.getInstance()
            .collection("campsites")
            .document(campsiteId)

        document.get()
            .addOnSuccessListener { snapshot ->
                if (!snapshot.exists()) {
                    onResult("Error: Campsite not found.")
                    return@addOnSuccessListener
                }

                if (snapshot.getString("owner") != uid) {
                    onResult("Error: You do not own this campsite.")
                    return@addOnSuccessListener
                }

                document.update(updatedFields)
                    .addOnSuccessListener {
                        onResult("Updated")
                    }
                    .addOnFailureListener {
                        onResult("Error: ${it.message}")
                    }
            }
            .addOnFailureListener {
                onResult("Error: ${it.message}")
            }
    }

    /**
     * Creates new lottery for specific campsite and saves to firebase
     *
     * @param campsiteId campsiteId is the firebase id of the selected campsite
     * @param numberOfWinners number of winners for the lottery
     * @param onResult passes success string to UI when firebase operation is complete
     */
    fun createLottery(
        campsiteIds: List<String>,
        numberOfWinners: Int,
        capacity: Int,
        waitlistCapacity: Int?,
        registrationStart: Long,
        registrationEnd: Long,
        onResult: (String) -> Unit
    ) {
        SharedLotteryRepository.create(
            ownerUid = uid,
            campsiteIds = campsiteIds,
            winners = numberOfWinners,
            capacity = capacity,
            waitlistCapacity = waitlistCapacity,
            start = registrationStart,
            end = registrationEnd,
            onResult = onResult
        )
    }

    fun addCampsiteToLottery(
        lotteryId: String,
        campsiteId: String,
        onResult: (String) -> Unit
    ) {
        SharedLotteryRepository.changeCampsite(
            ownerUid = uid,
            lotteryId = lotteryId,
            campsiteId = campsiteId,
            add = true,
            onResult = onResult
        )
    }

    fun removeCampsiteFromLottery(
        lotteryId: String,
        campsiteId: String,
        onResult: (String) -> Unit
    ) {
        SharedLotteryRepository.changeCampsite(
            ownerUid = uid,
            lotteryId = lotteryId,
            campsiteId = campsiteId,
            add = false,
            onResult = onResult
        )
    }

    /**
    * Loads the waiting list of the active lottery for a campsite.
    *
    * @param campsite the campsite whose lottery waiting list is loaded
    * @param onResult called with the uids of the people on the waiting list
    * @param onError called with a message if there is no lottery or loading fails
    */
    fun getWaitlist(campsite: Campsite, onResult: (List<String>) -> Unit, onError: (String) -> Unit) {

        // This block of code was written with help from Claude, prompted with:
        // "How do I find a Firestore document that has a certain value in one of its lists"
        // (followed the outline from joinWaitlist)
        val db = FirebaseFirestore.getInstance()
        db.collection("lotteries")
            .whereArrayContains("campsiteIds", campsite.id)
            .get()
            .addOnSuccessListener { result ->
                if (result.isEmpty) {
                    onError("This campsite has no lottery")
                    return@addOnSuccessListener
                }

                val lottery = result.documents
                    .filter {
                        it.getBoolean("drawCompleted") != true
                    }
                    .minByOrNull {
                        it.getLong("registrationEndDate") ?: Long.MAX_VALUE
                    }

                if (lottery == null) {
                    onError("This campsite has no upcoming or active lottery")
                    return@addOnSuccessListener
                }
                val waitlist = lottery.get("waitlist") as? List<*> ?: emptyList<String>()
                onResult(waitlist.map { it.toString() })
            }
            .addOnFailureListener { error ->
                onError("Could not find lottery: " + error.message)
            }

    }
    fun rejectReservation(
        reservationId: String,
        onResult: (String) -> Unit
    ) {
        ReservationRejectionRepository.reject(
            ownerUid = uid,
            reservationId = reservationId,
            onResult = onResult
        )
    }

    /**
    * Loads the entrants of the active lottery for a campsite.
    *
    * @param campsite the campsite whose lottery entrants are loaded
    * @param onResult called with the uids of the people in the lottery
    * @param onError called with a message if there is no lottery or loading fails
    */
    fun getLotteryEntrants(campsite: Campsite, onResult: (List<String>) -> Unit, onError: (String) -> Unit) {

        val db = FirebaseFirestore.getInstance()
        db.collection("lotteries")
            .whereArrayContains("campsiteIds", campsite.id)
            .get()
            .addOnSuccessListener { result ->
                if (result.isEmpty) {
                    onError("This campsite has no lottery")
                    return@addOnSuccessListener
                }

                val lottery = result.documents
                    .filter {
                        it.getBoolean("drawCompleted") != true
                    }
                    .minByOrNull {
                        it.getLong("registrationEndDate") ?: Long.MAX_VALUE
                    }

                if (lottery == null) {
                    onError("This campsite has no upcoming or active lottery")
                    return@addOnSuccessListener
                }
                val entrants = lottery.get("entrants") as? List<*> ?: emptyList<String>()
                onResult(entrants.map { it.toString() })
            }
            .addOnFailureListener { error ->
                onError("Could not find lottery: " + error.message)
            }
    }
    /**
     * Resolves participant UIDs to their usernames.
     *
     * @param userIds The participant UIDs.
     * @param onResult Callback receiving a map of UIDs to usernames.
     *
     * The following function was written with assistance from OpenAI ChatGPT when prompted with:
     *
     * "Please assist in creating a function to retrieve usernames based on UID"
     */
    fun getUsernames(
        userIds: List<String>,
        onResult: (Map<String, String>) -> Unit
    ) {
        val ids = userIds.distinct()
        val usernames = mutableMapOf<String, String>()

        if (ids.isEmpty()) {
            onResult(emptyMap())
            return
        }

        val db = FirebaseFirestore.getInstance()

        for (uid in ids) {
            db.collection("users")
                .document(uid)
                .get()
                .addOnCompleteListener { task ->
                    usernames[uid] = if (task.isSuccessful) {
                        val doc = task.result

                        if (doc.exists()) {
                            doc.getString("username") ?: uid
                        } else {
                            "Deleted user"
                        }
                    } else {
                        uid
                    }

                    if (usernames.size == ids.size) {
                        onResult(usernames.toMap())
                    }
                }
        }
    }


    /**
     * Sends a notification to a group of campers and records
     * the delivery results in the owner's notification history.
     *
     * @param receivers The UIDs of the intended recipients.
     * @param type The recipient group, either entrants or waitlist.
     * @param message The notification content.
     * @param campsiteName The associated campsite name.
     * @param onResult Callback reporting delivery and logging results.
     */
    fun sendNotification(
        receivers: List<String>,
        type: String,
        message: String,
        campsiteName: String,
        onResult: (String) -> Unit
    ) {
        if (message.isBlank()) {
            onResult("Please write a message first")
            return
        }

        val recipients = receivers
            .filter { it.isNotBlank() }
            .distinct()

        if (recipients.isEmpty()) {
            onResult("There is no one to send it to")
            return
        }

        var sent = 0
        var skipped = 0
        var failed = 0
        var remaining = recipients.size

        for (camperUid in recipients) {
            Notification.send(
                uid = camperUid,
                senderId = uid,
                type = type,
                message = message.trim(),
                campsiteName = campsiteName,
                onResult = { result ->

                    when (result) {
                        DeliveryResult.SENT -> sent++
                        DeliveryResult.SKIPPED -> skipped++
                        DeliveryResult.FAILED -> failed++
                    }

                    remaining--

                    if (remaining == 0) {
                        val sentData = hashMapOf(
                            "senderId" to uid,
                            "type" to type,
                            "message" to message.trim(),
                            "campsiteName" to campsiteName,
                            "sentAt" to System.currentTimeMillis(),
                            "recipientCount" to recipients.size,
                            "sentCount" to sent,
                            "skippedCount" to skipped,
                            "failedCount" to failed
                        )

                        val summary = "Sent: $sent | " +
                                "Opted out: $skipped | Failed: $failed"

                        FirebaseFirestore.getInstance()
                            .collection("sentNotifications")
                            .add(sentData)
                            .addOnSuccessListener {
                                onResult(summary)
                            }
                            .addOnFailureListener {
                                onResult(
                                    "$summary. Could not save notification history."
                                )
                            }
                    }
                }
            )
        }
    }
}