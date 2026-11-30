package com.example.myapplication

import com.google.firebase.firestore.FirebaseFirestore

/**
 * Holds the information for a notification that a camper received.
 *
 * @param message the text the camper will see
 * @param type "win", "lose", "moved", "entrants" or "waitlist"
 * @param sentAt the time it was sent in milliseconds
 * @param campsiteName the campsite the owner sent it from
 */
data class NotificationItem(
    val id: String,
    val camperId: String,
    val message: String,
    val type: String,
    val sentAt: Long,
    val campsiteName: String
)
/**
 * Represents the outcome of a notification delivery attempt.
 */
enum class DeliveryResult {
    SENT,
    SKIPPED,
    FAILED
}
/**
 * Saves and loads notifications using the "notifications" collection in Firestore.
 */
object Notification {

    /**
     * Sends a notification to a camper if their notification
     * preferences allow it.
     *
     * @param uid The recipient's UID.
     * @param senderId The sender's UID, or "system".
     * @param type The notification category.
     * @param message The notification content.
     * @param campsiteName The associated campsite name.
     * @param onResult Callback reporting the delivery outcome.
     */
    fun send(
        uid: String,
        senderId: String,
        type: String,
        message: String,
        campsiteName: String = "",
        onResult: (DeliveryResult) -> Unit = {}
    ) {
        val db = FirebaseFirestore.getInstance()

        db.collection("users").document(uid)
            .get()
            .addOnSuccessListener { userDoc ->

                if (!userDoc.exists()) {
                    onResult(DeliveryResult.FAILED)
                    return@addOnSuccessListener
                }

                if (userDoc.getBoolean("notifications") == false) {
                    onResult(DeliveryResult.SKIPPED)
                    return@addOnSuccessListener
                }

                // This block of code (The hash map) was written with help from Claude AI, prompted with:
                // "How do I save a new document with multiple  fields to a Firestore collection in Kotlin"
                val notificationData = hashMapOf(
                    "uid" to uid,
                    "senderId" to senderId,
                    "type" to type,
                    "message" to message,
                    "campsiteName" to campsiteName,
                    "sentAt" to System.currentTimeMillis()
                )

                db.collection("notifications")
                    .add(notificationData)
                    .addOnSuccessListener {
                        onResult(DeliveryResult.SENT)
                    }
                    .addOnFailureListener {
                        onResult(DeliveryResult.FAILED)
                    }
            }
            .addOnFailureListener {
                onResult(DeliveryResult.FAILED)
            }
    }

    /**
     * Loads all the notifications for one camper, with the newest one first.
     *
     * @param uid the uid of the camper
     * @param onResult called with the list of notifications
     * @param onError called with an error message if loading fails
     */
    fun getNotifications(uid: String, onResult: (List<NotificationItem>) -> Unit, onError: (String) -> Unit) {
        val db = FirebaseFirestore.getInstance()

        db.collection("notifications")
            .whereEqualTo("uid", uid)
            .get()
            .addOnSuccessListener { result ->
                val notifications = mutableListOf<NotificationItem>()

                for (doc in result.documents) {
                    val id = doc.getString("id") ?: ""
                    val camperId = doc.getString("camperId") ?: ""
                    val message = doc.getString("message") ?: ""
                    val type = doc.getString("type") ?: ""
                    val sentAt = doc.getLong("sentAt") ?: 0L
                    val campsiteName = doc.getString("campsiteName") ?: ""

                    val notification = NotificationItem(id, camperId, message, type, sentAt, campsiteName)
                    notifications.add(notification)
                }

                val sortedNotifications = notifications.sortedByDescending { notification -> notification.sentAt }
                onResult(sortedNotifications)
            }
            .addOnFailureListener { error ->
                onError("Could not load notifications: " + error.message)
            }
    }

    /**
     * Retrieves all notification logs for administrative review,
     * combining owner broadcasts with individual notifications
     * such as lottery results, ordered from newest to oldest.
     *
     * Supports older notification records that do not contain
     * campsite names or delivery statistics.
     *
     * @param onResult Callback receiving the notification logs.
     * @param onError Callback reporting a retrieval failure.
     */
    fun getAllNotificationLogs(
        onResult: (List<NotificationLog>) -> Unit,
        onError: (String) -> Unit
    ) {
        val db = FirebaseFirestore.getInstance()
        db.collection("sentNotifications")
            .get()
            .addOnSuccessListener { snapshot ->
                val logs = snapshot.documents.mapNotNull { doc ->

                    val senderId = doc.getString("senderId")
                        ?: return@mapNotNull null

                    NotificationLog(
                        id = doc.id,
                        senderId = senderId,
                        type = doc.getString("type") ?: "",
                        message = doc.getString("message") ?: "",
                        campsiteName =
                            doc.getString("campsiteName") ?: "",
                        sentAt = doc.getLong("sentAt") ?: 0L,
                        recipientCount =
                            doc.getLong("recipientCount")?.toInt(),
                        sentCount =
                            doc.getLong("sentCount")?.toInt(),
                        skippedCount =
                            doc.getLong("skippedCount")?.toInt(),
                        failedCount =
                            doc.getLong("failedCount")?.toInt()
                    )
                }

                db.collection("notifications")
                    .whereEqualTo("senderId", "system")
                    .get()
                    .addOnSuccessListener { directSnapshot ->
                        val directLogs = directSnapshot.documents.map { doc ->
                            NotificationLog(
                                id = "notifications/${doc.id}",
                                senderId = "system",
                                type = doc.getString("type") ?: "",
                                message = doc.getString("message") ?: "",
                                campsiteName =
                                    doc.getString("campsiteName") ?: "",
                                sentAt = doc.getLong("sentAt") ?: 0L
                            )
                        }

                        onResult(
                            (logs + directLogs).sortedByDescending { it.sentAt }
                        )
                    }
                    .addOnFailureListener { error ->
                        onError(
                            "Could not load notification logs: ${error.message}"
                        )
                    }
            }
            .addOnFailureListener { error ->
                onError(
                    "Could not load notification logs: ${error.message}"
                )
            }
    }

    /**
     * Loads every notification an owner sends, with the newest one first.
     *
     * @param senderId the uid of the owner
     * @param onResult called with the list of sent notifications
     * @param onError called with an error message if loading fails
     */
    fun getSentNotifications(senderId: String, onResult: (List<NotificationItem>) -> Unit, onError: (String) -> Unit) {
        val db = FirebaseFirestore.getInstance()

        db.collection("sentNotifications")
            .whereEqualTo("senderId", senderId)
            .get()
            .addOnSuccessListener { result ->
                val sentNotifications = mutableListOf<NotificationItem>()

                for (doc in result.documents) {
                    val message = doc.getString("message") ?: ""
                    val type = doc.getString("type") ?: ""
                    val sentAt = doc.getLong("sentAt") ?: 0L
                    val campsiteName = doc.getString("campsiteName") ?: ""
                    sentNotifications.add(NotificationItem(doc.id, "", message, type, sentAt, campsiteName))
                }

                onResult(sentNotifications.sortedByDescending { notification -> notification.sentAt })
            }
            .addOnFailureListener { error ->
                onError("Could not load sent notifications: " + error.message)
            }
    }

}