package com.example.myapplication

import org.junit.Assert.*
import org.junit.Test

/**
 * Tests image processing calculations, storage size
 * restrictions and image document identification.
 */
class ImageUtilsTest {

    /** Verifies that small images retain their dimensions. */
    @Test
    fun smallImageIsNotResized() {
        assertEquals(
            Pair(200, 300),
            ImageUtils.calculateDimensions(200, 300)
        )
    }

    /** Verifies that landscape images retain their aspect ratio. */
    @Test
    fun landscapeImageIsResized() {
        assertEquals(
            Pair(512, 384),
            ImageUtils.calculateDimensions(4000, 3000)
        )
    }

    /** Verifies that portrait images retain their aspect ratio. */
    @Test
    fun portraitImageIsResized() {
        assertEquals(
            Pair(384, 512),
            ImageUtils.calculateDimensions(3000, 4000)
        )
    }

    /** Verifies that large square images are resized correctly. */
    @Test
    fun squareImageIsResized() {
        assertEquals(
            Pair(512, 512),
            ImageUtils.calculateDimensions(2000, 2000)
        )
    }

    /** Verifies that images at the dimension limit are unchanged. */
    @Test
    fun maximumDimensionsArePreserved() {
        assertEquals(
            Pair(512, 512),
            ImageUtils.calculateDimensions(512, 512)
        )
    }

    /** Verifies that extreme aspect ratios do not produce zero dimensions. */
    @Test
    fun extremeAspectRatioMaintainsPositiveDimensions() {
        assertEquals(
            Pair(512, 1),
            ImageUtils.calculateDimensions(10000, 1)
        )
    }

    /** Verifies that zero-width images are rejected. */
    @Test(expected = IllegalArgumentException::class)
    fun zeroWidthIsRejected() {
        ImageUtils.calculateDimensions(0, 500)
    }

    /** Verifies that negative dimensions are rejected. */
    @Test(expected = IllegalArgumentException::class)
    fun negativeDimensionIsRejected() {
        ImageUtils.calculateDimensions(500, -1)
    }

    /** Verifies that empty image data is rejected. */
    @Test
    fun emptyImageIsRejected() {
        assertFalse(ImageUtils.isValidImageSize(0))
    }

    /** Verifies that negative image sizes are rejected. */
    @Test
    fun negativeImageSizeIsRejected() {
        assertFalse(ImageUtils.isValidImageSize(-1))
    }

    /** Verifies that images within the size limit are accepted. */
    @Test
    fun validImageSizeIsAccepted() {
        assertTrue(ImageUtils.isValidImageSize(100_000))
    }

    /** Verifies that images at the size limit are accepted. */
    @Test
    fun maximumImageSizeIsAccepted() {
        assertTrue(
            ImageUtils.isValidImageSize(
                ImageUtils.MAX_IMAGE_BYTES
            )
        )
    }

    /** Verifies that oversized images are rejected. */
    @Test
    fun oversizedImageIsRejected() {
        assertFalse(
            ImageUtils.isValidImageSize(
                ImageUtils.MAX_IMAGE_BYTES + 1
            )
        )
    }

    /** Verifies that profile image document IDs are correct. */
    @Test
    fun profileImageIdIsCorrect() {
        assertEquals(
            "profile_user123",
            ImageRepository.getImageId("user123", "profile")
        )
    }

    /** Verifies that campsite image document IDs are correct. */
    @Test
    fun campsiteImageIdIsCorrect() {
        assertEquals(
            "campsite_site123",
            ImageRepository.getImageId("site123", "campsite")
        )
    }

    /** Verifies that replacement images use the same document ID. */
    @Test
    fun replacementImageUsesSameDocumentId() {
        val originalId =
            ImageRepository.getImageId("user123", "profile")

        val replacementId =
            ImageRepository.getImageId("user123", "profile")

        assertEquals(originalId, replacementId)
    }

    /** Verifies that different profiles have distinct image IDs. */
    @Test
    fun differentProfilesHaveDistinctImageIds() {
        assertNotEquals(
            ImageRepository.getImageId("user1", "profile"),
            ImageRepository.getImageId("user2", "profile")
        )
    }

    /** Verifies that different owner types cannot share image IDs. */
    @Test
    fun differentOwnerTypesHaveDistinctImageIds() {
        assertNotEquals(
            ImageRepository.getImageId("123", "profile"),
            ImageRepository.getImageId("123", "campsite")
        )
    }
}