package com.example.myapplication

/**
 * Object for lottery policy anc changing membership
 */
object SharedLotteryPolicy {

    fun canChange(
        drawCompleted: Boolean,
        registrationEnd: Long?,
        now: Long
    ): Boolean {
        return !drawCompleted &&
                registrationEnd != null &&
                now < registrationEnd
    }

    fun changeMembership(
        currentIds: List<String>,
        campsiteId: String,
        campsiteOwner: String?,
        actingOwner: String,
        add: Boolean,
        drawCompleted: Boolean,
        registrationEnd: Long?,
        now: Long
    ): List<String> {
        require(
            actingOwner.isNotBlank() &&
                    campsiteOwner == actingOwner
        ) {
            "You can only add or remove your own campsites."
        }

        require(
            canChange(drawCompleted, registrationEnd, now)
        ) {
            "This lottery is closed or has already been drawn."
        }

        return if (add) {
            (currentIds + campsiteId).distinct()
        } else {
            currentIds.filterNot { it == campsiteId }
        }
    }
}