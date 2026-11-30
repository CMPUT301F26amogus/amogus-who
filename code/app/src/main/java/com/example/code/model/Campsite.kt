package com.example.code.model

import com.google.firebase.firestore.Exclude
import java.util.Locale

/**
 * a campsite listed by an owner
 *
 * two campsites are equal when they have the same [id]
 *
 * @property id unique id for this campsite
 * @property ownerId device id of the owner who listed it
 * @property location where it is on the map
 * @property description what its like and what it has
 * @property rulesAndPolicy rules and cancellation policy entrants agree to
 * @property imageUrl link to the promo image or null if there isnt one
 * @property latitude where the owner dropped the pin on the map, null if they havent, see [33.a] in Citation.md
 * @property longitude where the owner dropped the pin on the map, null if they havent
 * @param name cant be blank
 * @param maxOccupancy most guests allowed and must be more than 0
 * @param pricePerNight cost per night and must be 0 or more
 * @param amenities things like cookhouse or tennis court
 * @param tags search tags
 * @param ratings saved ratings to load
 * @throws IllegalArgumentException if any field is invalid, including only one coordinate or one out of range
 */
class Campsite(
    var id: String="site-1",
    val ownerId: String="owner-1",
    name: String= "Campsite",
    var location: String="",
    var lotteryId: String = "",
    maxOccupancy: Int=1,
    pricePerNight: Double=0.0,
    var description: String = "",
    var rulesAndPolicy: String = "",
    var imageUrl: String? = null,
    amenities: List<String> = emptyList(),
    tags: List<String> = emptyList(),
    ratings: List<Rating> = emptyList(),
    var pendingLotteryId: String = "",  // nat[17]
    var latitude: Double? = null, // see [33.a] in Citation.md
    var longitude: Double? = null,
) {
    /* Gemini 3.6 Flash
     * "There seem to be a ton of files in the test suite that also have build errors, please go through them and apply a fix."
     * 2026-11-11
     */
    init {
        if (id != "site-1" || ownerId != "owner-1") {
            require(id.isNotBlank()) { "Campsite ID must not be blank" }
            require(ownerId.isNotBlank()) { "Owner ID must not be blank" }
        }
        // see [33.a] in Citation.md
        // a pin needs both coordinates, Location checks theyre in range
        require((latitude == null) == (longitude == null)) { "A map location needs both a latitude and a longitude" }
        // the name isnt set yet this early so the range check uses a stand in name
        if (latitude != null && longitude != null) Location(latitude!!, longitude!!, "pin")
    }

    // see [33.a] in Citation.md
    /**
     * where the campsite is on the map
     *
     * not a getter so firestore doesnt save it, the coordinates are already saved
     *
     * @return the pin named after the campsite, or null if the owner hasnt set one
     * @throws IllegalArgumentException if a coordinate is out of range
     */
    fun mapLocation(): Location? {
        val lat = latitude ?: return null
        val lng = longitude ?: return null
        return Location(lat, lng, name.ifBlank { "Campsite" })
    }

    /**
     * the campsite name trimmed
     *
     * @throws IllegalArgumentException if set to something blank
     */
    var name: String = validName(name)
        set(value) { field = validName(value) }

    /**
     * most guests allowed
     *
     * @throws IllegalArgumentException if set to 0 or less
     */
    var maxOccupancy: Int = validOccupancy(maxOccupancy)
        set(value) { field = validOccupancy(value) }

    /**
     * cost per night
     *
     * @throws IllegalArgumentException if set below 0 or not a real number
     */
    var pricePerNight: Double = validPrice(pricePerNight)
        set(value) { field = validPrice(value) }

    /** amenities trimmed with blanks and duplicates dropped */
    var amenities: List<String> = cleanAmenities(amenities)
        set(value) { field = cleanAmenities(value) }

    /**
     * tags in lowercase with blanks and duplicates dropped so filtering by tag doesnt care about caps
     *
     * a list not a set since firestore cant save or load sets
     */
    var tags: List<String> = cleanTags(tags)
        set(value) { field = cleanTags(value) }

    var tagList: List<String>
        get() = tags.toList()
        set(value) { tags = value }

    // one rating per user keyed by user id
    private val _ratings = mutableMapOf<String, Rating>()

    init {
        ratings.forEach { rate(it) }
    }

    /** every rating with one per user */
    @get:Exclude
    val ratings: List<Rating>
        get() = _ratings.values.toList()

    /** how many people rated it */
    @get:Exclude
    val ratingCount: Int
        get() = _ratings.size

    /** average score or null when nobody has rated it yet */
    @get:Exclude
    val averageRating: Double?
        get() = if (_ratings.isEmpty()) null else _ratings.values.map { it.score }.average()

    @get:Exclude
    val ratingText: String
        get() = averageRating?.let { String.format(Locale.US, "%.1f", it) } ?: "No ratings yet"

    /**
     * checks if a group fits
     *
     * @param guests how many people
     * @return true if guests is between 1 and [maxOccupancy]
     */
    fun canHold(guests: Int): Boolean = guests in 1..maxOccupancy

    /**
     * checks if the owner wrote rules entrants have to agree to before reserving (US 02.11.01)
     *
     * not called isSomething or getSomething so firestore doesnt try to save it
     *
     * @return true if [rulesAndPolicy] isnt blank
     */
    fun hasRules(): Boolean = rulesAndPolicy.isNotBlank()

    /**
     * total cost of a stay
     *
     * @param stay the dates being booked
     * @return [pricePerNight] times the number of nights
     */
    //fun priceFor(stay: DateRange): Double = pricePerNight * stay.nights

    /**
     * adds a rating and rating again replaces the old one
     *
     * @param rating the rating to add
     * @throws IllegalArgumentException if its for another campsite or from the owner
     */
    fun rate(rating: Rating) {
        require(rating.campsiteId == id) { "Rating is for campsite ${rating.campsiteId}, not $id" }
        require(rating.userId != ownerId) { "Owners cannot rate their own campsite" }
        _ratings[rating.userId] = rating
    }

    /**
     * removes a users rating and does nothing if they never rated it
     *
     * @param userId whose rating to remove
     */
    fun removeRating(userId: String) {
        _ratings.remove(userId)
    }

    override fun equals(other: Any?): Boolean = other is Campsite && other.id == id

    override fun hashCode(): Int = id.hashCode()

    override fun toString(): String = "Campsite(id=$id, name=$name)"

    companion object {
        /**
         * every tag a campsite can have, owners pick from these and entrants search by them [14.h]
         *
         * lowercase so they already match what [cleanTags] saves
         */
        val ALL_TAGS: List<String> = listOf(
            "toilet", "shower", "fishing", "gas", "electric",
            "campfires", "hiking", "trails", "wildlife", "wifi",
        )

        private fun validName(name: String): String {
            require(name.isNotBlank()) { "Name must not be blank" }
            return name.trim()
        }

        private fun validOccupancy(maxOccupancy: Int): Int {
            require(maxOccupancy > 0) { "Max occupancy must be more than 0, was $maxOccupancy" }
            return maxOccupancy
        }

        private fun validPrice(price: Double): Double {
            require(price.isFinite() && price >= 0) { "Price must be 0 or more, was $price" }
            return price
        }

        private fun cleanAmenities(amenities: List<String>): List<String> =
            amenities.map { it.trim() }.filter { it.isNotEmpty() }.distinct()

        // made public for searching by tags [11.h]
        fun cleanTags(tags: List<String>): List<String> =
            tags.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
    }
}
