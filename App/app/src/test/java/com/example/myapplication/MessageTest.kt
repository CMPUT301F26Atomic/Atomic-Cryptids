package com.example.myapplication

import org.junit.Assert.*
import org.junit.Test

class MessageTest {

    private fun createMessage(
        id: String = "message1",
        senderId: String = "camper1",
        recipientId: String = "owner1",
        campsiteId: String = "campsite1",
        reservationId: String = "reservation1",
        message: String = "Hello",
        sentAt: Long = 1000L
    ): Message {
        return Message(
            id = id,
            senderId = senderId,
            recipientId = recipientId,
            campsiteId = campsiteId,
            reservationId = reservationId,
            message = message,
            sentAt = sentAt
        )
    }

    @Test
    fun validMessageIsAccepted() {
        assertTrue(MessageUtils.isValidMessage("Hello"))
    }

    @Test
    fun emptyMessageIsRejected() {
        assertFalse(MessageUtils.isValidMessage(""))
    }

    @Test
    fun whitespaceMessageIsRejected() {
        assertFalse(MessageUtils.isValidMessage("   "))
    }

    @Test
    fun messageWhitespaceIsTrimmed() {
        assertEquals(
            "Hello",
            MessageUtils.normalizeMessage("  Hello  ")
        )
    }

    @Test
    fun conversationSortedOldestFirst() {
        val older = createMessage(id = "1", sentAt = 1000L)
        val newer = createMessage(id = "2", sentAt = 2000L)

        val result = MessageUtils.sortConversation(
            listOf(newer, older)
        )

        assertEquals(listOf(older, newer), result)
    }

    @Test
    fun inboxSortedNewestFirst() {
        val older = createMessage(id = "1", sentAt = 1000L)
        val newer = createMessage(id = "2", sentAt = 2000L)

        val result = MessageUtils.sortInbox(
            listOf(older, newer)
        )

        assertEquals(listOf(newer, older), result)
    }

    @Test
    fun duplicateMessagesAreRemoved() {
        val message = createMessage()

        val result = MessageUtils.sortInbox(
            listOf(message, message)
        )

        assertEquals(1, result.size)
    }

    @Test
    fun sameReservationGroupedIntoOneConversation() {
        val first = createMessage(id = "1", sentAt = 1000L)
        val second = createMessage(id = "2", sentAt = 2000L)

        val result = MessageUtils.groupConversations(
            listOf(first, second)
        )

        assertEquals(1, result.size)
        assertEquals(second, result.first())
    }

    @Test
    fun differentReservationsRemainSeparate() {
        val first = createMessage(
            id = "1",
            reservationId = "reservation1"
        )

        val second = createMessage(
            id = "2",
            reservationId = "reservation2"
        )

        val result = MessageUtils.groupConversations(
            listOf(first, second)
        )

        assertEquals(2, result.size)
    }

    @Test
    fun conversationsSortedByLatestMessage() {
        val first = createMessage(
            id = "1",
            reservationId = "reservation1",
            sentAt = 1000L
        )

        val second = createMessage(
            id = "2",
            reservationId = "reservation2",
            sentAt = 2000L
        )

        val result = MessageUtils.groupConversations(
            listOf(first, second)
        )

        assertEquals(listOf(second, first), result)
    }

    @Test
    fun emptyInboxReturnsEmptyList() {
        assertTrue(
            MessageUtils.groupConversations(emptyList()).isEmpty()
        )
    }

    @Test
    fun adminSearchMatchesSender() {
        val message = createMessage()

        val result = MessageUtils.searchMessages(
            listOf(message),
            "Colton",
            mapOf("camper1" to "Colton"),
            emptyMap()
        )

        assertEquals(listOf(message), result)
    }

    @Test
    fun adminSearchMatchesRecipient() {
        val message = createMessage()

        val result = MessageUtils.searchMessages(
            listOf(message),
            "SiteOwner",
            mapOf("owner1" to "SiteOwner"),
            emptyMap()
        )

        assertEquals(listOf(message), result)
    }

    @Test
    fun adminSearchMatchesCampsite() {
        val message = createMessage()

        val result = MessageUtils.searchMessages(
            listOf(message),
            "Reid Lake",
            emptyMap(),
            mapOf("campsite1" to "Reid Lake")
        )

        assertEquals(listOf(message), result)
    }

    @Test
    fun adminSearchMatchesContentIgnoringCase() {
        val message = createMessage(message = "Hello there")

        val result = MessageUtils.searchMessages(
            listOf(message),
            "HELLO",
            emptyMap(),
            emptyMap()
        )

        assertEquals(listOf(message), result)
    }

    @Test
    fun adminSearchWithoutMatchReturnsEmptyList() {
        val result = MessageUtils.searchMessages(
            listOf(createMessage()),
            "nonexistent",
            emptyMap(),
            emptyMap()
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun blankAdminSearchReturnsAllMessages() {
        val messages = listOf(
            createMessage(id = "1"),
            createMessage(id = "2")
        )

        val result = MessageUtils.searchMessages(
            messages,
            "",
            emptyMap(),
            emptyMap()
        )

        assertEquals(messages, result)
    }
}