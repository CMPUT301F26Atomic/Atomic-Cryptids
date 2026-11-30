package com.example.myapplication

/**
 * Represents an owner's broadcast notification stored
 * in the notification history.
 *
 * Delivery counts are nullable to support notifications
 * recorded before delivery tracking was introduced.
 *
 * @property id The Firestore document ID.
 * @property senderId The UID of the sender.
 * @property type The intended recipient group.
 * @property message The notification content.
 * @property campsiteName The associated campsite name.
 * @property sentAt The timestamp in milliseconds.
 * @property recipientCount The number of intended recipients.
 * @property sentCount The number of successful deliveries.
 * @property skippedCount The number of opted-out recipients.
 * @property failedCount The number of failed deliveries.
 */
data class NotificationLog(
    val id: String,
    val senderId: String,
    val type: String,
    val message: String,
    val campsiteName: String,
    val sentAt: Long,
    val recipientCount: Int? = null,
    val sentCount: Int? = null,
    val skippedCount: Int? = null,
    val failedCount: Int? = null
)