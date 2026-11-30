package com.example.code.model

// see [23.a] and [26.a] in Citation.md
/**
 * one picture someone put in the app so an admin can browse it and remove it (US 03.03.01 03.06.01)
 *
 * @property url link to the picture
 * @property kind if its a profile picture or a campsite picture
 * @property ownerId device id of the user for a profile picture or the campsite id for a campsite picture
 * @property name who or what its a picture of, the users name or the campsites name
 * @property uploader name of who put it up, the user for a profile picture or the campsites owner, blank if theyre gone
 * @property uploadedAt when it was uploaded in epoch millis or null if its a link from somewhere else
 */
data class UploadedImage(
    val url: String,
    val kind: Kind,
    val ownerId: String,
    val name: String,
    val uploader: String = "",
    val uploadedAt: Long? = null,
) {
    /** where a picture is shown in the app */
    enum class Kind {
        /** a users profile picture */
        PROFILE,

        /** a campsites promo picture */
        CAMPSITE,
    }

    /**
     * checks if a search matches who uploaded it or what its a picture of
     *
     * @param query what the admin typed, blank matches everything
     * @return true if the uploader or the name contains the query ignoring case
     */
    fun matches(query: String): Boolean {
        val q = query.trim()
        return q.isEmpty() || uploader.contains(q, ignoreCase = true) || name.contains(q, ignoreCase = true)
    }

    companion object {
        /**
         * every picture the users and campsites have, profile pictures first
         *
         * anyone with no picture or a blank link is left out
         *
         * @param users every user, also used to find each campsites owner
         * @param campsites every campsite
         * @return one entry per picture with no upload time yet
         */
        fun from(users: List<User>, campsites: List<Campsite>): List<UploadedImage> {
            val names = users.associate { it.deviceId to it.name }
            val profiles = users.mapNotNull { user ->
                user.profileImageUrl?.takeIf { it.isNotBlank() }?.let {
                    UploadedImage(it, Kind.PROFILE, user.deviceId, user.name, uploader = user.name)
                }
            }
            val sites = campsites.mapNotNull { campsite ->
                campsite.imageUrl?.takeIf { it.isNotBlank() }?.let {
                    UploadedImage(it, Kind.CAMPSITE, campsite.id, campsite.name, uploader = names[campsite.ownerId] ?: "")
                }
            }
            return profiles + sites
        }
    }
}
