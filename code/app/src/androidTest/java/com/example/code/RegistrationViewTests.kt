package com.example.code

import Model
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.code.views.RegistrationView
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * tests that reading the terms on the register screen doesnt clear what was typed
 * nothing is registered so no profile is saved
 */
@RunWith(AndroidJUnit4::class)
// made with [9.h]
class RegistrationViewTests {
    @get:Rule
    val compose = createComposeRule()

    private fun fillInAndReadTerms() {
        compose.setContent { RegistrationView(Model()).ShowScreen(rememberNavController()) }
        compose.onNodeWithText("Enter your full name").performTextInput("Alex John")
        compose.onNodeWithText("Enter your email").performTextInput("alex@example.com")
        compose.onNodeWithText("Enter your phone number").performTextInput("7805551234")
        compose.onNodeWithText("View Terms and Conditions").performClick()
    }

    private fun assertFieldsKept() {
        compose.onNodeWithText("Enter your full name").assertTextContains("Alex John")
        compose.onNodeWithText("Enter your email").assertTextContains("alex@example.com")
        compose.onNodeWithText("Enter your phone number").assertTextContains("7805551234")
    }

    @Test
    fun acceptingTheTermsKeepsWhatWasTyped() {
        fillInAndReadTerms()
        compose.onNodeWithTag("AcceptButton").performClick()
        assertFieldsKept()
    }

    @Test
    fun decliningTheTermsKeepsWhatWasTyped() {
        fillInAndReadTerms()
        compose.onNodeWithTag("DeclineButton").performClick()
        assertFieldsKept()
    }
}
