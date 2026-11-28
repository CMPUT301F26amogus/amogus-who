package com.example.code.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// see [33] in Citation.md
/**
 * tests building the list of pictures an admin browses (US 03.06.01)
 * loading and removing them goes to firebase so thats tested in the app
 */
class UploadedImageTest {
    private val alex = User(deviceId = "alex", name = "Alex John", profileImageUrl = "https://example.com/alex.png")
    private val noPicture = User(deviceId = "bob", name = "Bob Bob")
    private val blankPicture = User(deviceId = "barney", name = "Barney Cole", profileImageUrl = "  ")
    private val pineRidge = Campsite(id = "pine", name = "Pine Ridge", imageUrl = "https://example.com/pine.png")
    private val noCampsitePicture = Campsite(id = "lake", name = "Lakeside")

    @Test
    fun profilePictureNamesTheUser() {
        assertEquals(
            listOf(UploadedImage("https://example.com/alex.png", UploadedImage.Kind.PROFILE, "alex", "Alex John")),
            UploadedImage.from(listOf(alex), emptyList()),
        )
    }

    @Test
    fun campsitePictureNamesTheCampsite() {
        assertEquals(
            listOf(UploadedImage("https://example.com/pine.png", UploadedImage.Kind.CAMPSITE, "pine", "Pine Ridge")),
            UploadedImage.from(emptyList(), listOf(pineRidge)),
        )
    }

    @Test
    fun noPictureOrBlankLinkIsLeftOut() {
        assertTrue(UploadedImage.from(listOf(noPicture, blankPicture), listOf(noCampsitePicture)).isEmpty())
    }

    @Test
    fun profilePicturesComeBeforeCampsitePictures() {
        val images = UploadedImage.from(listOf(noPicture, alex), listOf(noCampsitePicture, pineRidge))
        assertEquals(listOf(UploadedImage.Kind.PROFILE, UploadedImage.Kind.CAMPSITE), images.map { it.kind })
        assertEquals(listOf("alex", "pine"), images.map { it.ownerId })
    }

    @Test
    fun nothingToBrowseWhenThereAreNoUsersOrCampsites() {
        assertTrue(UploadedImage.from(emptyList(), emptyList()).isEmpty())
    }
}
