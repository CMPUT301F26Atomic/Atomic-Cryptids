package com.example.myapplication

import org.junit.Assert.*
import org.junit.Test

class SharedLotteryPolicyTest {

    private fun change(
        ids: List<String>,
        campsite: String,
        campsiteOwner: String?,
        actingOwner: String,
        add: Boolean,
        drawn: Boolean = false,
        end: Long? = 200L,
        now: Long = 100L
    ): List<String> {
        return SharedLotteryPolicy.changeMembership(
            currentIds = ids,
            campsiteId = campsite,
            campsiteOwner = campsiteOwner,
            actingOwner = actingOwner,
            add = add,
            drawCompleted = drawn,
            registrationEnd = end,
            now = now
        )
    }

    @Test
    fun anotherOwnerCanAddTheirOwnCampsite() {
        val result = change(
            listOf("campsite-A"),
            "campsite-B",
            "owner-B",
            "owner-B",
            true
        )

        assertEquals(
            listOf("campsite-A", "campsite-B"),
            result
        )
    }

    @Test
    fun ownerCanRemoveTheirOwnCampsite() {
        val result = change(
            listOf("campsite-A", "campsite-B"),
            "campsite-B",
            "owner-B",
            "owner-B",
            false
        )

        assertEquals(listOf("campsite-A"), result)
    }

    @Test
    fun ownerCannotAddAnotherOwnersCampsite() {
        assertThrows(IllegalArgumentException::class.java) {
            change(
                listOf("campsite-A"),
                "campsite-B",
                "owner-B",
                "owner-A",
                true
            )
        }
    }

    @Test
    fun ownerCannotRemoveAnotherOwnersCampsite() {
        assertThrows(IllegalArgumentException::class.java) {
            change(
                listOf("campsite-A", "campsite-B"),
                "campsite-B",
                "owner-B",
                "owner-A",
                false
            )
        }
    }

    @Test
    fun addingSameCampsiteTwiceDoesNotCreateDuplicate() {
        val result = change(
            listOf("campsite-A", "campsite-B"),
            "campsite-B",
            "owner-B",
            "owner-B",
            true
        )

        assertEquals(
            listOf("campsite-A", "campsite-B"),
            result
        )
    }

    @Test
    fun removingCampsitePreservesOtherCampsites() {
        val result = change(
            listOf("campsite-A", "campsite-B", "campsite-C"),
            "campsite-B",
            "owner-B",
            "owner-B",
            false
        )

        assertEquals(
            listOf("campsite-A", "campsite-C"),
            result
        )
    }

    @Test
    fun drawnLotteryCannotBeChanged() {
        assertThrows(IllegalArgumentException::class.java) {
            change(
                listOf("campsite-A"),
                "campsite-B",
                "owner-B",
                "owner-B",
                true,
                drawn = true
            )
        }
    }

    @Test
    fun closedLotteryCannotBeChanged() {
        assertThrows(IllegalArgumentException::class.java) {
            change(
                listOf("campsite-A"),
                "campsite-B",
                "owner-B",
                "owner-B",
                true,
                end = 100L,
                now = 100L
            )
        }
    }

    @Test
    fun missingClosingDatePreventsChanges() {
        assertFalse(
            SharedLotteryPolicy.canChange(
                drawCompleted = false,
                registrationEnd = null,
                now = 100L
            )
        )
    }

    @Test
    fun missingCampsiteOwnerPreventsChanges() {
        assertThrows(IllegalArgumentException::class.java) {
            change(
                emptyList(),
                "campsite-B",
                null,
                "owner-B",
                true
            )
        }
    }

    @Test
    fun lastCampsiteCanBeRemoved() {
        val result = change(
            listOf("campsite-A"),
            "campsite-A",
            "owner-A",
            "owner-A",
            false
        )

        assertTrue(result.isEmpty())
    }
}