package com.example.myapplication

/**
 * Provides pure functions for determining which records
 * should be removed or updated during profile deletion.
 */
object ProfileRemovalUtils {

    /**
     * Determines whether a record belongs to the removed user
     * or is associated with one of their campsites.
     *
     * @param uid The UID of the removed user.
     * @param userId The user associated with the record.
     * @param campsiteId The campsite associated with the record.
     * @param ownedCampsiteIds IDs of the removed user's campsites.
     * @return Whether the record should be deleted.
     */
    fun shouldRemoveRecord(
        uid: String,
        userId: String?,
        campsiteId: String?,
        ownedCampsiteIds: Set<String>
    ): Boolean {
        return (uid.isNotBlank() && userId == uid) ||
                campsiteId in ownedCampsiteIds
    }

    /**
     * Determines whether a lottery should be deleted.
     *
     * @param uid The UID of the removed user.
     * @param ownerId The UID of the lottery owner.
     * @param listedCampsites Campsites included in the lottery.
     * @param ownedCampsiteIds IDs of the removed user's campsites.
     * @return Whether the lottery should be deleted.
     */
    fun shouldRemoveLottery(
        uid: String,
        ownerId: String?,
        listedCampsites: List<String>,
        ownedCampsiteIds: Set<String>
    ): Boolean {
        return (uid.isNotBlank() && ownerId == uid) ||
                (listedCampsites.isNotEmpty() &&
                        listedCampsites.all { it in ownedCampsiteIds })
    }

    /**
     * Identifies campsite references that must be removed
     * from a lottery.
     *
     * @param listedCampsites Campsites included in the lottery.
     * @param ownedCampsiteIds IDs of the removed user's campsites.
     * @return IDs of campsite references to remove.
     */
    fun getRemovedCampsites(
        listedCampsites: List<String>,
        ownedCampsiteIds: Set<String>
    ): List<String> {
        return listedCampsites.filter {
            it in ownedCampsiteIds
        }
    }

    /**
     * Determines whether an administrator can remove
     * another administrator's profile.
     *
     * @param currentAdminId UID of the current administrator.
     * @param targetAdminId UID of the administrator being removed.
     * @return Whether removal is permitted by the self-deletion check.
     */
    fun canRemoveAdmin(
        currentAdminId: String,
        targetAdminId: String
    ): Boolean {
        return currentAdminId != targetAdminId
    }
}