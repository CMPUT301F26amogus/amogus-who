package com.example.code

import Model
import android.annotation.SuppressLint
import android.provider.Settings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.code.model.Campsite
import com.example.code.model.Role
import com.example.code.model.User
import com.example.code.views.ReviewsView
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

// see [38.a] in Citation.md
/**
 * user story tests for rating a campsite (US 01.13.01)
 *
 * shows the reviews screen on its own with a test campsite picked in the model like the campsite page does
 * puts the devices real profile back and deletes what the test made when its done
 */
@RunWith(AndroidJUnit4::class)
class RatingUserStoryTests {
    @SuppressLint("HardwareIds")
    private val deviceId: String = Settings.Secure.getString(
        InstrumentationRegistry.getInstrumentation().targetContext.contentResolver,
        Settings.Secure.ANDROID_ID,
    )

    private val usersRef by lazy { Firebase.firestore.collection("users") }
    private val campsiteRef by lazy { Firebase.firestore.collection("campsites") }
    private val userDoc by lazy { usersRef.document(deviceId) }

    // someone elses campsite the entrant can rate
    private val campsite = Campsite(
        id = "us-01-13-site-$deviceId",
        ownerId = "us-01-13-owner-$deviceId",
        name = "US 01.13.01 Rated Campsite",
        location = "Test Park",
        maxOccupancy = 4,
    )

    // a campsite this device owns, owners cant rate their own
    private val myCampsite = Campsite(
        id = "us-01-13-my-site-$deviceId",
        ownerId = deviceId,
        name = "US 01.13.01 My Campsite",
        location = "Test Park",
        maxOccupancy = 4,
    )

    // another camper who already left a review
    private val reviewer = User(deviceId = "us-01-13-reviewer-$deviceId", name = "US 01.13 Reviewer", role = Role.ENTRANT)

    private lateinit var model: Model
    private var savedUser: Map<String, Any>? = null

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun <T> await(task: Task<T>): T = Tasks.await(task, 10, TimeUnit.SECONDS)

    private fun ratingDoc(site: Campsite, userId: String) = campsiteRef.document(site.id).collection("ratings").document(userId)

    @Before
    fun seed() {
        savedUser = await(userDoc.get()).data
        await(userDoc.set(User(deviceId = deviceId, name = "US Test ENTRANT", role = Role.ENTRANT)))
        await(usersRef.document(reviewer.deviceId).set(reviewer))
        await(campsiteRef.document(campsite.id).set(campsite))
        await(campsiteRef.document(myCampsite.id).set(myCampsite))
        await(ratingDoc(campsite, reviewer.deviceId).set(mapOf(
            "userId" to reviewer.deviceId, "campsiteId" to campsite.id,
            "title" to "Lovely spot", "review" to "Quiet and clean.", "score" to 2,
        )))

        model = Model().apply { setDeviceInformation(deviceId) }
        val view = ReviewsView(model)
        model.addView(view)
        composeTestRule.setContent {
            val navController = rememberNavController()
            NavHost(navController = navController, startDestination = Routes.REVIEWS) {
                composable(Routes.REVIEWS) { view.ShowScreen(navController) }
            }
        }
    }

    @After
    fun cleanUp() {
        listOf(campsite, myCampsite).forEach { site ->
            listOf(deviceId, reviewer.deviceId).forEach { await(ratingDoc(site, it).delete()) }
            await(campsiteRef.document(site.id).delete())
        }
        await(usersRef.document(reviewer.deviceId).delete())
        savedUser?.let { await(userDoc.set(it)) } ?: await(userDoc.delete())
    }

    // opens the reviews for a campsite the way the campsite pages Reviews button does
    private fun openReviews(site: Campsite) {
        composeTestRule.runOnUiThread { model.getCampsite(site.id) { model.settTempCampsite(it) } }
        waitForText(site.name)
    }

    private fun waitForText(text: String) {
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForTag(tag: String) {
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    // fills in the form and posts it like an entrant would
    private fun writeReview(stars: Int, title: String, review: String) {
        composeTestRule.onNodeWithTag("WriteReviewButton").performClick()
        waitForTag("reviewTitleInput")
        if (stars > 0) composeTestRule.onNodeWithTag("star-$stars").performClick()
        composeTestRule.onNodeWithTag("reviewTitleInput").performTextClearance()
        composeTestRule.onNodeWithTag("reviewTitleInput").performTextInput(title)
        composeTestRule.onNodeWithTag("reviewTextInput").performTextClearance()
        composeTestRule.onNodeWithTag("reviewTextInput").performTextInput(review)
        Espresso.closeSoftKeyboard()
        composeTestRule.onNodeWithTag("CreateReviewButton").performClick()
    }

    private fun savedScore(site: Campsite): Long? = await(ratingDoc(site, deviceId).get()).getLong("score")

    // US 01.13.01
    // as an entrant i want to give a rating for a campsite
    @Test
    fun us_01_13_01_entrant_rates_campsite() {
        openReviews(campsite)
        // the review thats already there shows who wrote it, not their device id
        waitForText("US 01.13 Reviewer")
        composeTestRule.onNodeWithText("Lovely spot").assertIsDisplayed()
        composeTestRule.onNodeWithTag("RatingsDisplay").assertTextContains("2.0")

        writeReview(4, "Great views", "Would stay again")

        waitForText("Thanks for rating!")
        // its saved under this device with what they wrote
        val saved = await(ratingDoc(campsite, deviceId).get())
        assertEquals(4L, saved.getLong("score"))
        assertEquals("Great views", saved.getString("title"))
        assertEquals("Would stay again", saved.getString("review"))

        // back on the list with their review, their name and the new average of 2 and 4
        waitForText("Great views")
        composeTestRule.onNodeWithText("US Test ENTRANT").assertIsDisplayed()
        composeTestRule.onNodeWithTag("RatingsDisplay").assertTextContains("3.0")
    }

    // US 01.13.01
    // rating again changes their rating instead of adding a second one
    @Test
    fun us_01_13_01_rating_again_replaces_old_rating() {
        openReviews(campsite)
        writeReview(1, "Too buggy", "")
        waitForText("Thanks for rating!")
        assertEquals(1L, savedScore(campsite))

        // the form starts from what they said last time
        composeTestRule.onNodeWithTag("WriteReviewButton").performClick()
        composeTestRule.waitUntil(10_000) {
            runCatching { composeTestRule.onNodeWithTag("reviewTitleInput").assertTextContains("Too buggy") }.isSuccess
        }
        composeTestRule.onNodeWithTag("CancelButton").performClick()

        writeReview(5, "Bugs were gone", "Came back in the fall")
        composeTestRule.waitUntil(10_000) { savedScore(campsite) == 5L }
        assertEquals(1, await(campsiteRef.document(campsite.id).collection("ratings").whereEqualTo("userId", deviceId).get()).size())
        waitForText("Bugs were gone")
        composeTestRule.onAllNodesWithText("Too buggy").fetchSemanticsNodes().let { assertEquals(0, it.size) }
    }

    // US 01.13.01
    // a rating needs stars, nothing is saved without them and the form stays open to fix it
    @Test
    fun us_01_13_01_rating_needs_stars() {
        openReviews(campsite)
        writeReview(0, "No stars", "")

        waitForText("Give a rating from 1 to 5 first")
        composeTestRule.onNodeWithTag("reviewTitleInput").assertIsDisplayed()
        assertFalse(await(ratingDoc(campsite, deviceId).get()).exists())
    }

    // US 01.13.01
    // owners cant rate their own campsite so they dont get the button
    @Test
    fun us_01_13_01_owner_cant_rate_own_campsite() {
        openReviews(myCampsite)
        waitForTag("noReviews")
        composeTestRule.onNodeWithTag("WriteReviewButton").assertDoesNotExist()
        assertFalse(await(ratingDoc(myCampsite, deviceId).get()).exists())
    }
}
