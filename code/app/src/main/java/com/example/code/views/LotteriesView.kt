package com.example.code.views

import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import Model
import Tab
import View
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.code.controllers.EntrantLotteriesController
import com.example.code.model.Campsite
import com.example.code.model.EntryStatus
import com.example.code.model.Lottery
import com.example.code.ui.theme.CodeTheme

// the cards are restyled to match the reservations screen, see [39.a] in Citation.md
class LotteriesView(private val M: Model): View() {
    // state so the screen redraws when the data loads
    val currentLotteries = mutableStateListOf<Lottery>()
    // see [39.a] in Citation.md
    // lotteries that are over for this user, they reserved, declined or werent picked
    val previousLotteries = mutableStateListOf<Lottery>()
    // a lottery only stores campsite ids, so the campsites are kept here by id
    val campsites = mutableStateMapOf<String, Campsite>()
    // where this user is in each lottery by lottery id so winners get reserve and decline (US 01.04.01)
    // see [14.a] in Citation.md
    val myStatus = mutableStateMapOf<String, EntryStatus>()

    /** update
     * gets the lotteries this user joined and the campsites in them (UML: views only call model get-functions here)
     *
     * @param model the model, passed in when it notifies its views
     */
    override fun update(model: Model) {
        // current = lotteries the user is still waiting on or won and hasnt answered yet
        model.getLotteriesIn(EntryStatus.WAITING, EntryStatus.SELECTED) { lotteries ->
            keepStatusesAndCampsites(model, lotteries)
            currentLotteries.clear()
            currentLotteries.addAll(controller.currentOrder(lotteries, myStatus))
        }
        // see [39.a] in Citation.md
        // previous = lotteries that are over for them
        model.getLotteriesIn(EntryStatus.RESERVED, EntryStatus.DECLINED, EntryStatus.NOT_SELECTED) { lotteries ->
            keepStatusesAndCampsites(model, lotteries)
            previousLotteries.clear()
            previousLotteries.addAll(controller.previousOrder(lotteries))
        }
    }

    // keeps where the user is in each lottery and loads its campsites
    private fun keepStatusesAndCampsites(model: Model, lotteries: List<Lottery>) {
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

    val controller = EntrantLotteriesController(M)
    val bgColor = secondaryGreenColor
    val headerbgColor = entrantHeaderBackgroundColor
    val headerTextColor = entrantHeaderTextColor
    val footerTextColor = entrantFooterTextColor
    val footerbgColor = entrantFooterBackgroundColor
    val footerButtonColor = entrantFooterButtonColor

    // see [39.a] in Citation.md
    // the chip colours, dark green for a win, purple while waiting and grey once its over
    private val wonChip = primaryGreenTextColor
    private val waitingChip = primaryPurple
    private val overChip = Color(0xffe0e0e0)

    @Composable
    public fun ShowScreen(navController: NavController) {
        var state by remember {mutableStateOf("Current")}
        // the won lottery waiting on the are you sure popup before its declined (US 01.04.03)
        // the decline popup is from [14.a] in Citation.md
        var toDecline by remember { mutableStateOf<Lottery?>(null) }
        // see [39.a] in Citation.md
        // the lottery waiting on the are you sure popup before they leave its waitlist
        var toLeave by remember { mutableStateOf<Lottery?>(null) }
        val context = LocalContext.current

        // see [39.a] in Citation.md
        // loads when the screen opens so it isnt empty until something else changes
        LaunchedEffect(Unit) { update(M) }

        val tabs = mutableListOf<Tab>(
            Tab(name = "Current", color = entrantFooterBackgroundColor, option = {state="Current"}),
            Tab(name = "Previous", color = secondaryGreenColor, option = {state="Previous"}),
        )
        Column() {
            Row() {
                Header(
                    headerText = "Lotteries",
                    backgroundColor = headerbgColor,
                    textColor = headerTextColor,
                )
            }
            Row(
                modifier = Modifier
                    .height(50.dp)
                    .fillMaxWidth()
            ) {
                TabManager(tabs, state, backgroundColor = headerbgColor)
            }
            val current = state == "Current"
            val shown = if (current) currentLotteries else previousLotteries
            Row(modifier = Modifier.weight(1f).background(if (current) primaryGreenColor else secondaryGreenColor)) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag(if (current) "currentLotteries" else "previousLotteries"),
                    contentPadding = PaddingValues(vertical = 10.dp),
                ) {
                    if (shown.isEmpty()) {
                        item {
                            Text(
                                if (current) "You aren't in any lotteries right now. Find a campsite and join its lottery to get a chance to book it."
                                else "Lotteries you reserved, declined or weren't picked in will show here.",
                                fontSize = 15.sp,
                                color = primaryGreenTextColor,
                                modifier = Modifier.padding(24.dp).testTag("noLotteries"),
                            )
                        }
                    }
                    // a lottery with more than one campsite gets a card for each so a winner picks one (US 01.04.02)
                    items(shown.flatMap { lottery -> lottery.campsiteIds.map { lottery to it } }) { (lottery, campsiteId) ->
                        // campsites[campsiteId] is filled in update(), skip it until it loads
                        val campsite = campsites[campsiteId]
                        if (campsite != null) {
                            LotteryCard(
                                lottery = lottery,
                                campsite = campsite,
                                status = myStatus[lottery.id],
                                navController = navController,
                                onDecline = { toDecline = lottery },
                                onLeave = { toLeave = lottery },
                            )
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

        // see [39.a] in Citation.md
        // leaving gives up their spot so it asks first like cancelling a reservation does
        toLeave?.let { lottery ->
            AlertDialog(
                onDismissRequest = { toLeave = null },
                modifier = Modifier.testTag("leaveLotteryDialog"),
                title = { Text("Leave this lottery?") },
                text = { Text("You'll lose your spot on the waitlist for ${lottery.name.ifBlank { "this lottery" }}.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            toLeave = null
                            controller.cancelLottery(lottery) { message ->
                                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.testTag("confirmLeaveLottery"),
                    ) { Text("Leave") }
                },
                dismissButton = {
                    TextButton(onClick = { toLeave = null }) { Text("Stay in") }
                },
            )
        }
    }

    // the won decline and reserve parts are from [14.a] in Citation.md
    // see [39.a] in Citation.md
    /**
     * one campsite of a lottery the user is in, styled like a reservation card
     *
     * a lottery with more than one campsite gets a card for each so a winner picks one by tapping its reserve (US 01.04.02)
     *
     * @param status where the user is in the lottery
     * @param onDecline called when a winner taps decline so the screen can ask if theyre sure
     * @param onLeave called when someone waiting taps leave so the screen can ask if theyre sure
     */
    @Composable
    private fun LotteryCard(
        lottery: Lottery,
        campsite: Campsite,
        status: EntryStatus?,
        navController: NavController,
        onDecline: () -> Unit,
        onLeave: () -> Unit,
    ) {
        val won = status == EntryStatus.SELECTED
        val waiting = status == EntryStatus.WAITING
        // no rating yet shows a dash instead of null
        val rating = campsite.averageRating?.let { "%.1f".format(it) } ?: "-"
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(cardPrimary)
                .testTag("lotteryCard-${lottery.id}-${campsite.id}"),
        ) {
            Column(
                modifier = Modifier.padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            campsite.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = primaryGreenTextColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(campsite.location, fontSize = 13.sp, color = primaryGreenTextColor)
                    }
                    RatingPill(rating)
                }
                // which lottery and where they stand in it
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        lottery.name.ifBlank { "Lottery" },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    StatusChip(
                        text = controller.statusText(status, lottery),
                        background = when {
                            won -> wonChip
                            waiting -> waitingChip
                            else -> overChip
                        },
                        textColor = if (won) light else primaryTextColor,
                        tag = "lotteryStatus-${lottery.id}",
                    )
                }
                // the nights winners can stay and when its drawn
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (lottery.bookingStart.isNotBlank() && lottery.bookingEnd.isNotBlank()) {
                        StayDatesBox(lottery.bookingStart, lottery.bookingEnd, cardAccent)
                    }
                    controller.drawText(lottery).takeIf { it.isNotBlank() }?.let {
                        InfoBox(Icons.Outlined.DateRange, it)
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().background(cardAccent).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // winners decline instead of leaving since leaving would wipe out their win
                if (won) {
                    CardAction("Decline", Icons.Outlined.Clear, tag = "declineLotteryButton", onClick = onDecline)
                } else if (waiting) {
                    CardAction("Leave", Icons.Outlined.Clear, tag = "leaveLotteryButton", onClick = onLeave)
                }
                Spacer(modifier = Modifier.weight(1f))
                CardAction("Details", Icons.Filled.PlayArrow) {
                    controller.viewCampsite(campsite.id, navController = navController)
                }
                // only winners can reserve, this card is the campsite they pick (US 01.04.02)
                if (won) {
                    CardAction("Reserve", Icons.Outlined.Check, tag = "reserveLotteryButton-${campsite.id}") {
                        controller.reserveFromLottery(lottery, campsite, navController)
                    }
                }
            }
        }
    }

    // see [39.a] in Citation.md
    // a rounded label for where the user stands, eg You won!
    @Composable
    private fun StatusChip(text: String, background: Color, textColor: Color, tag: String) {
        Text(
            text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = textColor,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(background)
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .testTag(tag),
        )
    }

    // see [39.a] in Citation.md
    // a small box with an icon like the dates box on reservation cards
    @Composable
    private fun InfoBox(icon: ImageVector, text: String) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(cardAccent)
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .height(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = primaryTextColor, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(text, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = primaryTextColor)
        }
    }
}


@Preview(showBackground = true)
@Composable
fun LotteriesViewPreview() {
    val mp = LotteriesView(Model())
    CodeTheme {
        (
            mp.ShowScreen(rememberNavController())
        )
    }
}
