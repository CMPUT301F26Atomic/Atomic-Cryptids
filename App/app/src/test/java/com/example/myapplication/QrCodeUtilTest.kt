package com.example.myapplication

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QrCodeUtilTest {
    @Test
    fun encodePayload_hasExpectedPrefix() {
        assertEquals(
            "campsiteapp://campsite/abc123",
            QrCodeUtil.encodePayload("abc123")
        )
    }
    @Test
    fun encodePayload_handlesFirestoreStyleIds() {
        val id = "1g6Xk2pQ9mN4vR8wZbT7"
        assertEquals(
            "campsiteapp://campsite/$id",
            QrCodeUtil.encodePayload(id)
        )
    }
    @Test
    fun encodePayload_isDeterministic() {
        assertEquals(
            QrCodeUtil.encodePayload("sameId"),
            QrCodeUtil.encodePayload("sameId")
        )
    }

    @Test
    fun encodePayload_differentIdsProduceDifferentPayloads() {
        assertNotEquals(
            QrCodeUtil.encodePayload("id1"),
            QrCodeUtil.encodePayload("id2")
        )
    }

    @Test
    fun encodePayload_emptyIdStillProducesPrefix() {
        //real campsites have nonblank id but the encoder itself should not throw on empty input.
        assertEquals(
            "campsiteapp://campsite/",
            QrCodeUtil.encodePayload("")
        )
    }
    @Test
    fun parseCampsiteId_roundTripsEncodePayload() {
        val id = "FirestoreDocId123"
        val payload = QrCodeUtil.encodePayload(id)
        assertEquals(id, QrCodeUtil.parseCampsiteId(payload))
    }

    @Test
    fun parseCampsiteId_roundTripsForManyIds() {
        val ids = listOf("a", "abc", "1g6Xk2pQ9mN4vR8wZbT7", "ID-with-dashes", "ID_with_underscores")
        ids.forEach { id ->
            assertEquals(id, QrCodeUtil.parseCampsiteId(QrCodeUtil.encodePayload(id)))
        }
    }

    @Test
    fun parseCampsiteId_returnsNullForNull() {
        assertNull(QrCodeUtil.parseCampsiteId(null))
    }

    @Test
    fun parseCampsiteId_returnsNullForUnrelatedString() {
        assertNull(QrCodeUtil.parseCampsiteId("just some text"))
    }

    @Test
    fun parseCampsiteId_returnsNullForHttpUrl() {
        assertNull(QrCodeUtil.parseCampsiteId("https://example.com/campsite/abc"))
    }

    @Test
    fun parseCampsiteId_returnsNullForDifferentScheme() {
        assertNull(QrCodeUtil.parseCampsiteId("otherapp://campsite/abc"))
    }

    @Test
    fun parseCampsiteId_returnsNullForBarePrefix() {
        assertNull(QrCodeUtil.parseCampsiteId("campsiteapp://campsite/"))
    }

    @Test
    fun parseCampsiteId_returnsNullForEmptyString() {
        assertNull(QrCodeUtil.parseCampsiteId(""))
    }

    @Test
    fun parseCampsiteId_rejectsWrongResourceType() {
        assertNull(QrCodeUtil.parseCampsiteId("campsiteapp://user/abc"))
    }

    @Test
    fun parseCampsiteId_roundTripUniquenessHolds() {
        val payloadA = QrCodeUtil.encodePayload("idA")
        val payloadB = QrCodeUtil.encodePayload("idB")
        assertFalse(
            QrCodeUtil.parseCampsiteId(payloadA) ==
                    QrCodeUtil.parseCampsiteId(payloadB)
        )
    }
}