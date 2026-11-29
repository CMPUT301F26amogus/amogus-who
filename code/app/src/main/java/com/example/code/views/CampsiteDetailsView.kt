package com.example.code.views

import Model
import View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    val controller = CampsiteDetailsController(M)
    var ownerName = "Owner Name"

    /** update
     * gets the campsite to show and its lottery (UML: views only call model get-functions here)
     *
     * @param model the model, passed in when it notifies its views
     */
    override fun update(model: Model) {
        campsiteToView = model.tempCampsite
        val campsite = campsiteToView
        if (campsiteToView != null) {
            model.getUserObj(
                deviceId = campsiteToView!!.ownerId
            ) { result ->
                ownerName =
                    result?.name ?: "Owner Name"
            }
        }
        if (campsite == null || campsite.lotteryId.isBlank()) {
            lottery = null
        } else {
            model.getLotteryById(campsite.lotteryId) { lottery = it }
        }
    }

    @Composable
    public fun ShowScreen(navController: NavController) {
        val bgColor = secondaryGreenColor
        val headerbgColor = entrantHeaderBackgroundColor
        val headerTextColor = entrantHeaderTextColor
        val footerTextColor = entrantFooterTextColor
        val footerbgColor = entrantFooterBackgroundColor
        val footerButtonColor = entrantFooterButtonColor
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
                    .background(bgColor),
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
                                        onPress = { },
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
                    // tall enough for both lottery buttons plus the result message
                    Row(modifier = Modifier.height(130.dp)){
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
                        Spacer(modifier = Modifier.width(5.dp))
                        Column(
                            modifier = Modifier
                                .width(200.dp)
                                .background(bgColor)
                        ) {
                            // joining the lottery puts the entrant on its waitlist (US 01.02.01)
                            ElevatedButton(
                                // no lottery loaded = empty Lottery(), the controller says "no lottery yet"
                                onClick = { controller.joinLottery(lottery ?: Lottery()) { lotteryMessage = it } },
                                colors = ButtonDefaults.buttonColors(containerColor = light),
                                modifier = Modifier
                                    .width(140.dp)
                                    .testTag("joinLotteryButton"),
                            ) {
                                Text(text = "Join Lottery", color = Color(0xff40139a))
                            }
                            // leaving takes the entrant off the waitlist (US 01.02.02)
                            ElevatedButton(
                                onClick = { controller.leaveLottery(lottery ?: Lottery()) { lotteryMessage = it } },
                                colors = ButtonDefaults.buttonColors(containerColor = light),
                                modifier = Modifier
                                    .width(140.dp)
                                    .testTag("leaveLotteryButton"),
                            ) {
                                Text(text = "Leave Lottery", color = Color(0xff2a2828))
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