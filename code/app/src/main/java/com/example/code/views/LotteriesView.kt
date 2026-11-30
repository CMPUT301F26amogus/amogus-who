package com.example.code.views

import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import Model
import Tab
import View
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.code.controllers.EntrantLotteriesController
import com.example.code.model.Campsite
import com.example.code.model.EntryStatus
import com.example.code.model.Lottery
import com.example.code.model.LotteryStatus
import com.example.code.model.Reservation
import com.example.code.ui.theme.CodeTheme

class LotteriesView(M: Model): View() {
    // state so the screen redraws when the data loads
    val currentLotteries = mutableStateListOf<Lottery>()
    // a lottery only stores campsite ids, so the campsites are kept here by id
    val campsites = mutableStateMapOf<String, Campsite>()
    // where this user is in each lottery by lottery id so winners get reserve and decline (US 01.04.01)
    // see [19] in Citation.md
    val myStatus = mutableStateMapOf<String, EntryStatus>()
    val myStatusPrevious = mutableStateMapOf<String, EntryStatus>()
    var previousLotteries = mutableStateListOf<Lottery>()

    /** update
     * gets the lotteries this user joined and the campsites in them (UML: views only call model get-functions here)
     *
     * @param model the model, passed in when it notifies its views
     */
    override fun update(model: Model) {
        model.getLotteriesIn( EntryStatus.NOT_SELECTED, EntryStatus.DECLINED, EntryStatus.RESERVED) { lotteries ->
            previousLotteries.clear()
            previousLotteries.addAll(lotteries)
            myStatusPrevious.clear()
            for (lottery in lotteries) {
                lottery.entryFor(model.currentDeviceId)?.let { myStatusPrevious[lottery.id] = it.status }
                for (campsiteId in lottery.campsiteIds) {
                    model.getCampsite(campsiteId) { campsite ->
                        campsite?.let {
                            campsites[campsiteId] = campsite
                        }
                    }
                }
            }
        }
        // current = lotteries the user is still waiting on or won and hasnt answered yet
        model.getLotteriesIn(EntryStatus.WAITING, EntryStatus.SELECTED) { lotteries ->
            currentLotteries.clear()
            currentLotteries.addAll(lotteries)
            myStatus.clear()
            for (lottery in lotteries) {
                lottery.entryFor(model.currentDeviceId)?.let { myStatus[lottery.id] = it.status }
                for (campsiteId in lottery.campsiteIds) {
                    model.getCampsite(campsiteId) { campsite ->
                        if (campsite != null) {
                            campsites[campsiteId] = campsite
                        }
                    }
                }
            }
        }
    }
    val controller = EntrantLotteriesController(M)
    val bgColor = secondaryGreenColor
    val headerbgColor = entrantHeaderBackgroundColor
    val headerTextColor = entrantHeaderTextColor
    val footerTextColor = entrantFooterTextColor
    val footerbgColor = entrantFooterBackgroundColor
    val footerButtonColor = entrantFooterButtonColor
    @Composable
    public fun ShowScreen(navController: NavController) {
        var state by remember {mutableStateOf("Current")}
        // the won lottery waiting on the are you sure popup before its declined (US 01.04.03)
        // the decline popup is from [19] in Citation.md
        var toDecline by remember { mutableStateOf<Lottery?>(null) }
        val context = LocalContext.current
        val tabs = mutableListOf<Tab>(
            Tab(name = "Current", color = entrantFooterBackgroundColor, option = {state="Current"}),
            Tab(name = "Previous", color = secondaryGreenColor, option = {state="Previous"}),
        )
        var message by remember { mutableStateOf("") }
        Column() {
            Row() {
                Header(
                    headerText = "Lotteries",
                    backgroundColor = headerbgColor,
                    textColor = headerTextColor,
                )
            }
            Row(modifier = Modifier.height(50.dp)){
                TabManager(tabs, state, backgroundColor = headerbgColor)
            }
            if (state=="Current") {
                Row(modifier = Modifier
                    .weight(1f)
                    .background(entrantFooterBackgroundColor)
                ) {
                    Text(
                        text = message,
                        fontSize = 12.sp,
                        color = primaryGreenTextColor
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 40.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        itemsIndexed(currentLotteries) { index, lottery ->
                            var won: Boolean
                            var stateText: String
                            if (myStatus[lottery.id] == EntryStatus.SELECTED) {
                                won = true
                                stateText = "Winner !"
                            } else {
                                won = false
                                stateText = "Pending ..."
                            }

                            LotteryReservationCard(
                                title = lottery.name,
                                status = stateText,
                                statusText = "Confirm",
                                onDetail = {
                                    controller.onDetail(
                                        lottery.id,
                                        navController
                                    )
                                },
                                onAction = if (won) {
                                    { controller.onConfirm(lottery.id, navController) }
                                } else {
                                    {}
                                },
                                onCancel = {
                                    if (!won) {
                                        controller.cancelLottery(lottery) {
                                            message = it
                                        }
                                    } else {
                                        controller.declineLotteryWin(lottery) {
                                            message = it
                                        }
                                    }

                                },
                                showAction = won,
                                showCancel = true,
                                colourPrimary = if (won) {entrantFooterButtonColor} else {cardPrimary},
                                colourSecondary = cardAccent,
                                colourTitleText = primaryTextColor,
                                colourActionText = secondaryPurple,
                                tag = "LotteryCard"
                            ).Draw()
                        }
                    }
                }
            }else{
                Row(modifier = Modifier
                    .weight(1f)
                    .background(secondaryGreenColor)) {
                    Text(
                        text = message,
                        fontSize = 12.sp,
                        color = primaryGreenTextColor
                    )
                    LazyColumn(
                        modifier = Modifier.fillMaxSize()
                            .padding(top = 40.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        itemsIndexed(previousLotteries) { index, lottery ->
                            var won: Boolean
                            var stateText: String
                            if (myStatusPrevious[lottery.id] == EntryStatus.NOT_SELECTED) {
                                won = false
                                stateText = "Loss"
                            } else if (myStatusPrevious[lottery.id] == EntryStatus.DECLINED){
                                won = false
                                stateText = "Canceled"
                            }else{
                                won = true
                                stateText = "Accepted"
                            }

                            LotteryReservationCard(
                                title = lottery.name,
                                status = stateText,
                                statusText = "",
                                onDetail = {
                                    controller.onDetail(
                                        lottery.id,
                                        navController
                                    )
                                },
                                onAction = {},
                                onCancel = {},
                                showAction = false,
                                showCancel = false,
                                colourPrimary = if (won) {entrantFooterButtonColor} else {cardPrimary},
                                colourSecondary = cardAccent,
                                colourTitleText = primaryTextColor,
                                colourActionText = secondaryPurple,
                                tag = "LotteryCard"
                            ).Draw()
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

        // makes sure they meant it since a declined win cant be undone (US 01.04.03)
        toDecline?.let { lottery ->
            AlertDialog(
                onDismissRequest = { toDecline = null },
                modifier = Modifier.testTag("declineLotteryDialog"),
                title = { Text("Decline this lottery?") },
                text = { Text("You won't be able to reserve a campsite from this lottery anymore.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            toDecline = null
                            controller.declineLotteryWin(lottery) { message ->
                                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.testTag("confirmDeclineLottery"),
                    ) { Text("Decline") }
                },
                dismissButton = {
                    TextButton(onClick = { toDecline = null }) { Text("Keep it") }
                },
            )
        }
    }  // Show Screen
}


@Preview(showBackground = true)
@Composable
fun LotteriesViewPreview() {
    val mp = LotteriesView(Model())
    mp.currentLotteries.clear()
    mp.currentLotteries.add(
        Lottery(
            name = "Test Lottery",
            id = "01",
        )
    )
    mp.previousLotteries.add(
        Lottery(
            name = "Test Lottery 2",
            id = "02"
        )
    )

    mp.myStatus["01"] = EntryStatus.SELECTED
    mp.myStatusPrevious["02"] = EntryStatus.NOT_SELECTED
    CodeTheme {
        (
            mp.ShowScreen(rememberNavController())
        )
    }
}