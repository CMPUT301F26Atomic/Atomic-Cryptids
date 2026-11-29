package com.example.myapplication

import com.atomiccryptids.campsiteapp.Reservation
import org.junit.Assert.*
import org.junit.Test

class ReservationRejectionTest {

    private val booking = Reservation(
        id = "booking",
        campsiteId = "site",
        campsiteName = "Pine Lake",
        campsiteLocation = "Alberta",
        userId = "camper",
        startDateMillis = 2000L,
        endDateMillis = 3000L
    )

    @Test
    fun upcomingActiveReservationCanBeRejected() {
        assertTrue(booking.canBeRejected(1000L))
    }

    @Test
    fun startedAndPastReservationsCannotBeRejected() {
        assertFalse(booking.canBeRejected(2000L))
        assertFalse(booking.canBeRejected(3500L))
    }

    @Test
    fun terminalStatusesCannotBeRejected() {
        listOf(
            Reservation.Status.CANCELLED,
            Reservation.Status.COMPLETED,
            Reservation.Status.REJECTED
        ).forEach { status ->
            assertFalse(
                booking.copy(status = status)
                    .canBeRejected(1000L)
            )
        }
    }

    @Test
    fun rejectedReservationRoundTripsThroughFirestoreMap() {
        val rejected = booking.copy(
            status = Reservation.Status.REJECTED
        )

        assertEquals(
            rejected,
            Reservation.fromMap(rejected.id, rejected.toMap())
        )
    }

    @Test
    fun rejectionReleasesDatesButOtherActiveBookingsStillBlockThem() {
        val rejected = booking.copy(
            status = Reservation.Status.REJECTED
        )

        assertNull(
            ReservationValidator.validateRange(
                2000L,
                3000L,
                1000L,
                4000L,
                listOf(rejected)
            )
        )

        assertNotNull(
            ReservationValidator.validateRange(
                2000L,
                3000L,
                1000L,
                4000L,
                listOf(rejected, booking)
            )
        )

        assertFalse(rejected.overlaps(booking))
    }

    @Test
    fun futureRejectionAppearsInHistoryImmediately() {
        assertTrue(
            booking.copy(status = Reservation.Status.REJECTED)
                .isHistory(1000L)
        )

        assertFalse(booking.isHistory(1000L))
    }
}