package com.example.code

import Model
import android.annotation.SuppressLint
import android.provider.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.code.model.AvailabilitySchedule
import com.example.code.model.Campsite
import com.example.code.views.AddEditCampsite
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.firestore
import com.google.firebase.storage.storage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

/**
 * user story tests for the owner side of US 02.11.01 and the booking period (US 02.04.04)
 *
 * the owner writes the rules entrants have to agree to on the add and edit campsite screen
 * and sets when the campsite can be booked, see [28.a] in Citation.md
 * the entrant side where they tick the box is in ReserveCampsiteUserStoryTests
 * shows the screen on its own like ReserveCampsiteUserStoryTests and deletes what the test made when its done
 */
@RunWith(AndroidJUnit4::class)
class CampsiteRulesUserStoryTests {
    @SuppressLint("HardwareIds")
    private val deviceId: String = Settings.Secure.getString(
        InstrumentationRegistry.getInstrumentation().targetContext.contentResolver,
        Settings.Secure.ANDROID_ID,
    )

    private val campsiteRef by lazy { Firebase.firestore.collection("campsites") }

    // made up name so the add test can find the campsite it made and only delete that one
    private val newCampsiteName = "US 02.11.01 New Campsite $deviceId"

    // a campsite this device owns that already has rules for the edit test
    private val existingCampsite = Campsite(
        id = "us-02-11-edit-site-$deviceId",
        ownerId = deviceId,
        name = "US 02.11.01 Edit Campsite",
        location = "Test Park",
        maxOccupancy = 4,
        pricePerNight = 25.0,
        rulesAndPolicy = "Quiet hours start at 11pm.",
        availability = AvailabilitySchedule(listOf("2027-05-01", "2027-05-31")),
    )

    // see [28.a] in Citation.md
    // an older campsite saved before the booking period was required, like most of the real ones
    private val noPeriodCampsite = Campsite(
        id = "us-02-04-04-no-period-$deviceId",
        ownerId = deviceId,
        name = "US 02.04.04 No Period Campsite",
        location = "Test Park",
        maxOccupancy = 4,
        pricePerNight = 25.0,
        availability = AvailabilitySchedule(listOf("", "")),
    )

    // see [32.a] in Citation.md
    // a campsite this device owns that already has a photo for the remove photo test
    private val photoCampsite = Campsite(
        id = "us-02-01-02-photo-site-$deviceId",
        ownerId = deviceId,
        name = "US 02.01.02 Photo Campsite",
        location = "Test Park",
        maxOccupancy = 4,
        pricePerNight = 25.0,
        availability = AvailabilitySchedule(listOf("2027-05-01", "2027-05-31")),
    )

    // see [33.a] in Citation.md
    // a campsite this device owns that already has a pin in jasper for the edit test
    private val pinnedCampsite = Campsite(
        id = "us-02-01-02-pinned-site-$deviceId",
        ownerId = deviceId,
        name = "US 02.01.02 Pinned Campsite",
        location = "Jasper National Park",
        maxOccupancy = 4,
        pricePerNight = 25.0,
        availability = AvailabilitySchedule(listOf("2027-05-01", "2027-05-31")),
        latitude = 52.87,
        longitude = -118.08,
    )

    private val photosRef by lazy { Firebase.storage.reference.child("campsiteImages") }

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun <T> await(task: Task<T>): T = Tasks.await(task, 10, TimeUnit.SECONDS)

    // the campsites the add test made with its made up name
    private fun newCampsites(): List<DocumentSnapshot> =
        await(campsiteRef.whereEqualTo("ownerId", deviceId).whereEqualTo("name", newCampsiteName).get()).documents

    // shows the add or edit screen for whatever campsite is picked in the model
    // starts on a stand in for the owners campsite list so saving has somewhere to go back to
    private fun showScreen(picked: Campsite?) {
        val model = Model().apply {
            setDeviceInformation(deviceId)
            settTempCampsite(picked)
        }
        val view = AddEditCampsite(model)
        view.update(model)
        composeTestRule.setContent {
            val navController = rememberNavController()
            NavHost(navController = navController, startDestination = "campsites") {
                composable("campsites") { Text("Owner campsites screen") }
                composable("addEdit") { view.ShowScreen(navController) }
            }
            LaunchedEffect(Unit) { navController.navigate("addEdit") }
        }
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithText("Save Changes").fetchSemanticsNodes().isNotEmpty()
        }
    }

    // presses save and waits to land back on the campsite list
    private fun save() {
        composeTestRule.onNodeWithText("Save Changes").performScrollTo().performClick()
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithText("Owner campsites screen").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @After
    fun cleanUp() {
        // photos the tests uploaded go too, a campsite without one counts as already gone, see [32.a] in Citation.md
        pickers.forEach { it.close() }
        val photoIds = newCampsites().map { it.id } + existingCampsite.id + photoCampsite.id
        photoIds.forEach { id -> runCatching { await(photosRef.child(id).delete()) } }
        newCampsites().forEach { await(it.reference.delete()) }
        await(campsiteRef.document(existingCampsite.id).delete())
        await(campsiteRef.document(noPeriodCampsite.id).delete())
        await(campsiteRef.document(photoCampsite.id).delete())
        await(campsiteRef.document(pinnedCampsite.id).delete()) // see [33.a] in Citation.md
    }

    // see [33.a] in Citation.md
    // taps the middle of the map picker, which drops the pin where the map is looking
    private fun tapMapPicker() {
        composeTestRule.onNodeWithTag("campsiteLocationPicker").performScrollTo().performClick()
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithText("Pin: ", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    // see [32.a] in Citation.md
    // the stand in pickers, closed after the test since the app uploads their picture when saving
    private val pickers = mutableListOf<PhotoPickerStub>()

    // picks a photo through the stand in picker and waits for the preview
    private fun pickPhoto() {
        val picker = PhotoPickerStub().also { pickers.add(it) }
        composeTestRule.onNodeWithTag("pickCampsitePhoto").performScrollTo().performClick()
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithTag("campsitePhotoPreview").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(1, picker.opened)
        picker.stopAnswering()
    }

    // true if the campsite has a photo file in firebase storage
    private fun hasStoredPhoto(campsiteId: String): Boolean =
        runCatching { await(photosRef.child(campsiteId).metadata) }.isSuccess

    // see [28.a] in Citation.md
    // fills in the required boxes on the add screen, the booking period is typed as digits like the date boxes take
    private fun fillNewCampsite(bookingOpen: String = "06012027", bookingEnd: String = "06302027") {
        composeTestRule.onNodeWithText("Campsite Name").performScrollTo().performTextInput(newCampsiteName)
        composeTestRule.onNodeWithText("Park / Area").performScrollTo().performTextInput("Test Park")
        composeTestRule.onNodeWithText("Max Guests").performScrollTo().performTextInput("4")
        composeTestRule.onNodeWithText("Price Per Night").performScrollTo().performTextInput("25")
        if (bookingOpen.isNotEmpty()) composeTestRule.onNodeWithText("Bookings Open").performScrollTo().performTextInput(bookingOpen)
        if (bookingEnd.isNotEmpty()) composeTestRule.onNodeWithText("Bookings End").performScrollTo().performTextInput(bookingEnd)
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "lets start with writing the user story tests for these" (US 02.11.01), 2026-11-26
    see [10.a] in Citation.md
    */
    // US 02.11.01
    // the owner writes rules when listing a new campsite and they get saved with it
    @Test
    fun us_02_11_01_owner_adds_campsite_with_rules() {
        val rules = "No pets. Campfires in the fire pit only."
        showScreen(null)

        fillNewCampsite()
        composeTestRule.onNodeWithTag("campsiteRulesInputField").performScrollTo().performTextInput(rules)
        save()

        val saved = newCampsites().single().toObject(Campsite::class.java)!!
        assertEquals(rules, saved.rulesAndPolicy)
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "lets start with writing the user story tests for these" (US 02.11.01), 2026-11-26
    see [10.a] in Citation.md
    */
    // US 02.11.01
    // editing a campsite shows the rules it has now and saves the new ones
    @Test
    fun us_02_11_01_owner_edits_campsite_rules() {
        await(campsiteRef.document(existingCampsite.id).set(existingCampsite))
        val newRules = "Quiet hours start at 10pm. No generators."
        showScreen(existingCampsite)

        composeTestRule.onNodeWithTag("campsiteRulesInputField")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains(existingCampsite.rulesAndPolicy)
            .performTextReplacement(newRules)
        save()

        val saved = await(campsiteRef.document(existingCampsite.id).get()).toObject(Campsite::class.java)!!
        assertEquals(newRules, saved.rulesAndPolicy)
        // the other fields are left alone
        assertEquals(existingCampsite.name, saved.name)
        assertEquals(existingCampsite.maxOccupancy, saved.maxOccupancy)
        assertEquals(existingCampsite.availability.openNights, saved.availability.openNights)
    }

    // see [28.a] in Citation.md
    // US 02.04.04
    // as a campsite owner i want to set a booking period, its saved when the campsite is added
    @Test
    fun us_02_04_04_owner_sets_booking_period_when_adding() {
        showScreen(null)
        fillNewCampsite(bookingOpen = "06012027", bookingEnd = "06302027")
        save()

        val saved = newCampsites().single().toObject(Campsite::class.java)!!
        assertEquals(listOf("2027-06-01", "2027-06-30"), saved.availability.openNights)
    }

    // US 02.04.04
    // a campsite cant be added without a booking period or lottery winners would have no dates to pick
    @Test
    fun us_02_04_04_cant_add_campsite_without_booking_period() {
        showScreen(null)
        fillNewCampsite(bookingOpen = "", bookingEnd = "")
        composeTestRule.onNodeWithText("Save Changes").performScrollTo().performClick()
        Thread.sleep(2_000)

        // still on the form and nothing was saved
        composeTestRule.onNodeWithText("Save Changes").assertExists()
        assertTrue(newCampsites().isEmpty())
    }

    // US 02.04.04
    // an end before the start isnt a booking period
    @Test
    fun us_02_04_04_booking_end_has_to_be_after_open() {
        showScreen(null)
        fillNewCampsite(bookingOpen = "06302027", bookingEnd = "06012027")
        composeTestRule.onNodeWithText("Save Changes").performScrollTo().performClick()
        Thread.sleep(2_000)

        composeTestRule.onNodeWithText("Save Changes").assertExists()
        assertTrue(newCampsites().isEmpty())
    }

    // US 02.04.04
    // editing changes the booking period and leaves everything else alone
    @Test
    fun us_02_04_04_owner_changes_booking_period_when_editing() {
        await(campsiteRef.document(existingCampsite.id).set(existingCampsite))
        showScreen(existingCampsite)

        composeTestRule.onNodeWithText("Bookings Open").performScrollTo().performTextReplacement("07012027")
        composeTestRule.onNodeWithText("Bookings End").performScrollTo().performTextReplacement("07152027")
        save()

        val saved = await(campsiteRef.document(existingCampsite.id).get()).toObject(Campsite::class.java)!!
        assertEquals(listOf("2027-07-01", "2027-07-15"), saved.availability.openNights)
        assertEquals(existingCampsite.rulesAndPolicy, saved.rulesAndPolicy)
        assertEquals(existingCampsite.name, saved.name)
    }

    // US 02.04.04
    // an older campsite with no booking period gets one by editing it
    @Test
    fun us_02_04_04_owner_adds_booking_period_to_older_campsite() {
        await(campsiteRef.document(noPeriodCampsite.id).set(noPeriodCampsite))
        showScreen(noPeriodCampsite)

        // it has to have one now so saving without it doesnt work
        composeTestRule.onNodeWithText("Save Changes").performScrollTo().performClick()
        Thread.sleep(2_000)
        composeTestRule.onNodeWithText("Save Changes").assertExists()

        composeTestRule.onNodeWithText("Bookings Open").performScrollTo().performTextInput("08012027")
        composeTestRule.onNodeWithText("Bookings End").performScrollTo().performTextInput("08312027")
        save()

        val saved = await(campsiteRef.document(noPeriodCampsite.id).get()).toObject(Campsite::class.java)!!
        assertEquals(listOf("2027-08-01", "2027-08-31"), saved.availability.openNights)
    }

    // see [32.a] in Citation.md
    // US 02.01.02
    // the owner can give a new campsite a photo, its uploaded and saved with it
    @Test
    fun us_02_01_02_owner_adds_campsite_with_photo() {
        showScreen(null)
        composeTestRule.onNodeWithTag("noCampsitePhoto").assertIsDisplayed()
        composeTestRule.onNodeWithText("Add Photo").assertIsDisplayed()

        pickPhoto()
        composeTestRule.onNodeWithText("Change Photo").assertIsDisplayed()
        composeTestRule.onNodeWithText("Remove Photo").assertIsDisplayed()
        fillNewCampsite()
        save()

        val saved = newCampsites().single()
        assertNotNull(saved.getString("imageUrl"))
        assertTrue(hasStoredPhoto(saved.id))
    }

    // see [32.a] in Citation.md
    // US 02.01.02
    // the photo is optional, a campsite saves fine without one
    @Test
    fun us_02_01_02_owner_adds_campsite_without_photo() {
        showScreen(null)
        fillNewCampsite()
        save()

        val saved = newCampsites().single()
        assertNull(saved.getString("imageUrl"))
        assertTrue(!hasStoredPhoto(saved.id))
    }

    // see [32.a] in Citation.md
    // US 02.01.03
    // editing a campsite can add a photo and leaves the rest of it alone
    @Test
    fun us_02_01_03_owner_adds_photo_when_editing() {
        await(campsiteRef.document(existingCampsite.id).set(existingCampsite))
        showScreen(existingCampsite)
        composeTestRule.onNodeWithTag("noCampsitePhoto").assertIsDisplayed()

        pickPhoto()
        save()

        val saved = await(campsiteRef.document(existingCampsite.id).get())
        assertNotNull(saved.getString("imageUrl"))
        assertTrue(hasStoredPhoto(existingCampsite.id))
        assertEquals(existingCampsite.name, saved.getString("name"))
        assertEquals(existingCampsite.rulesAndPolicy, saved.getString("rulesAndPolicy"))
    }

    // see [32.a] in Citation.md
    // US 02.01.03
    // the owner can take a photo off, the file goes from storage too
    @Test
    fun us_02_01_03_owner_removes_photo_when_editing() {
        val file = photosRef.child(photoCampsite.id)
        PhotoPickerStub().use { await(file.putFile(android.net.Uri.fromFile(it.file))) }
        photoCampsite.imageUrl = await(file.downloadUrl).toString()
        await(campsiteRef.document(photoCampsite.id).set(photoCampsite))
        showScreen(photoCampsite)
        composeTestRule.onNodeWithTag("campsitePhotoPreview").assertExists()

        composeTestRule.onNodeWithTag("removeCampsitePhoto").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("noCampsitePhoto").assertIsDisplayed()
        save()

        val saved = await(campsiteRef.document(photoCampsite.id).get())
        assertNull(saved.getString("imageUrl"))
        assertTrue(!hasStoredPhoto(photoCampsite.id))
        assertEquals(photoCampsite.name, saved.getString("name"))
    }

    // see [32.a] in Citation.md
    // US 02.01.03
    // picking a photo and then cancelling doesnt change the campsite
    @Test
    fun us_02_01_03_cancelling_keeps_old_photo() {
        await(campsiteRef.document(existingCampsite.id).set(existingCampsite))
        showScreen(existingCampsite)

        pickPhoto()
        composeTestRule.onNodeWithText("Cancel").performScrollTo().performClick()
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithText("Owner campsites screen").fetchSemanticsNodes().isNotEmpty()
        }

        assertNull(await(campsiteRef.document(existingCampsite.id).get()).getString("imageUrl"))
        assertTrue(!hasStoredPhoto(existingCampsite.id))
    }

    // see [33.a] in Citation.md
    // US 02.01.02
    // the owner taps the map to say where a new campsite is and the pin is saved with it
    // the map starts on edmonton so tapping its middle drops the pin there
    @Test
    fun us_02_01_02_owner_drops_map_pin_when_adding() {
        showScreen(null)
        composeTestRule.onNodeWithTag("campsitePinText").performScrollTo().assertTextContains("No pin yet")

        tapMapPicker()
        fillNewCampsite()
        save()

        val saved = newCampsites().single()
        val lat = saved.getDouble("latitude")!!
        val lng = saved.getDouble("longitude")!!
        assertEquals(53.5461, lat, 0.5)
        assertEquals(-113.4938, lng, 0.5)
    }

    // see [33.a] in Citation.md
    // US 02.01.02
    // a campsite saves fine without a pin, it just isnt on the map
    @Test
    fun us_02_01_02_map_pin_is_optional() {
        showScreen(null)
        fillNewCampsite()
        save()

        val saved = newCampsites().single()
        assertNull(saved.getDouble("latitude"))
        assertNull(saved.getDouble("longitude"))
    }

    // see [33.a] in Citation.md
    // US 02.01.03
    // an older campsite with no pin gets one by editing it, the rest stays the same
    @Test
    fun us_02_01_03_owner_adds_map_pin_when_editing() {
        await(campsiteRef.document(existingCampsite.id).set(existingCampsite))
        showScreen(existingCampsite)

        tapMapPicker()
        save()

        val saved = await(campsiteRef.document(existingCampsite.id).get())
        assertEquals(53.5461, saved.getDouble("latitude")!!, 0.5)
        assertEquals(-113.4938, saved.getDouble("longitude")!!, 0.5)
        assertEquals(existingCampsite.name, saved.getString("name"))
    }

    // see [33.a] in Citation.md
    // US 02.01.03
    // editing shows where the pin is now and saving without touching the map keeps it
    @Test
    fun us_02_01_03_editing_keeps_map_pin() {
        await(campsiteRef.document(pinnedCampsite.id).set(pinnedCampsite))
        showScreen(pinnedCampsite)
        composeTestRule.onNodeWithTag("campsitePinText").performScrollTo().assertTextContains("Pin: 52.87000, -118.08000")

        save()

        val saved = await(campsiteRef.document(pinnedCampsite.id).get())
        assertEquals(52.87, saved.getDouble("latitude")!!, 0.00001)
        assertEquals(-118.08, saved.getDouble("longitude")!!, 0.00001)
    }
}
