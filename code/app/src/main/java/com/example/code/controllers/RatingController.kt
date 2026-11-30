package com.example.code.controllers

import Model
import com.example.code.model.Campsite
import com.example.code.model.Rating

/** lets an entrant rate and review a campsite */
class RatingController(private val model: Model) {
    companion object{
        const val MAX_TITLE = 60
        const val MAX_REVIEW = 500
    }

    /** owners cannot rate their own campsite */
    fun canRate(campsite: Campsite): Boolean = campsite.ownerId != model.currentDeviceId

    fun loadMyRating(campId: String, onResult: (Rating?) -> Unit) {
        model.getMyRating(campId, onResult)
    }

    /**
     * saves the rating. Rating again replaces the old one, so nobody can rate twice
     *
     * @param score from 1 to 5
     * @param title optional short title
     * @param review optional written review
     * @param onResult called with true or false and a message to show the user
     */
    fun submit(campId: String, score: Int, title: String, review: String, onResult: (Boolean, String) -> Unit) {
        var campsite = Campsite()
        model.getCampsite(campId) {
            if (it != null){
                campsite = it
            } else {
                onResult(false, "campsite could not be retrieved")
            }
        }
        if (!canRate(campsite)) {
            onResult(false, "You can't rate your own campsite")
            return
        }
        if (score !in Rating.MIN_SCORE..Rating.MAX_SCORE) {
            onResult(false, "Give a rating from ${Rating.MIN_SCORE} to ${Rating.MAX_SCORE} first")
            return
        }
        if (title.trim().length > MAX_TITLE) {
            onResult(false, "The title can be at most $MAX_TITLE characters")
            return
        }
        if (review.trim().length > MAX_REVIEW) {
            onResult(false, "The review can be at most $MAX_REVIEW characters")
            return
        }
        model.createRating(campsite.id, title, review, score) { saved, error ->
            if (!saved) {
                onResult(false, error?: "Couldn't save you rating")
                return@createRating
            }
            model.getCampsite(campsite.id) { fresh ->
                if (fresh != null) model.settTempCampsite(fresh)
                onResult(true, "Thanks for rating!")
            }
        }
    }
}