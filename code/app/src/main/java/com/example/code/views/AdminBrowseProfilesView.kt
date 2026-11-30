package com.example.code.views

import Model
import Tab
import View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.NavController
import com.example.code.controllers.ProfileDetailsController
import com.example.code.model.Role
import com.example.code.model.User

class AdminBrowseProfilesView (model : Model) : View(){
    val controller = ProfileDetailsController(model)

    var ownerProfiles : List<User> = emptyList()
    var entrantProfiles : List<User> = emptyList()

    override fun update(model: Model) {

        model.getAllUsers(Role.OWNER) {
            ownerProfiles = it
        }
        model.getAllUsers(Role.ENTRANT) {
            entrantProfiles = it
        }
    }

    @Composable
    fun ShowScreen(navController: NavController) {
        var state by remember { mutableStateOf("Campers") }
        val tabs = mutableListOf<Tab>(
            Tab(name = "Current", color = entrantFooterBackgroundColor, option = {state="Current"}),
            Tab(name = "Owners", color = secondaryGreenColor, option = {state="Previous"}),
        )
    }
}