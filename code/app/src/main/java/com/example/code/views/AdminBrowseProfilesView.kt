package com.example.code.views

import Model
import Tab
import View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.example.code.controllers.ProfileDetailsController
import com.example.code.model.Campsite
import com.example.code.model.Role
import com.example.code.model.User
import com.example.code.ui.theme.CodeTheme
import com.google.apps.card.v1.Columns

class AdminBrowseProfilesView (model : Model) : View(){

    var headerBackgroundColor = adminHeaderBackgroundColor
    var headerTextColor = adminHeaderTextColor
    var bodyBackgroundColor = secondaryGreenColor
    var footerTextColor = adminFooterTextColor
    var footerBackgroundColor = adminFooterBackgroundColor
    var footerButtonColor = adminFooterButtonColor
//    var headerText = ""

    val controller = ProfileDetailsController(model)

    var ownerProfiles = mutableStateListOf<User>()
    var entrantProfiles = mutableStateListOf<User>()


    override fun update(model: Model) {
        ownerProfiles.clear()
        entrantProfiles.clear()

        model.getAllUsers(Role.OWNER) {
            ownerProfiles.addAll(it)
        }
        model.getAllUsers(Role.ENTRANT) {
            entrantProfiles.addAll(it)
        }
    }

    @Composable
    fun ShowScreen(navController: NavController) {
        var state by remember { mutableStateOf("Campers") }
        val tabs = mutableListOf<Tab>(
            Tab(name = "Campers", color = entrantFooterBackgroundColor, option = {state="Campers"}),
            Tab(name = "Owners", color = secondaryGreenColor, option = {state="Owners"}),
        )
        /**whether the list of profiles is shown or a single one*/
        var showList by remember {mutableStateOf(true)}
        /**that single profile to display*/
        var profileToDisplay = User()
        /**message feedback about button presses*/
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
            Row() {
                Footer(  //  footer section
                    navController = navController,
                    textColor = footerTextColor,
                    backgroundColor = footerBackgroundColor,
                    buttonColor = footerButtonColor,
                )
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
        Column() {
            Row(modifier = Modifier.height(50.dp)){
                TabManager(tabs, state, backgroundColor = headerBackgroundColor)
            }
            Row(
                modifier = Modifier
                    .background( color = if (state == "Campers") {bodyBackgroundColor} else {secondaryGreenColor})
                    .fillMaxSize()
            ) {
                LazyColumn(
                    modifier = Modifier
                        .padding(top = 20.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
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
        Column(
            modifier = Modifier
                .background(color = ownerFooterBackgroundColor)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier
                    .background(color = cardAccent)
                    .padding(horizontal = 12.dp)
            ) {
                //  TODO: Draw profile picture
                Text(
                    text = user.name,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

}

@Preview(showBackground = true)
@Composable
fun AdminBrowseProfilesViewPreview() {
    val mp = AdminBrowseProfilesView(Model())
    for (i in 1..3) {
        mp.entrantProfiles.add(
            User(
                name = "Hubert $i",
                email = "String@B${i}an.ca",
                phone = "1231231234"
            )
        )
    }
    CodeTheme {
        (
                mp.ShowScreen(rememberNavController())
                )
    }
}