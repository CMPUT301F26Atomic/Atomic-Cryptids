package com.example.myapplication

import org.junit.Assert.*
import org.junit.Test

/**
 * Tests the decision-making logic used during profile removal,
 * including associated record cleanup, lottery cleanup and
 * administrator self-deletion prevention.
 *
 * The following tests were written with assistance from OpenAI ChatGPT when prompted with
 *
 * "Please provide relevant unit tests for the new profile removal function"
 */
class ProfileRemovalTest {

    private val uid = "user1"
    private val ownedCampsites = setOf("campsite1", "campsite2")

    @Test
    fun recordBelongingToRemovedUserIsDeleted() {
        assertTrue(
            ProfileRemovalUtils.shouldRemoveRecord(
                uid, "user1", "campsite3", ownedCampsites
            )
        )
    }

    @Test
    fun recordAssociatedWithOwnedCampsiteIsDeleted() {
        assertTrue(
            ProfileRemovalUtils.shouldRemoveRecord(
                uid, "user2", "campsite1", ownedCampsites
            )
        )
    }

    @Test
    fun unrelatedRecordIsPreserved() {
        assertFalse(
            ProfileRemovalUtils.shouldRemoveRecord(
                uid, "user2", "campsite3", ownedCampsites
            )
        )
    }

    @Test
    fun recordWithMissingReferencesIsPreserved() {
        assertFalse(
            ProfileRemovalUtils.shouldRemoveRecord(
                uid, null, null, ownedCampsites
            )
        )
    }

    @Test
    fun lotteryOwnedByRemovedUserIsDeleted() {
        assertTrue(
            ProfileRemovalUtils.shouldRemoveLottery(
                uid,
                "user1",
                listOf("campsite1"),
                ownedCampsites
            )
        )
    }

    @Test
    fun lotteryWithAllCampsitesRemovedIsDeleted() {
        assertTrue(
            ProfileRemovalUtils.shouldRemoveLottery(
                uid,
                "user2",
                listOf("campsite1", "campsite2"),
                ownedCampsites
            )
        )
    }

    @Test
    fun lotteryWithRemainingCampsitesIsPreserved() {
        assertFalse(
            ProfileRemovalUtils.shouldRemoveLottery(
                uid,
                "user2",
                listOf("campsite1", "campsite3"),
                ownedCampsites
            )
        )
    }

    @Test
    fun unrelatedLotteryIsPreserved() {
        assertFalse(
            ProfileRemovalUtils.shouldRemoveLottery(
                uid,
                "user2",
                listOf("campsite3"),
                ownedCampsites
            )
        )
    }

    @Test
    fun unrelatedEmptyLotteryIsPreserved() {
        assertFalse(
            ProfileRemovalUtils.shouldRemoveLottery(
                uid,
                "user2",
                emptyList(),
                ownedCampsites
            )
        )
    }

    @Test
    fun ownedCampsiteReferencesAreIdentified() {
        val result = ProfileRemovalUtils.getRemovedCampsites(
            listOf("campsite1", "campsite2", "campsite3"),
            ownedCampsites
        )

        assertEquals(
            listOf("campsite1", "campsite2"),
            result
        )
    }

    @Test
    fun unrelatedCampsiteReferencesArePreserved() {
        val result = ProfileRemovalUtils.getRemovedCampsites(
            listOf("campsite3", "campsite4"),
            ownedCampsites
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun emptyCampsiteListReturnsEmptyResult() {
        val result = ProfileRemovalUtils.getRemovedCampsites(
            emptyList(),
            ownedCampsites
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun campsiteRemovalDeletesItsRecords() {
        assertTrue(
            ProfileRemovalUtils.shouldRemoveRecord(
                "", "user2", "campsite1", setOf("campsite1")
            )
        )
    }

    @Test
    fun campsiteRemovalPreservesOtherRecords() {
        assertFalse(
            ProfileRemovalUtils.shouldRemoveRecord(
                "", "user2", "campsite2", setOf("campsite1")
            )
        )
    }

    @Test
    fun campsiteRemovalIgnoresBlankUserIds() {
        assertFalse(
            ProfileRemovalUtils.shouldRemoveRecord(
                "", "", "campsite2", setOf("campsite1")
            )
        )
    }

    @Test
    fun campsiteRemovalDeletesLotteryOnlyForThatCampsite() {
        assertTrue(
            ProfileRemovalUtils.shouldRemoveLottery(
                "", "owner1", listOf("campsite1"), setOf("campsite1")
            )
        )
    }

    @Test
    fun campsiteRemovalPrunesSharedLotteryInsteadOfDeleting() {
        assertFalse(
            ProfileRemovalUtils.shouldRemoveLottery(
                "", "owner1", listOf("campsite1", "campsite2"), setOf("campsite1")
            )
        )

        assertEquals(
            listOf("campsite1"),
            ProfileRemovalUtils.getRemovedCampsites(
                listOf("campsite1", "campsite2"), setOf("campsite1")
            )
        )
    }

    @Test
    fun adminCanRemoveAnotherAdmin() {
        assertTrue(
            ProfileRemovalUtils.canRemoveAdmin(
                "admin1", "admin2"
            )
        )
    }

    @Test
    fun adminCannotRemoveOwnProfile() {
        assertFalse(
            ProfileRemovalUtils.canRemoveAdmin(
                "admin1", "admin1"
            )
        )
    }
}