package com.example.code.controllers

import Model
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Tests the check ProfileSettingsController does before uploading a profile
 * picture (US 01.08.02). Uploading goes to Firebase Storage, so it's tested in
 * the app and in the emulator tests.
 */
class ProfileSettingsControllerTest {
    private val controller = ProfileSettingsController(Model())

    @Test
    fun backingOutOfThePickerUploadsNothing() {
        var message: String? = null
        controller.onChangePicture(null) { message = it }
        assertEquals("No picture picked", message)
    }
}
