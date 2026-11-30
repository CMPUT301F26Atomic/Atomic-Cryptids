package com.example.myapplication

import com.atomiccryptids.campsiteapp.Campsite
import org.junit.Assert.*
import org.junit.Test

/**
 * Tests campsite tags, geographic coordinates and
 * Firestore field mapping.
 */
class CampsiteDetailsTest {

    private val campsite = Campsite(
        name = "Pine Lake",
        capacity = 4,
        owner = "owner123",
        description = "Lakeside campsite",
        location = "Alberta",
        tags = listOf("Waterfront", "Pet friendly"),
        latitude = 53.5461,
        longitude = -113.4938
    )

    /** Verifies that campsite tags are retained. */
    @Test
    fun campsiteRetainsTags() {
        assertEquals(
            listOf("Waterfront", "Pet friendly"),
            campsite.getTags()
        )
    }

    /** Verifies that latitude is retained. */
    @Test
    fun campsiteRetainsLatitude() {
        assertEquals(
            53.5461,
            campsite.getLatitude()!!,
            0.00001
        )
    }

    /** Verifies that longitude is retained. */
    @Test
    fun campsiteRetainsLongitude() {
        assertEquals(
            -113.4938,
            campsite.getLongitude()!!,
            0.00001
        )
    }

    /** Verifies that tags are included in the Firestore mapping. */
    @Test
    fun firestoreMappingContainsTags() {
        assertEquals(
            campsite.getTags(),
            campsite.campsiteToMap["tags"]
        )
    }

    /** Verifies that coordinates are included in the Firestore mapping. */
    @Test
    fun firestoreMappingContainsCoordinates() {
        assertEquals(
            campsite.getLatitude(),
            campsite.campsiteToMap["latitude"]
        )

        assertEquals(
            campsite.getLongitude(),
            campsite.campsiteToMap["longitude"]
        )
    }

    /** Verifies compatibility with campsites without tags or coordinates. */
    @Test
    fun legacyCampsiteUsesDefaultValues() {
        val legacyCampsite = Campsite(
            name = "Old campsite",
            capacity = 2,
            owner = "owner123",
            description = "Existing campsite",
            location = "Alberta"
        )

        assertTrue(legacyCampsite.getTags().isEmpty())
        assertNull(legacyCampsite.getLatitude())
        assertNull(legacyCampsite.getLongitude())
    }
}