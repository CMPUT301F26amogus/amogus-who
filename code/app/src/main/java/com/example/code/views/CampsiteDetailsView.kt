package com.example.code.views

import Model
import View
import androidx.compose.foundation.background
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.example.code.controllers.CampsiteDetailsController
import com.example.code.controllers.MapController
import com.example.code.ui.theme.CodeTheme
import com.example.code.model.Campsite
import com.example.code.model.Lottery

class CampsiteDetailsView(M:Model): View() {
    // everything the screen shows is state so it redraws when update or a load changes it
    // never equal so opening a campsite again after editing it shows the new photo and details, see [32.a] in Citation.md
    // campsites count as equal when their ids match so it wouldnt redraw otherwise
    var campsiteToView by mutableStateOf<Campsite?>(null, neverEqualPolicy())
    // the campsite's lotteries that can be joined, plus any the user is waiting in (see lotteriesToShow)
    var lotteryList by mutableStateOf<List<Lottery>>(emptyList())
    val controller = CampsiteDetailsController(M)
    private val mapController = MapController(M) // see [33.a] in Citation.md
    var ownerName by mutableStateOf(DEFAULT_OWNER_NAME)
    var myDeviceId by mutableStateOf("")
    var lotteryImIn by mutableStateOf("")

    /** update
     * gets the campsite to show, its owner's name and its lotteries (UML: views only call model get-functions here)
     *
     * the owner and lotteries load in the background, so everything that needs them happens in their callbacks
     *
     * @param model the model, passed in when it notifies its views
     */
    override fun update(model: Model) { // modified by [8.h]
        // the model already knows who is signed in, no need to load the profile for it
        myDeviceId = model.currentDeviceId
        val campsite = model.tempCampsite

        // a different campsite, so the last one's owner and lotteries shouldnt show while the new ones load
        if (campsite?.id != campsiteToView?.id) {
            ownerName = DEFAULT_OWNER_NAME
            lotteryList = emptyList()
            lotteryImIn = ""
        }
        campsiteToView = campsite
        if (campsite == null) return

        // a load that answers after the user moved to another campsite is thrown away
        fun stillShowing() = model.tempCampsite?.id == campsite.id

        model.getUserObj(deviceId = campsite.ownerId) { owner ->
            if (stillShowing()) ownerName = owner?.name?.ifBlank { null } ?: DEFAULT_OWNER_NAME
        }

        model.getLotteriesForCampsite(campsite.id) { lotteries ->
            if (!stillShowing()) return@getLotteriesForCampsite
            val shown = controller.lotteriesToShow(lotteries, myDeviceId)
            lotteryList = shown
            lotteryImIn = controller.lotteryImIn(shown, myDeviceId)
        }
    }

    companion object {
        const val DEFAULT_OWNER_NAME = "Owner Name"
    }

    @Composable
    public fun ShowScreen(navController: NavController) {
        val bgColor = secondaryGreenColor
        val headerbgColor = entrantHeaderBackgroundColor
        val headerTextColor = entrantHeaderTextColor
        val footerTextColor = entrantFooterTextColor
        val footerbgColor = entrantFooterBackgroundColor
        val footerButtonColor = entrantFooterButtonColor
        // nothing picked, eg the campsite was deleted, so say so instead of crashing
        val campsite = campsiteToView
        if (campsite == null) {
            Column {
                Header(
                    headerText = "Campsite not found",
                    backgroundColor = headerbgColor,
                    textColor = headerTextColor,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(bgColor)
                )
                Footer(
                    navController = navController,
                    textColor = footerTextColor,
                    backgroundColor = footerbgColor,
                    buttonColor = footerButtonColor,
                )
            }
            return
        }

        // start a new campsite with nothing picked and no old message
        var selectedLottery by remember(campsite.id) { mutableStateOf(lotteryImIn) }
        var lotteryMessage by remember(campsite.id) { mutableStateOf<String?>(null) }
        // once the lotteries load, or after joining, pick the one the user is on
        LaunchedEffect(campsite.id, lotteryImIn) {
            if (lotteryImIn.isNotBlank()) selectedLottery = lotteryImIn
        }
        Column() {
            Row() {
                Header(
                    headerText = campsite.name,
                    subheaderText = campsite.location,
                    backgroundColor = headerbgColor,
                    textColor = headerTextColor,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(65.dp)
                    .background(light)
            ) {
                Text(text = "Owner:", fontSize = 20.sp, color = gray)
                Spacer(Modifier.width(15.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .height(100.dp)){
                        Spacer(Modifier.height(25.dp))
                        Text(text = ownerName, fontSize = 30.sp, color = dark)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(bgColor)
                    .verticalScroll(rememberScrollState()),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth()
                        .padding(vertical = 16.dp, horizontal = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // see [32.a] in Citation.md
                    // the campsites photo across the top when it has one (US 02.01.02)
                    campsite.imageUrl?.takeIf { it.isNotBlank() }?.let { url ->
                        CampsitePhoto(
                            photo = url,
                            name = campsite.name,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .testTag("campsiteDetailsPhoto"),
                        )
                    }
                    //main screen here
                    Row(modifier = Modifier
                        .height(180.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .background(bgColor),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            //ratings widget
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(light)
                            ) {
                                Row(modifier = Modifier.padding(5.dp)) {
                                    Column {
                                        Text(
                                            text = "Rating: ",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = primaryGreenColor,
                                        )
                                        Text(
                                            text = "Reviews >",
                                            fontSize = 10.sp,
                                            )
                                    }
                                    IconButton(
                                        onPress = { controller.onReviews(campID = campsite.id, navController)},
                                        fillColour = primaryPurple,
                                        textColor = secondaryPurple,
                                        label = if (campsite.averageRating != null) campsite.ratingText else "0.0",
                                        icon = {
                                            Icon(
                                                imageVector = Icons.Filled.Star,
                                                contentDescription = "star",
                                                tint = secondaryPurple
                                            )
                                        },
                                        tag = "Rating"
                                    ).Draw()
                                }
                            }
                            Row(modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .background(light)) {
                                Text(text = "Max Occupancy: ${campsite.maxOccupancy}", fontSize = 15.sp, color = textColor)
                            }
                            Row(modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .background(light)) {
                                Text(text = "Address: ${campsite.location}", fontSize = 15.sp, color = textColor)
                            }
                        }
                        // see [33.a] in Citation.md
                        // a small map of where the campsite is, View on map opens the whole map looking at it
                        Box(Modifier
                            .size(200.dp)
                            .background(light)
                        ) {
                            val spot = runCatching { campsite.mapLocation() }.getOrNull()
                            if (spot != null) {
                                OsmMap(
                                    pins = listOf(MapPin(campsite.id, spot, campsite.location)),
                                    center = spot,
                                    zoom = MapController.CLOSE_ZOOM,
                                    modifier = Modifier.fillMaxSize().testTag("campsiteMiniMap"),
                                )
                                TextButton(
                                    onClick = { mapController.viewOnMap(campsite, navController) },
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(4.dp)
                                        .background(light, RoundedCornerShape(8.dp))
                                        .testTag("viewOnMap"),
                                ) {
                                    Text("View on map", color = Color(0xFF6750A4), fontSize = 12.sp)
                                }
                            } else {
                                Text(
                                    text = "No map location yet",
                                    fontSize = 13.sp,
                                    color = textColor,
                                    modifier = Modifier.align(Alignment.Center).testTag("noMiniMap"),
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                    ){
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .background(bgColor)
                        ) {
                            Row(
                                modifier = Modifier
                                    .width(400.dp)
                                    .height(70.dp)
                                    .background(light)) {
                                Text(text = "", fontSize = 13.sp)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                    ){
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(bgColor)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(70.dp)
                                    .background(light)
                            ) {
                                // the campsites tags, or None if the owner hasnt added any [13.h]
                                Text(
                                    text = "Tags: ${campsite.tags.joinToString(", ").ifBlank { "None" }}",
                                    fontSize = 15.sp,
                                    color = textColor,
                                    modifier = Modifier.testTag("campsiteDetailsTags"),
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                    ){
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(bgColor)
                        ) {
                            Row(
                                modifier = Modifier
                                    .width(400.dp)
                                    .height(65.dp)
                                    .background(light)
                            ) {
                                Text(text = "TOS: ${campsite.rulesAndPolicy}", fontSize = 15.sp, color = textColor)
                            }
                        }
                    }
                    Row(modifier = Modifier){
                        Column(Modifier
                            .width(250.dp)
                            .background(bgColor)
                        ) {
                            Row(
                                modifier = Modifier
                                    .width(250.dp)
                                    .height(65.dp)
                                    .background(light)
                            ) {
                                Text(text = "Details: ${campsite.description}", fontSize = 15.sp, color = textColor)
                            }
                        }

                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(bgColor)
                    ) {
                        if (lotteryList.isEmpty()) {
                            Text(
                                text = "No lotteries are open for this campsite right now",
                                fontSize = 13.sp,
                                color = textColor,
                                modifier = Modifier.testTag("noLotteries"),
                            )
                        } else {

                            LotterySelect(
                                allLotteries = lotteryList,
                                selectedLottery = selectedLottery,
                                onChange = {
                                    selectedLottery = it
                                }
                            )

                            // the picked lottery, null if nothing is picked or it isnt listed anymore
                            val lotteryToJoin = lotteryList.find { it.id == selectedLottery }

                            // worked out from the loaded waitlist, joining or leaving reloads it through update
                            val inLottery = lotteryToJoin?.entryFor(myDeviceId) != null

                            if (lotteryToJoin != null && !inLottery){
                                // joining the lottery puts the entrant on its waitlist (US 01.02.01)
                                ElevatedButton(
                                    onClick = {
                                        controller.joinLottery(lotteryToJoin) { lotteryMessage = it }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = light),
                                    modifier = Modifier
                                        .width(140.dp)
                                        .testTag("joinLotteryButton"),
                                ) {
                                    Text(text = "Join Lottery", color = Color(0xff40139a))
                                }
                            } else if (lotteryToJoin != null){
                                // leaving takes the entrant off the waitlist (US 01.02.02)
                                ElevatedButton(
                                    onClick = {
                                        controller.leaveLottery(lotteryToJoin) { lotteryMessage = it }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = light),
                                    modifier = Modifier
                                        .width(140.dp)
                                        .testTag("leaveLotteryButton"),
                                ) {
                                    Text(text = "Leave Lottery", color = Color(0xff2a2828))
                                }
                            }
                            // result of the last join or leave, e.g. "You joined the lottery"
                            lotteryMessage?.let {
                                Text(
                                    text = it,
                                    fontSize = 13.sp,
                                    color = textColor,
                                    modifier = Modifier.testTag("lotteryMessage"),
                                )
                            }
                        }

                    }

                }
            }
            Row() {
                Footer(
                    navController = navController,
                    textColor = footerTextColor,
                    backgroundColor = footerbgColor,
                    buttonColor = footerButtonColor,
                )
            }
        }
    }

    @Composable
    fun LotterySelect(
        allLotteries: List<Lottery>,
        selectedLottery: String,
        onChange: (String) -> Unit
    ) {
        var expanded by remember {mutableStateOf(false)}
        val fieldColor = tertiaryPurple
        val dividerColor = primaryTextColor
        val visibleLotteries = if (expanded) {
            allLotteries
        } else {
            allLotteries.filter { it.id == selectedLottery }
        }

        Column (
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(fieldColor)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) {expanded = !expanded}
                    .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp)
                    .testTag(("onSelectLotteries")),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text (
                    text = if (selectedLottery.equals("") || selectedLottery.equals(null)){
                        "Select Lottery*"
                    } else {
                        "Selected Lottery"
                    },
                    modifier = Modifier.weight(1f),
                    color = primaryTextColor
                )
                Icon (
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = if (expanded) {
                        "Collapse lottery options"
                    } else {
                        "expand lottery options"
                    },
                    modifier = Modifier.weight(1f),
                    tint = primaryTextColor
                )
            }

            if (visibleLotteries.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    visibleLotteries.forEach { lottery ->
                        val isSelected = selectedLottery == lottery?.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Checkbox) {
                                    if (isSelected) {
                                        onChange("")
                                    }
                                    else {
                                        onChange(lottery?.id?: "")
                                    }
                                }
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = lottery?.name?: "",
                                    color = primaryTextColor
                                )
                                Text(
                                    text = "Draw Date: ${lottery?.registrationEnd} \n Booking Start: ${lottery?.bookingStart} | Booking End: ${lottery?.bookingEnd}",
                                    fontSize = 12.sp
                                )
                            }
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = {
                                    if (isSelected) {
                                        onChange("")
                                    } else {
                                        onChange(lottery?.id?: "")
                                    }
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = primaryTextColor,
                                    uncheckedColor = secondaryPurple,
                                    checkmarkColor = fieldColor
                                )
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(dividerColor)
                        )
                    }
                }
            }
        }
    }
}



@Preview(showBackground = true)
@Composable
fun CampsiteDetailsPreview() {
    val v = CampsiteDetailsView(Model())
    // the preview has no real campsite selected, so give it a sample one
    v.campsiteToView = Campsite(name = "Sample Campsite", location = "Edmonton, AB", tags = listOf("lake", "pets"))
    CodeTheme {
        (
            v.ShowScreen(rememberNavController())
        )
    }
}