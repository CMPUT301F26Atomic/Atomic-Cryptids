package com.example.myapplication

import org.junit.Assert.*
import org.junit.Test

/**
 * Tests the notification features: the notification data,
 * the camper's notification setting, and the checks an owner's
 * notification goes through before it is sent.
 *
 * US 01.03.01, 01.03.02, 01.10.01, 02.10.01
 *
 * Sending and loading notifications use Firestore, so those parts
 * are not covered by these unit tests.
 */

// The following tests were provided by Claude (AI) when prompted with
// "Please provide kotlin tests to test the functionality of the notification feature"
class NotificationTest {

    private val owner = CampsiteOwner(uid = "owner1", username = "pinelakeowner")

    private fun createNotification(
        type: String = "win",
        message: String = "You won the lottery for Pine Lake! You can now reserve your campsite.",
        sentAt: Long = 1000L,
        campsiteName: String = ""
    ): NotificationItem {
        return NotificationItem(
            id = "notification1",
            camperId = "camper1",
            message = message,
            type = type,
            sentAt = sentAt,
            campsiteName = campsiteName
        )
    }

    /** Verifies that a notification keeps the details it was made with. */
    @Test
    fun notificationKeepsItsDetails() {
        val notification = createNotification(
            type = "waitlist",
            message = "The campsite opens at 3pm",
            sentAt = 5000L,
            campsiteName = "Pine Lake"
        )

        assertEquals("waitlist", notification.type)
        assertEquals("The campsite opens at 3pm", notification.message)
        assertEquals(5000L, notification.sentAt)
        assertEquals("Pine Lake", notification.campsiteName)
    }

    /** Verifies that newer notifications come first when sorted the same way as getNotifications. */
    @Test
    fun notificationsSortNewestFirst() {
        val oldest = createNotification(sentAt = 1000L)
        val newest = createNotification(sentAt = 3000L)
        val middle = createNotification(sentAt = 2000L)

        val sorted = listOf(oldest, newest, middle)
            .sortedByDescending { notification -> notification.sentAt }

        assertEquals(listOf(newest, middle, oldest), sorted)
    }

    /** Verifies that a new camper receives notifications until they opt out. */
    @Test
    fun camperReceivesNotificationsByDefault() {
        val camper = Camper(uid = "camper1", username = "jasper_trip4")

        assertTrue(camper.getNotificationSetting())
    }

    /** Verifies that an owner cannot send an empty notification. */
    @Test
    fun emptyMessageIsNotSent() {
        var result = ""

        owner.sendNotification(listOf("camper1"), "waitlist", "", "Pine Lake") {
            result = it
        }

        assertEquals("Please write a message first", result)
    }

    /** Verifies that a message with only spaces is treated as empty. */
    @Test
    fun whitespaceMessageIsNotSent() {
        var result = ""

        owner.sendNotification(listOf("camper1"), "entrants", "   ", "Pine Lake") {
            result = it
        }

        assertEquals("Please write a message first", result)
    }

    /** Verifies that nothing is sent when the waiting list or entrants list is empty. */
    @Test
    fun emptyListIsNotSent() {
        var result = ""

        owner.sendNotification(emptyList(), "waitlist", "The campsite opens at 3pm", "Pine Lake") {
            result = it
        }

        assertEquals("There is no one to send it to", result)
    }

    /** Verifies that blank camper ids are ignored instead of being sent to. */
    @Test
    fun blankCamperIdsAreIgnored() {
        var result = ""

        owner.sendNotification(listOf("", "  "), "entrants", "The draw is tomorrow", "Pine Lake") {
            result = it
        }

        assertEquals("There is no one to send it to", result)
    }

    /** Verifies that the message is checked before the list. */
    @Test
    fun emptyMessageIsCheckedBeforeEmptyList() {
        var result = ""

        owner.sendNotification(emptyList(), "waitlist", "", "Pine Lake") {
            result = it
        }

        assertEquals("Please write a message first", result)
    }
}