package com.example.myapplication

/**
 * Pure functions for validating, organizing and filtering messages.
 */
object MessageUtils {

    fun isValidMessage(text: String): Boolean {
        return text.isNotBlank()
    }

    fun normalizeMessage(text: String): String {
        return text.trim()
    }

    fun sortConversation(messages: List<Message>): List<Message> {
        return messages.sortedBy { it.sentAt }
    }

    fun sortInbox(messages: List<Message>): List<Message> {
        return messages
            .distinctBy { it.id }
            .sortedByDescending { it.sentAt }
    }

    fun groupConversations(messages: List<Message>): List<Message> {
        return messages
            .groupBy { it.reservationId }
            .values
            .mapNotNull { it.maxByOrNull { message -> message.sentAt } }
            .sortedByDescending { it.sentAt }
    }

    fun searchMessages(
        messages: List<Message>,
        search: String,
        usernames: Map<String, String>,
        campsiteNames: Map<String, String>
    ): List<Message> {
        return messages.filter { message ->
            val sender = usernames[message.senderId] ?: message.senderId
            val recipient = usernames[message.recipientId] ?: message.recipientId
            val campsite = campsiteNames[message.campsiteId] ?: message.campsiteId

            search.isBlank() ||
                    sender.contains(search, ignoreCase = true) ||
                    recipient.contains(search, ignoreCase = true) ||
                    campsite.contains(search, ignoreCase = true) ||
                    message.message.contains(search, ignoreCase = true)
        }
    }
}