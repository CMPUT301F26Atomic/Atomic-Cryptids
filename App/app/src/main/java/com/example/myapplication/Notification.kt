package com.example.myapplication

import com.google.firebase.firestore.FirebaseFirestore

/**
 * Holds the information for a notification that a camper received.
 *
 * @param message the text the camper will see
 * @param type "win" or "lose"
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
 * Saves and loads notifications using the "notifications" collection in Firestore.
 */
object Notification {

    /**
     * Saves one notification for one camper.
     *
     * @param uid the uid of the camper who gets the notification
     * @param senderId the uid of who sent it ("system" if the app sent it)
     * @param type type "win", "lose", "entrants" or "waitlist"
     * @param message the text the camper will see
     * @param campsiteName the campsite it is about
     */
    fun send(uid: String, senderId: String, type: String, message: String, campsiteName: String = "") {
        val db = FirebaseFirestore.getInstance()

        db.collection("users").document(uid)
            .get()
            .addOnSuccessListener { userDoc ->
                val notificationSetting = userDoc.getBoolean("notifications")

                if (notificationSetting == false) {
                    return@addOnSuccessListener
                }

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