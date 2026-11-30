package com.example.myapplication

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Handles Firestore operations for messages exchanged
 * between campers and campsite owners.
 *
 * The following code was written with assistance from ChatGPT when prompted with:
 * "How do I manage the storage and sending of messages between users"
 *
 */
object MessageRepository {

    private const val COLLECTION = "messages"

    /**
     * Saves a message to Firestore and reports whether
     * the operation succeeded or failed.
     */
    fun sendMessage(
        message: Message,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid

        if (uid == null || uid != message.senderId) {
            onError("Invalid sender")
            return
        }

        if (!MessageUtils.isValidMessage(message.message)) {
            onError("Message cannot be empty")
            return
        }

        val data = mapOf(
            "senderId" to message.senderId,
            "recipientId" to message.recipientId,
            "campsiteId" to message.campsiteId,
            "reservationId" to message.reservationId,
            "message" to MessageUtils.normalizeMessage(message.message),
            "sentAt" to message.sentAt
        )

        FirebaseFirestore.getInstance()
            .collection(COLLECTION)
            .add(data)
            .addOnSuccessListener {
                onSuccess()
            }
            .addOnFailureListener {
                onError("Error sending message: ${it.message}")
            }
    }

    /**
     * Retrieves messages associated with a specific reservation,
     * ordered from oldest to newest.
     */
    fun getConversation(
        reservationId: String,
        onResult: (List<Message>) -> Unit,
        onError: (String) -> Unit
    ) {
        FirebaseFirestore.getInstance()
            .collection(COLLECTION)
            .whereEqualTo("reservationId", reservationId)
            .get()
            .addOnSuccessListener { result ->
                val messages = MessageUtils.sortConversation(
                    result.documents.mapNotNull { fromDocument(it) }
                )

                onResult(messages)
            }
            .addOnFailureListener {
                onError("Error loading conversation: ${it.message}")
            }
    }



    /**
     * Retrieves all messages sent or received by a user,
     * ordered from newest to oldest.
     */
    fun getUserMessages(
        userId: String,
        onResult: (List<Message>) -> Unit,
        onError: (String) -> Unit
    ) {
        val collection = FirebaseFirestore.getInstance()
            .collection(COLLECTION)

        collection
            .whereEqualTo("senderId", userId)
            .get()
            .addOnSuccessListener { sentResult ->
                val sentMessages = sentResult.documents
                    .mapNotNull { fromDocument(it) }

                collection
                    .whereEqualTo("recipientId", userId)
                    .get()
                    .addOnSuccessListener { receivedResult ->
                        val receivedMessages = receivedResult.documents
                            .mapNotNull { fromDocument(it) }

                        val messages = MessageUtils.sortInbox(
                            sentMessages + receivedMessages
                        )

                        onResult(messages)
                    }
                    .addOnFailureListener {
                        onError("Error loading received messages: ${it.message}")
                    }
            }
            .addOnFailureListener {
                onError("Error loading sent messages: ${it.message}")
            }
    }

    /**
     * Retrieves all messages for administrative review.
     */
    fun getAllMessages(
        onResult: (List<Message>) -> Unit,
        onError: (String) -> Unit
    ) {
        FirebaseFirestore.getInstance()
            .collection(COLLECTION)
            .get()
            .addOnSuccessListener { result ->
                val messages = result.documents
                    .mapNotNull { fromDocument(it) }
                    .sortedByDescending { it.sentAt }

                onResult(messages)
            }
            .addOnFailureListener {
                onError("Error loading message logs: ${it.message}")
            }
    }

    /**
     * Converts a Firestore document into a Message object.
     * Skips documents missing required fields.
     */
    private fun fromDocument(doc: DocumentSnapshot): Message? {
        return Message(
            id = doc.id,
            senderId = doc.getString("senderId") ?: return null,
            recipientId = doc.getString("recipientId") ?: return null,
            campsiteId = doc.getString("campsiteId") ?: return null,
            reservationId = doc.getString("reservationId") ?: return null,
            message = doc.getString("message") ?: return null,
            sentAt = doc.getLong("sentAt") ?: return null
        )
    }
    fun observeUserMessages(
        userId: String,
        onResult: (List<Message>) -> Unit,
        onError: (String) -> Unit
    ): () -> Unit {
        val collection = FirebaseFirestore.getInstance()
            .collection(COLLECTION)

        var sent = emptyList<Message>()
        var received = emptyList<Message>()

        fun publish() {
            onResult(
                MessageUtils.sortInbox(
                    (sent + received).distinctBy { it.id }
                )
            )
        }

        val outgoing = collection
            .whereEqualTo("senderId", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError("Error: ${error.message}")
                } else if (snapshot != null) {
                    sent = snapshot.documents.mapNotNull {
                        fromDocument(it)
                    }
                    publish()
                }
            }

        val incoming = collection
            .whereEqualTo("recipientId", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError("Error: ${error.message}")
                } else if (snapshot != null) {
                    received = snapshot.documents.mapNotNull {
                        fromDocument(it)
                    }
                    publish()
                }
            }

        return {
            outgoing.remove()
            incoming.remove()
        }
    }
}