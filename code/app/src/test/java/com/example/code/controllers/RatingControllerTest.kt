package com.example.code.controllers

import Model
import com.example.code.model.Campsite
import com.example.code.model.Rating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// see [38.a] in Citation.md
/**
 * tests checking a rating before its sent (US 01.13.01)
 * saving it goes to firestore so thats tested in the app
 */
class RatingControllerTest {
    // the model is lazy about firebase so this doesnt need it running
    private val model = Model().apply { setDeviceInformation("me") }
    private val controller = RatingController(model)

    @Test
    fun starsAndNothingElseIsFine() {
        assertNull(controller.whyCantSubmit(4, "", ""))
        assertNull(controller.whyCantSubmit(1, "Nice", "Would stay again"))
        assertNull(controller.whyCantSubmit(5, "", ""))
    }

    @Test
    fun noStarsIsRefused() {
        assertEquals("Give a rating from 1 to 5 first", controller.whyCantSubmit(0, "Nice", ""))
        assertEquals("Give a rating from 1 to 5 first", controller.whyCantSubmit(6, "", ""))
    }

    @Test
    fun longTitleOrReviewIsRefused() {
        val title = "a".repeat(RatingController.MAX_TITLE + 1)
        val review = "b".repeat(RatingController.MAX_REVIEW + 1)
        assertEquals("The title can be at most 60 characters", controller.whyCantSubmit(3, title, ""))
        assertEquals("The review can be at most 500 characters", controller.whyCantSubmit(3, "", review))
        // spaces around it dont count
        assertNull(controller.whyCantSubmit(3, "  " + "a".repeat(RatingController.MAX_TITLE) + "  ", ""))
    }

    @Test
    fun badRatingFailsWithoutTouchingFirebase() {
        var result: Pair<Boolean, String>? = null
        controller.submit("camp-1", 0, "", "") { ok, message -> result = ok to message }
        assertEquals(false to "Give a rating from 1 to 5 first", result)
    }

    @Test
    fun ownersCantRateTheirOwnCampsite() {
        assertFalse(controller.canRate(Campsite(id = "mine", ownerId = "me")))
        assertTrue(controller.canRate(Campsite(id = "theirs", ownerId = "someone")))
    }

    @Test
    fun reviewsShowTheReviewersName() {
        val rating = Rating("u1", "camp-1", score = 4)
        assertEquals("Jordan Lee", controller.reviewerName(rating, mapOf("u1" to "Jordan Lee")))
        // a deleted profile or one without a name still shows something friendly
        assertEquals("Camper", controller.reviewerName(rating, emptyMap()))
        assertEquals("Camper", controller.reviewerName(rating, mapOf("u1" to " ")))
    }
}
