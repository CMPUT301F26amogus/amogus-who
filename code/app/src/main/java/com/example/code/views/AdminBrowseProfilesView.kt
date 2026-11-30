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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
        /**that single profile to display, (with default profile)*/
        var profileToDisplay = User(
            name = "Hubert 0",
            email = "String@B0an.ca",
            phone = "1231231234"
        )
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
                /**It's like this because I ran out of time and I thought it would be faster to make, instead of making two views - Adam*/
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
                        },
                        isOwner = (state == "Entrant"),
                        onBack = {showList = true}
                    )
                }
            }
            Text(
                text = message,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = primaryGreenTextColor
            )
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

    /**
     * displays a list of users
     *
     * @param tabs  tabs object for the TabManager
     * @param state state for the tab manager, either Entrant or Owner
     * @param onDetails action to perform in order to open the details page of a profile
     * @param onRemove  action to perform on delete button press*/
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
                    .background( color = if (state == "Campers") {entrantFooterBackgroundColor} else {secondaryGreenColor})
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

    /**
     * displays the profile details part
     *
     * @param user      the profile that is being displayed
     * @param isOwner   is the profile being displayed an owner?
     * @param onRemoveUser the action to be done when the delete user button is pressed
     * @param onRemovePfp  the action to be done when the delete profile button is pressed,
     * @param onViewMessages the action to be done in order to navigate to the messagese page for this user
     * @param onCampsiteDetail the action to be done in order to navigate to the details page for a selected campsite
     * @param onBack    action to return to browsing profiles*/
    @Composable
    fun ProfileContents(
        user: User,
        isOwner: Boolean = false,
        onRemoveUser: () -> Unit,
        onRemovePfp: () -> Unit,
        onViewMessages: () -> Unit,
        onCampsiteDetail: (campsite: Campsite) -> Unit,
        onBack: () -> Unit
    ) {
        Column(
            modifier = Modifier
                .background(color = ownerFooterBackgroundColor)
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            /**the box with the profile details*/
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(color = cardAccent, shape = RoundedCornerShape(8.dp))
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                //  TODO: Draw profile picture
                /**User Name*/
                Text(
                    text = user.name,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = primaryGreenTextColor
                )
                /**Email*/
                if (user.email != null){
                    Text(
                        text = user.email!!,
                        fontSize = 15.sp,
                        color = primaryTextColor
                    )
                }
                /**phone number*/
                if (user.phone != null){
                    Text(
                        text = user.phone!!,
                        fontSize = 15.sp,
                        color = primaryTextColor
                    )
                }
                Text (
                    text = if (isOwner) {"Owner"} else {"Entrant"},
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = primaryGreenTextColor,
                    modifier = Modifier
                        .background( color = cardPrimary, shape = CircleShape)
                        .padding(vertical = 2.dp, horizontal = 10.dp)
                )
                IconButton(
                    onPress = onRemovePfp,
                    fillColour = primaryPurple,
                    textColor = primaryTextColor,
                    label = "Remove Profile Picture",
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.Clear,
                            contentDescription = "Close"
                        )
                    },
                    tag = "RemoveProfilePictureButton"
                ).Draw()
            }
            if (isOwner) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                ) {

                    Row(
                        modifier = Modifier
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CAMPSITES OWNED",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryGreenTextColor,
                        )
                    }
                    // TODO: pull campsites belonging to this owner
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                    ) {
                        // TODO DISPLAY THE CAMPSITES PULLED
                        controller.loadCampsites(user) {
                            items(it) { campsite ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            color = primaryGreenTextColor,
                                            shape = RoundedCornerShape(8.dp)
                                        ),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp)
                                    ) {
                                        Text(
                                            text = campsite.name,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cardAccent,
                                        )
                                        Text(
                                            text = campsite.location,
                                            fontSize = 12.sp,
                                            color = cardAccent,
                                        )
                                    }

                                    IconButton(
                                        onPress = { onCampsiteDetail(campsite) },
                                        fillColour = primaryPurple,
                                        textColor = primaryTextColor,
                                        label = "Details",
                                        icon = {
                                            Icon(
                                                imageVector = Icons.Filled.KeyboardArrowRight,
                                                contentDescription = "RightArrow"
                                            )
                                        },
                                        tag = "DisplayUserCampsite"
                                    ).Draw()
                                }
                            }
                        }

                    }

                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text (
                    text = "MESSAGES",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = primaryGreenTextColor,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(color = cardAccent, shape = RoundedCornerShape(8.dp)),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Messages sent to ${if (isOwner) {"campers"} else {"owners"}}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = primaryGreenTextColor,
                    modifier = Modifier
                        .weight(1f)
                        .padding(10.dp)
                )
                IconButton(
                    onPress = onViewMessages,
                    fillColour = primaryPurple,
                    textColor = primaryTextColor,
                    label = "View",
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowRight,
                            contentDescription = "RightArrow"
                        )
                    },
                    tag = "DisplayUserMessagesButton"
                ).Draw()
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onPress = onBack,
                    fillColour = primaryPurple,
                    textColor = primaryTextColor,
                    label = "Back",
                    icon = {Icon(
                        imageVector = Icons.Filled.KeyboardArrowLeft,
                        contentDescription = "BackArrow"
                    )},
                    tag = "BackToProfileListsButton"
                ).Draw()
                DeleteButton(
                    onPress = onRemoveUser,
                    subject = "User",
                    tag = "DeleteUserButton"
                ).Draw()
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