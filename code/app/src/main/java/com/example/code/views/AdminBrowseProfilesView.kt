package com.example.code.views

import Model
import Tab
import View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.code.controllers.ProfileDetailsController
import com.example.code.model.Campsite
import com.example.code.model.Role
import com.example.code.model.User
import com.google.apps.card.v1.Columns

class AdminBrowseProfilesView (model : Model) : View(){

    var headerBackgroundColor = entrantHeaderBackgroundColor
    var headerTextColor = entrantHeaderTextColor
    var bodyBackgroundColor = secondaryGreenColor
    var footerTextColor = entrantFooterTextColor
    var footerBackgroundColor = entrantFooterBackgroundColor
    var footerButtonColor = entrantFooterButtonColor
//    var headerText = ""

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
            Tab(name = "Campers", color = entrantFooterBackgroundColor, option = {state="Campers"}),
            Tab(name = "Owners", color = secondaryGreenColor, option = {state="Owners"}),
        )

        var showList by remember {mutableStateOf(true)}
        var profileToDisplay = User()
        var message by remember {mutableStateOf("")}

        Column (
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(),
        ) {
            Row() {
                Header(
                    headerText = if (showList){""} else {"Profile"},
                    backgroundColor = headerBackgroundColor,
                    textColor = headerTextColor,
                )
            }
            Row(
                modifier = Modifier
                    .weight(1f)
            ) {
                if (showList) {
                    ListContents(
                        tabs = tabs,
                        state = state,
                        onDetails = { user: User ->
                            profileToDisplay = user
                            showList = false
                        },
                        onRemove = { user: User->
                            controller.deleteProfile(
                                user = user,
                                onResult = { result ->
                                    message = result
                                }
                            )
                        }
                    )
                }
                else {
                    ProfileContents(
                        user = profileToDisplay,
                        onRemoveUser = {
                            controller.deleteProfile(
                                user = profileToDisplay,
                                onResult = { result ->
                                    message = result
                                    showList = true
                                }
                            )
                        },
                        onRemovePfp = {
                            controller.removeProfilePicture(
                                user = profileToDisplay,
                                onResult = { result ->
                                    message = result
                                }
                            )
                        },
                        onViewMessages = {
                            controller.viewMessageLogs(
                                user = profileToDisplay,
                                navController = navController
                            )
                        },
                        onCampsiteDetail = { campsite: Campsite ->
                            controller.viewCampsite(
                                campsite = campsite,
                                navController = navController
                            )
                        }
                    )
                }
            }
        }
    }

    @Composable
    fun ListContents(
        tabs: List<Tab>,
        state: String,
        onDetails: (user:User) -> Unit,
        onRemove: (user: User) -> Unit
    ) {
        Row(modifier = Modifier.height(50.dp)){
            TabManager(tabs, state, backgroundColor = headerBackgroundColor)
        }
        LazyColumn(
            modifier = Modifier
                .background( color = if (state == "Campers") {bodyBackgroundColor} else {secondaryGreenColor})
        ) {
            items( if (state == "Campers") {entrantProfiles} else {ownerProfiles}) { profile ->
                ProfileCard(
                    name = profile.name,
                    email = profile.email?:"",
                    phoneNumber = profile.phone?:"",
                    profilePic = {
                    //TODO()): ADD PHOTOS
                    },
                    tag = "ProfileCard",
                    onRemove = {onRemove(profile)},
                    onDetails = {onDetails(profile)},
                    showButtons = true
                ).Draw()
            }
        }
    }

    @Composable
    fun ProfileContents(
        user: User,
        onRemoveUser: () -> Unit,
        onRemovePfp: () -> Unit,
        onViewMessages: () -> Unit,
        onCampsiteDetail: (campsite: Campsite) -> Unit
    ) {

    }

}