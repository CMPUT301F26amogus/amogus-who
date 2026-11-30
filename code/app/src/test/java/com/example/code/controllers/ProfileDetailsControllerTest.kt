package com.example.code.controllers

import Model
import com.example.code.model.Role
import com.example.code.model.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * tests the checks the admin's profile details screen does before going to firebase
 * deleting, removing pictures and navigating need firebase or a NavController so they're tested in the app
 */
class ProfileDetailsControllerTest {
    private val model = Model()
    private val controller = ProfileDetailsController(model)

    private val owner = User(deviceId = "owner-1", name = "Alex John", role = Role.OWNER)
    private val entrant = User(deviceId = "entrant-1", name = "Bob Bob", role = Role.ENTRANT)

    @Test
    fun removingAPictureThatIsntThereSaysSo() {
        var message: String? = null
        controller.removeProfilePicture(entrant) { message = it }
        assertEquals("Bob Bob has no profile picture", message)
    }

    @Test
    fun noPictureMessageHasANameEvenWithoutOne() {
        var message: String? = null
        controller.removeProfilePicture(User(deviceId = "x", role = Role.ENTRANT)) { message = it }
        assertEquals("This user has no profile picture", message)
    }

    @Test
    fun onlyOwnersHaveCampsitesToShow() {
        assertTrue(controller.isOwner(owner))
        assertFalse(controller.isOwner(entrant))
    }

    @Test
    fun anEntrantHasNoCampsitesWithoutAskingFirebase() {
        var campsites: List<*>? = null
        controller.loadCampsites(entrant) { campsites = it }
        assertEquals(emptyList<Any>(), campsites)
    }

    @Test
    fun messageLogsSearchOnlyAppliesOnce() {
        val logs = MessageLogsController(model)
        model.messageLogsSearch = "Alex John"
        assertEquals("Alex John", logs.startingSearch())
        // opening the logs again from the admin home starts blank
        assertEquals("", logs.startingSearch())
    }
}
