package com.example.myapplication

/**
 * Represents a message exchanged between a campsite owner
 * and a camper regarding a reservation.
 *
 * @param id Firestore document ID.
 * @param senderId UID of the user sending the message.
 * @param recipientId UID of the user receiving the message.
 * @param campsiteId ID of the associated campsite.
 * @param reservationId ID of the associated reservation.
 * @param message Content of the message.
 * @param sentAt Time the message was sent in milliseconds.
 */
data class Message(
    val id: String = "",
    val senderId: String,
    val recipientId: String,
    val campsiteId: String,
    val reservationId: String,
    val message: String,
    val sentAt: Long = System.currentTimeMillis()
)