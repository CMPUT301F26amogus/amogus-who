package com.example.code.model

// see [33] in Citation.md
/**
 * one picture someone put in the app so an admin can browse it and remove it (US 03.03.01 03.06.01)
 *
 * @property url link to the picture
 * @property kind if its a profile picture or a campsite picture
 * @property ownerId device id of the user for a profile picture or the campsite id for a campsite picture
 * @property name who or what its a picture of, the users name or the campsites name
 */
data class UploadedImage(
    val url: String,
    val kind: Kind,
    val ownerId: String,
    val name: String,
) {
    /** where a picture is shown in the app */
    enum class Kind {
        /** a users profile picture */
        PROFILE,

        /** a campsites promo picture */
        CAMPSITE,
    }

    companion object {
        /**
         * every picture the users and campsites have, profile pictures first
         *
         * anyone with no picture or a blank link is left out
         *
         * @param users every user
         * @param campsites every campsite
         * @return one entry per picture
         */
        fun from(users: List<User>, campsites: List<Campsite>): List<UploadedImage> {
            val profiles = users.mapNotNull { user ->
                user.profileImageUrl?.takeIf { it.isNotBlank() }?.let {
                    UploadedImage(it, Kind.PROFILE, user.deviceId, user.name)
                }
            }
            val sites = campsites.mapNotNull { campsite ->
                campsite.imageUrl?.takeIf { it.isNotBlank() }?.let {
                    UploadedImage(it, Kind.CAMPSITE, campsite.id, campsite.name)
                }
            }
            return profiles + sites
        }
    }
}
