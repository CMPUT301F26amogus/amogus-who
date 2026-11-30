package com.example.code

import Model
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.code.model.AvailabilitySchedule
import com.example.code.model.Campsite
import com.example.code.views.AddEditCampsite
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AddEditCampsiteTest {

    @get:Rule
    val activityRule = ActivityScenarioRule(MainActivity::class.java)

    /* Gemini 3.6 Flash
     * "There seem to be a ton of files in the test suite that also have build errors, please go through them and apply a fix."
     * 2026-11-11
     */
    @Test
    fun Check() {
        val model = Model()
        val aView = AddEditCampsite(model)
    }

    // the isEdit flag was taken out so the view picks add or edit from the models temp campsite
    @Test
    fun noTempCampsite_isAddMode() {
        val model = Model()
        model.settTempCampsite(null)
        val aView = AddEditCampsite(model)
        aView.update(model)
        assertEquals("Add Campsite", aView.headerName)
    }

    @Test
    fun tempCampsite_isEditMode() {
        val model = Model()
        model.settTempCampsite(Campsite(name = "Pine Ridge", location = "Jasper", maxOccupancy = 6))
        val aView = AddEditCampsite(model)
        aView.update(model)
        assertEquals("Edit Campsite", aView.headerName)
        assertEquals("Pine Ridge", aView.campsiteName)
        assertEquals("6", aView.maxGuests)
    }

    // see [28.a] in Citation.md
    // editing puts the saved booking period back in the date boxes as digits like they take (US 02.04.04)
    @Test
    fun tempCampsite_loadsBookingPeriod() {
        val model = Model()
        model.settTempCampsite(
            Campsite(name = "Pine Ridge", availability = AvailabilitySchedule(listOf("2027-06-01", "2027-06-30")))
        )
        val aView = AddEditCampsite(model)
        aView.update(model)
        assertEquals("06012027", aView.bookingPeriodStart)
        assertEquals("06302027", aView.bookingPeriodEnd)

        // going back to add clears them
        model.settTempCampsite(null)
        aView.update(model)
        assertEquals("", aView.bookingPeriodStart)
        assertEquals("", aView.bookingPeriodEnd)
    }
}
