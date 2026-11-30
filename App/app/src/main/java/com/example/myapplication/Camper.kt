package com.example.myapplication

import android.util.Log
import com.atomiccryptids.campsiteapp.Campsite
import com.atomiccryptids.campsiteapp.User
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

class Camper(
    override val uid: String,
    override val username: String,
    private var name:String = "",
    private var email:String = "",
    private var phone:String = ""
): User {
    override val role = "camper"
    val id: String get() = uid
    private var notificationSetting = true

    fun setName(newName: String) {
        name = newName
    }

    fun setEmail(newEmail: String) {
        email = newEmail
    }

    fun setPhone(newPhone:String) {
        phone = newPhone
    }

    fun getName(): String {
        return name
    }

    fun getEmail(): String {
        return email
    }

    fun getPhone(): String {
        return phone
    }

    /**
    * Returns whether the camper wants to receive notifications.
    * The value is loaded from Firestore by loadPersonalInfo
    *
    * @return true if notifications are on, false if the camper opted out
    */
    fun getNotificationSetting(): Boolean {
        return notificationSetting
    }

    /**
     * @param boolean is the state of the user's optnotification setting.
     * If true, user will receive notifications and this information will be recorded in firebase.
     */

    override fun optNotification (boolean: Boolean) : String {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid != null) {
            FirebaseFirestore.getInstance().collection("users").document(uid)
                .set(mapOf("notifications" to boolean), SetOptions.merge())
                .addOnFailureListener { Log.e("User", "optNotification failed", it) }
        }
        if (boolean) {
            return "You will receive notifications"
        } else {
            return "You will not receive notifications"
        }
    }
    /**
     * Saves the camper's personal information to Firestore without
     * modifying their existing account data or preferences.
     *
     * @param onResult Callback that receives a success message if the
     * information is saved successfully, or an error message if the
     * operation fails.
     */
    fun savePersonalInfo(onResult: (String) -> Unit) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid

        if (uid == null) {
            onResult("Error: User not authenticated")
            return
        }

        FirebaseFirestore.getInstance().collection("users").document(uid)
            .set(
                mapOf(
                    "name" to name,
                    "email" to email,
                    "phone" to phone
                ),
                SetOptions.merge()
            )
            .addOnSuccessListener {
                onResult("Personal information saved")
            }
            .addOnFailureListener {
                onResult("Error: ${it.message}")
            }
    }

    /**
     * Retrieves the camper's saved personal information from Firestore
     * and updates the corresponding attributes of the camper object.
     *
     * @param onResult Callback that receives a success message or an
     * error message if the information could not be retrieved.
     */
    fun loadPersonalInfo(onResult: (String) -> Unit) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid

        if (uid == null) {
            onResult("Error: User not authenticated")
            return
        }

        FirebaseFirestore.getInstance().collection("users").document(uid)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    name = document.getString("name") ?: ""
                    email = document.getString("email") ?: ""
                    phone = document.getString("phone") ?: ""

                    if (document.getBoolean("notifications") == false) {
                        notificationSetting = false
                    } else {
                        notificationSetting = true
                    }

                    onResult("Personal information loaded")
                } else {
                    onResult("Error: Profile not found")
                }
            }
            .addOnFailureListener {
                onResult("Error: ${it.message}")
            }
    }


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
    override fun searchCampsites(onResult: (List<Campsite>) -> Unit, onError: (String) -> Unit) {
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


    /**
     * Selects the currently open, undrawn lottery from the
     * lotteries associated with a campsite.
     *
     * @param lotteries The matching Firestore lottery documents.
     * @return The active lottery, or null if none is open.
     */
    private fun findActiveLottery(
        lotteries: List<com.google.firebase.firestore.DocumentSnapshot>
    ): com.google.firebase.firestore.DocumentSnapshot? {
        val now = System.currentTimeMillis()

        return lotteries.firstOrNull { lottery ->
            lottery.getBoolean("drawCompleted") != true &&
                    LotteryValidator.isRegistrationOpen(
                        now,
                        lottery.getLong("registrationStartDate"),
                        lottery.getLong("registrationEndDate")
                    )
        }
    }

    /**
     * Adds the current camper to a lottery using a Firestore transaction.
     *
     * Validates registration dates, draw status, existing membership
     * and capacity before adding the camper.
     *
     * @param campsite The campsite associated with the lottery.
     * @param onResult Callback reporting success or failure.
     */
    fun joinLottery(campsite: Campsite, onResult: (String) -> Unit) {
        val user = FirebaseAuth.getInstance().currentUser

        if (user == null) {
            onResult("You are not signed in")
            return
        }

        val uid = user.uid
        val db = FirebaseFirestore.getInstance()

        // This block of code was written with help from Claude, prompted with:
        // "How do I find a Firestore document that has a certain value in one of its lists"
        // (followed the outline from joinWaitlist)
        db.collection("lotteries")
            .whereArrayContains("campsiteIds", campsite.id)
            .get()
            .addOnSuccessListener { result ->
                if (result.isEmpty) {
                    onResult("This campsite has no lottery")
                    return@addOnSuccessListener
                }

                val activeLottery = findActiveLottery(result.documents)

                if (activeLottery == null) {
                    onResult("Registration is closed for this lottery")
                    return@addOnSuccessListener
                }

                val lotteryRef = activeLottery.reference

                db.runTransaction { transaction ->
                    val lottery = transaction.get(lotteryRef)

                    check(lottery.exists()) {
                        "Lottery no longer exists"
                    }

                    check(lottery.getBoolean("drawCompleted") != true) {
                        "The draw has already happened"
                    }

                    check(
                        LotteryValidator.isRegistrationOpen(
                            System.currentTimeMillis(),
                            lottery.getLong("registrationStartDate"),
                            lottery.getLong("registrationEndDate")
                        )
                    ) {
                        "Registration is closed for this lottery"
                    }

                    val capacity = lottery.getLong("capacity") ?: 0L

                    val entrants = (lottery.get("entrants") as? List<*>)
                        .orEmpty()
                        .filterIsInstance<String>()

                    val waitlist = (lottery.get("waitlist") as? List<*>)
                        .orEmpty()
                        .filterIsInstance<String>()

                    check(uid !in entrants) {
                        "You are already in the lottery"
                    }

                    check(uid !in waitlist) {
                        "You are already on the waiting list"
                    }

                    check(entrants.size.toLong() < capacity) {
                        "Lottery is full, join the waiting list"
                    }

                    transaction.update(
                        lotteryRef,
                        "entrants",
                        FieldValue.arrayUnion(uid)
                    )

                    Unit
                }
                    .addOnSuccessListener {
                        onResult("Joined lottery")
                    }
                    .addOnFailureListener { error ->
                        onResult("Could not join: ${error.message}")
                    }
            }
            .addOnFailureListener { error ->
                onResult("Could not find lottery: ${error.message}")
            }
    }

    /**
     * Removes the current camper from a lottery and promotes the first
     * eligible waitlisted camper in a single Firestore transaction.
     *
     * Prevents withdrawal after the lottery has been drawn and ensures
     * that promotion does not exceed the lottery's capacity.
     *
     * @param campsite The campsite associated with the lottery.
     * @param onResult Callback reporting success or failure.
     */
    fun leaveLottery(campsite: Campsite, onResult: (String) -> Unit) {
        val user = FirebaseAuth.getInstance().currentUser

        if (user == null) {
            onResult("You are not signed in")
            return
        }

        val uid = user.uid
        val db = FirebaseFirestore.getInstance()

        db.collection("lotteries")
            .whereArrayContains("campsiteIds", campsite.id)
            .get()
            .addOnSuccessListener { result ->
                if (result.isEmpty) {
                    onResult("This campsite has no lottery")
                    return@addOnSuccessListener
                }

                val lottery = result.documents.firstOrNull {
                    it.getBoolean("drawCompleted") != true &&
                            uid in (it.get("entrants") as? List<*>).orEmpty()
                }

                if (lottery == null) {
                    onResult("You are not in an undrawn lottery")
                    return@addOnSuccessListener
                }

                val lotteryRef = lottery.reference

                db.runTransaction { transaction ->
                    val lottery = transaction.get(lotteryRef)

                    check(lottery.exists()) {
                        "Lottery no longer exists"
                    }

                    check(lottery.getBoolean("drawCompleted") != true) {
                        "The draw has already happened, you can no longer leave"
                    }

                    val entrants = (lottery.get("entrants") as? List<*>)
                        .orEmpty()
                        .filterIsInstance<String>()
                        .distinct()
                        .toMutableList()

                    val waitlist = (lottery.get("waitlist") as? List<*>)
                        .orEmpty()
                        .filterIsInstance<String>()
                        .distinct()
                        .toMutableList()

                    val capacity = lottery.getLong("capacity") ?: 0L

                    check(uid in entrants) {
                        "You are not in the lottery"
                    }

                    entrants.remove(uid)
                    waitlist.remove(uid)

                    var promotedUid: String? = null

                    if (entrants.size.toLong() < capacity) {
                        promotedUid = waitlist.firstOrNull {
                            it !in entrants
                        }

                        if (promotedUid != null) {
                            entrants.add(promotedUid)
                            waitlist.remove(promotedUid)
                        }
                    }

                    transaction.update(
                        lotteryRef,
                        mapOf(
                            "entrants" to entrants,
                            "waitlist" to waitlist
                        )
                    )

                    promotedUid
                }
                    .addOnSuccessListener { promotedUid ->
                        if (promotedUid != null) {
                            Notification.send(
                                promotedUid,
                                "system",
                                "moved",
                                "A spot opened up! You were moved from " +
                                        "the waiting list into the lottery for " +
                                        campsite.getName() + ".",
                                campsite.getName()
                            )
                        }

                        onResult("Left lottery")
                    }
                    .addOnFailureListener { error ->
                        onResult(
                            "Could not leave: ${error.message}"
                        )
                    }
            }
            .addOnFailureListener { error ->
                onResult(
                    "Could not find lottery: ${error.message}"
                )
            }
    }

    /**
     * Adds the current camper to a lottery's waiting list atomically.
     *
     * Validates registration dates, draw status, lottery capacity,
     * waitlist capacity and existing membership within the transaction.
     *
     * @param campsite The campsite associated with the lottery.
     * @param onResult Callback reporting success or failure.
     */
    fun joinWaitlist(campsite: Campsite, onResult: (String) -> Unit) {
        val user = FirebaseAuth.getInstance().currentUser

        if (user == null) {
            onResult("You are not signed in")
            return
        }

        val uid = user.uid
        val db = FirebaseFirestore.getInstance()

        // This block of code was written with help from Claude, prompted with:
        // "How do I find a Firestore document that has a certain value in one of its lists"
        db.collection("lotteries")
            .whereArrayContains("campsiteIds", campsite.id)
            .get()
            .addOnSuccessListener { result ->
                if (result.isEmpty) {
                    onResult("This campsite has no lottery")
                    return@addOnSuccessListener
                }

                val lottery = result.documents.firstOrNull {
                    it.getBoolean("drawCompleted") != true &&
                            uid in (it.get("waitlist") as? List<*>).orEmpty()
                }

                if (lottery == null) {
                    onResult("You are not on an undrawn lottery's waiting list")
                    return@addOnSuccessListener
                }

                val lotteryRef = lottery.reference

                db.runTransaction { transaction ->
                    val lottery = transaction.get(lotteryRef)

                    check(lottery.exists()) {
                        "Lottery no longer exists"
                    }

                    check(lottery.getBoolean("drawCompleted") != true) {
                        "The draw has already happened"
                    }

                    check(
                        LotteryValidator.isRegistrationOpen(
                            System.currentTimeMillis(),
                            lottery.getLong("registrationStartDate"),
                            lottery.getLong("registrationEndDate")
                        )
                    ) {
                        "Registration is closed for this lottery"
                    }

                    val capacity = lottery.getLong("capacity") ?: 0L
                    val waitlistCapacity = lottery.getLong("waitlistCapacity")

                    val entrants = (lottery.get("entrants") as? List<*>)
                        .orEmpty()
                        .filterIsInstance<String>()

                    val waitlist = (lottery.get("waitlist") as? List<*>)
                        .orEmpty()
                        .filterIsInstance<String>()

                    check(uid !in entrants) {
                        "You are already in the lottery"
                    }

                    check(uid !in waitlist) {
                        "You are already on the waiting list"
                    }

                    check(entrants.size.toLong() >= capacity) {
                        "Lottery is not full, join the lottery instead"
                    }

                    check(
                        waitlistCapacity == null ||
                                waitlist.size.toLong() < waitlistCapacity
                    ) {
                        "Waiting list is full"
                    }

                    transaction.update(
                        lotteryRef,
                        "waitlist",
                        FieldValue.arrayUnion(uid)
                    )

                    Unit
                }
                    .addOnSuccessListener {
                        onResult("Joined waiting list")
                    }
                    .addOnFailureListener { error ->
                        onResult(
                            error.message ?: "Could not join waiting list"
                        )
                    }
            }
            .addOnFailureListener { error ->
                onResult("Could not find lottery: ${error.message}")
            }
    }

    /**
     * Removes the current camper from a lottery's waiting list
     * using a Firestore transaction.
     *
     * Ensures the camper is still waitlisted and the draw has
     * not completed before removing their membership.
     *
     * @param campsite The campsite associated with the lottery.
     * @param onResult Callback reporting success or failure.
     */
    fun leaveWaitlist(campsite: Campsite, onResult: (String) -> Unit) {
        val user = FirebaseAuth.getInstance().currentUser

        if (user == null) {
            onResult("You are not signed in")
            return
        }

        val uid = user.uid
        val db = FirebaseFirestore.getInstance()

        // This block of code was written with help from Claude, prompted with:
        // "How do I find a Firestore document that has a certain value in one of its lists"
        // (followed the outline from joinWaitlist)
        db.collection("lotteries")
            .whereArrayContains("campsiteIds", campsite.id)
            .get()
            .addOnSuccessListener { result ->
                if (result.isEmpty) {
                    onResult("This campsite has no lottery")
                    return@addOnSuccessListener
                }

                val lotteryRef = result.documents[0].reference

                db.runTransaction { transaction ->
                    val lottery = transaction.get(lotteryRef)

                    check(lottery.exists()) {
                        "Lottery no longer exists"
                    }

                    check(lottery.getBoolean("drawCompleted") != true) {
                        "The draw has already happened"
                    }

                    val waitlist = (lottery.get("waitlist") as? List<*>)
                        .orEmpty()
                        .filterIsInstance<String>()

                    check(uid in waitlist) {
                        "You are not in the waiting list"
                    }

                    transaction.update(
                        lotteryRef,
                        "waitlist",
                        FieldValue.arrayRemove(uid)
                    )

                    Unit
                }
                    .addOnSuccessListener {
                        onResult("Left waiting list")
                    }
                    .addOnFailureListener { error ->
                        onResult("Could not leave: ${error.message}")
                    }
            }
            .addOnFailureListener { error ->
                onResult("Could not find lottery: ${error.message}")
            }
    }



    fun submitReview(
        campsite: Campsite,
        rating: Int,
        reviewText: String,
        onResult: (String) -> Unit
    ) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (rating !in 1..5) {
            onResult("Error: Invalid rating")
            return
        }

        val review = mapOf(
            "user_id" to uid,
            "campsite_id" to campsite.id,
            "rating" to rating,
            "text" to reviewText.trim()
        )

        FirebaseFirestore.getInstance()
            .collection("reviews")
            .add(review)
            .addOnSuccessListener {
                onResult("Review submitted successfully")
            }
            .addOnFailureListener {
                onResult("Error: ${it.message}")
            }
    }
}