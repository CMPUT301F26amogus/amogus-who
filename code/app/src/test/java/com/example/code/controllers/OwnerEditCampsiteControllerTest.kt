package com.example.code.controllers

import Model
import org.junit.Assert.assertEquals
import com.example.code.model.Campsite
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// see [32.a] and [33.a] in Citation.md
/**
 * tests what the add and edit campsite screen shows and saves for photos and map pins
 * campsites dont have a booking period anymore, the lottery has the only one, see [37.a] in Citation.md
 * saving goes to firestore so thats tested in the app
 */
class OwnerEditCampsiteControllerTest {
    // the model is lazy about firebase so this doesnt need it running
    private val controller = OwnerEditCampsiteController(Model())

    // see [32.a] in Citation.md
    @Test
    fun pickedPhotoShowsOverTheSavedOne() {
        assertEquals("picked", controller.photoToShow("picked", removed = false, saved = "https://saved"))
    }

    @Test
    fun savedPhotoShowsUntilChanged() {
        assertEquals("https://saved", controller.photoToShow(null, removed = false, saved = "https://saved"))
    }

    @Test
    fun removedPhotoShowsNothing() {
        assertNull(controller.photoToShow(null, removed = true, saved = "https://saved"))
    }

    @Test
    fun noPhotoShowsNothing() {
        assertNull(controller.photoToShow(null, removed = false, saved = null))
        assertNull(controller.photoToShow(null, removed = false, saved = " "))
    }

    // the Tags box [12.h]
    @Test
    fun typedTagsAreSplitOnCommas() {
        assertEquals(listOf("lake", "pets", "fire pit"), controller.tagsFromField("lake, pets, fire pit"))
    }

    @Test
    fun typedTagsAreCleaned() {
        assertEquals(listOf("lake", "pets"), controller.tagsFromField("  LAKE ,, Pets, lake , "))
    }

    @Test
    fun blankTagsBoxSavesNoTags() {
        assertEquals(emptyList<String>(), controller.tagsFromField(""))
        assertEquals(emptyList<String>(), controller.tagsFromField(" , "))
    }

    @Test
    fun savedTagsGoBackInTheBox() {
        assertEquals("lake, pets", controller.toTagsField(listOf("lake", "pets")))
        assertEquals("", controller.toTagsField(emptyList()))
    }

    @Test
    fun tagsSurviveGoingIntoTheBoxAndBack() {
        val saved = listOf("lake", "pets", "fire pit")
        assertEquals(saved, controller.tagsFromField(controller.toTagsField(saved)))
    }

    @Test
    fun campsiteMadeWithTypedTagsCanBeSearched() {
        // what the owner types has to be found by what an entrant types in search
        val campsite = Campsite(name = "Pine Lake", tags = controller.tagsFromField("Lake, Pets"))
        assertTrue(SearchController(Model()).matchesTags(campsite, "pets, LAKE"))
    }

    // see [33.a] in Citation.md
    @Test
    fun movedPinIsSavedAsCoordinates() {
        assertEquals(mapOf("latitude" to 52.87, "longitude" to -118.08), controller.pinUpdates(52.87 to -118.08))
    }

    @Test
    fun noPinLeavesTheMapLocationAlone() {
        assertEquals(emptyMap<String, Any>(), controller.pinUpdates(null))
    }
}
