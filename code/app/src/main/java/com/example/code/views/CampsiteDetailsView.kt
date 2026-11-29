package com.example.code.views

import Model
import View
import androidx.compose.foundation.background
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.example.code.ui.theme.CodeTheme
import com.example.code.model.Campsite
import com.example.code.model.Lottery

class CampsiteDetailsView(M:Model): View() {
    var campsiteToView: Campsite? = null
    // the campsite only stores its lotteryId, so the lottery is loaded in update()
    // state so the screen redraws when it loads
    var lottery by mutableStateOf<Lottery?>(null)
    var lotteryList : List<Lottery> = emptyList<Lottery>()
    val controller = CampsiteDetailsController(M)
    var ownerName = "Owner Name"
    var myDeviceId = ""
    var lotteryImIn = ""

    /** update
     * gets the campsite to show and its lottery (UML: views only call model get-functions here)
     *
     * @param model the model, passed in when it notifies its views
     */
    override fun update(model: Model) {
        model.getUserObj { myDeviceId = it?.deviceId ?: ""}
        campsiteToView = model.tempCampsite
        val campsite = campsiteToView
        if (campsiteToView != null) {
            model.getUserObj(
                deviceId = campsiteToView!!.ownerId
            ) { result ->
                ownerName =
                    result?.name ?: "Owner Name"
            }

            // TODO: Retrieve list of lotteries from campsite, on success update lotteryList
        }
        if (campsite == null || campsite.lotteryId.isBlank()) {  // TODO: temporary
            lottery = null
            lotteryList = emptyList()
        } else {
            model.getLotteryById(campsite.lotteryId) { lottery = it }
            if (lottery != null) { lotteryList = List (1, { lottery as Lottery }) }
        }

        lotteryImIn = lotteryList.find { lot ->
            lot.waitlist.find{ wait ->
                wait.deviceId == myDeviceId
            } != null
        }?.id ?: ""

        // TODO: filter lotteryList at this step to remove lotteries whose registration dates are out of bounds
    }

    @Composable
    public fun ShowScreen(navController: NavController) {
        val bgColor = secondaryGreenColor
        val headerbgColor = entrantHeaderBackgroundColor
        val headerTextColor = entrantHeaderTextColor
        val footerTextColor = entrantFooterTextColor
        val footerbgColor = entrantFooterBackgroundColor
        val footerButtonColor = entrantFooterButtonColor
        var inLottery by remember { mutableStateOf(false) }
        var selectedLottery by remember { mutableStateOf(lotteryImIn) }
        var lotteryMessage by remember { mutableStateOf<String?>(null) }
        Column() {
            Row() {
                Header(
                    headerText = campsiteToView!!.name,
                    subheaderText = campsiteToView!!.location,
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
                                        onPress = { controller.onReviews(campID = (campsiteToView?.name ?: "0"), navController)},
                                        fillColour = primaryPurple,
                                        textColor = secondaryPurple,
                                        label = if (campsiteToView != null && campsiteToView!!.averageRating != null)
                                        {campsiteToView!!.ratingText}
                                        else {"0.0"},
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
                                Text(text = "Max Occupancy: ${campsiteToView!!.maxOccupancy}", fontSize = 15.sp, color = textColor)
                            }
                            Row(modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .background(light)) {
                                Text(text = "Address: ${campsiteToView!!.location}", fontSize = 15.sp, color = textColor)
                            }
                        }
                        Column(Modifier
                            .size(200.dp)
                            .background(light)
                        ) {
                            //map widget
                            Spacer(modifier = Modifier.fillMaxHeight())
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
                                Text(text = "Tags:", fontSize = 15.sp, color = textColor)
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
                                Text(text = "TOS: ${campsiteToView!!.rulesAndPolicy}", fontSize = 15.sp, color = textColor)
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
                                Text(text = "Details: ${campsiteToView!!.description}", fontSize = 15.sp, color = textColor)
                            }
                        }

                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(bgColor)
                    ) {
                        if (lotteryList.isNotEmpty()){

                            LotterySelect(
                                allLotteries = lotteryList,
                                selectedLottery = selectedLottery,
                                onChange = {
                                    selectedLottery = it
                                }
                            )

                            val lotteryToJoin = lotteryList.find { it.id == selectedLottery }

                            inLottery = lotteryToJoin?.waitlist?.find { it.deviceId == myDeviceId } != null

                            if (!inLottery && selectedLottery != ""){
                                // joining the lottery puts the entrant on its waitlist (US 01.02.01)
                                ElevatedButton(
                                    // no lottery loaded = empty Lottery(), the controller says "no lottery yet"
                                    onClick = {
                                        controller.joinLottery(lottery ?: Lottery()) { lotteryMessage = it }
                                        inLottery = !inLottery
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = light),
                                    modifier = Modifier
                                        .width(140.dp)
                                        .testTag("joinLotteryButton"),
                                ) {
                                    Text(text = "Join Lottery", color = Color(0xff40139a))
                                }
                            } else if (inLottery && selectedLottery != ""){
                                // leaving takes the entrant off the waitlist (US 01.02.02)
                                ElevatedButton(
                                    onClick = {
                                        controller.leaveLottery(lottery ?: Lottery()) { lotteryMessage = it }
                                        inLottery = !inLottery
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
    v.campsiteToView = Campsite(name = "Sample Campsite", location = "Edmonton, AB")
    CodeTheme {
        (
            v.ShowScreen(rememberNavController())
        )
    }
}