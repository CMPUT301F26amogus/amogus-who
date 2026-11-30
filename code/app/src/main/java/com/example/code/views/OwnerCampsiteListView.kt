package com.example.code.views
                                                                                                                        // [20.n]
import Model
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column                                                                        // [20.n]
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape                                                                    // [20.n]
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect                                                                          // [20.n]
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf                                                                      // [20.n]
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember                                                                                // [20.n]
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.code.controllers.OwnerCampsiteListController
import com.example.code.model.Campsite
import com.example.code.model.DateRange                                                                                 // [20.n]
                                                                                                                        // [20.n]
                                                                                                                        // [20.n]
/**                                                                                                                     // [20.n]
 *  OwnerCampsiteListView: the view for the owner to see their campsites
 *
 */
class OwnerCampsiteListView(private val model: Model) : View() {
   val controller = OwnerCampsiteListController(model)
    // modify to pull real list from model
                                                                                                                        // [20.n]
    // state so the list shows up when it finishes loading even if the screen is already open, see [32.a] in Citation.md
    // campsites count as equal when their ids match so a reload with a new photo or name would look unchanged,
    // never equal makes every reload redraw
    var campsites : List<Campsite> by mutableStateOf(emptyList(), neverEqualPolicy())
    private var expandedAvailabilityCampsiteId by mutableStateOf<String?>(null)                                         // [20.n]
    private val availabilityDates = mutableStateListOf<DateRange>()                                                     // [20.n]
    private var availabilityLoading by mutableStateOf(false)                                                            // [20.n]
    private var hasBookingPeriod by mutableStateOf(false)                                                               // [20.n]
    private var availabilityRequestId = 0                                                                               // [20.n]

    private fun toggleAvailability(campsite: Campsite) {                                                                // [20.n]
        if (expandedAvailabilityCampsiteId == campsite.id) {                                                            // [20.n]
            availabilityRequestId++                                                                                     // [20.n]
            expandedAvailabilityCampsiteId = null                                                                       // [20.n]
            return                                                                                                      // [20.n]
        }                                                                                                               // [20.n]

        val requestId = ++availabilityRequestId                                                                         // [20.n]
        expandedAvailabilityCampsiteId = campsite.id                                                                    // [20.n]
        availabilityDates.clear()                                                                                       // [20.n]
        hasBookingPeriod = false                                                                                        // [20.n]
        availabilityLoading = campsite.lotteryId.isNotBlank()                                                           // [20.n]
        if (campsite.lotteryId.isBlank()) return                                                                        // [20.n]

        model.getLotteryById(campsite.lotteryId) { lottery ->                                                           // [20.n]
            if (requestId != availabilityRequestId) return@getLotteryById                                               // [20.n]
            if (lottery?.bookingPeriod() == null) {                                                                     // [20.n]
                availabilityLoading = false                                                                             // [20.n]
                return@getLotteryById                                                                                   // [20.n]
            }                                                                                                           // [20.n]
            hasBookingPeriod = true                                                                                     // [20.n]
            model.getAvailableDates(campsite, lottery) { dates ->                                                       // [20.n]
                if (requestId != availabilityRequestId) return@getAvailableDates                                        // [20.n]
                availabilityDates.clear()                                                                               // [20.n]
                availabilityDates.addAll(dates)                                                                         // [20.n]
                availabilityLoading = false                                                                             // [20.n]
            }                                                                                                           // [20.n]
        }                                                                                                               // [20.n]
    }                                                                                                                   // [20.n]

    override fun update(model: Model) {
        val myID = model.currentDeviceId
        model.getCampsitesByOwner(myID,
            onResult = { result ->
                campsites = result
            }
        )
    }

    /**
     *  ShowScreen: render the page
     *
     */
    @Composable
    fun ShowScreen(navController: NavController) {
        // loads again each time it opens so a campsite just added or given a photo shows, see [32.a] in Citation.md
        LaunchedEffect(Unit) { update(model) }
        Column(
            modifier = Modifier.fillMaxSize(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
            ) {
                Header(
                    backgroundColor = ownerHeaderBackgroundColor,
                    textColor = ownerHeaderTextColor,
                    headerText = "My Campsites",
                )

            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(primaryGreenColor),
            ) {
                LazyColumn(
                    modifier = Modifier
                        .padding(vertical = 20.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(25.dp)
                ) {
                    itemsIndexed(campsites) { index, c ->
                        Column {                                                                                        // [20.n]
                            OwnerCampsiteCard(                                                                          // [20.n]
                                title = c.name,                                                                         // [20.n]
                                subtitle = c.location,                                                                  // [20.n]
                                rating = if (c.averageRating != null) {                                                 // [20.n]
                                    c.averageRating.toString()                                                          // [20.n]
                                } else {                                                                                // [20.n]
                                    "0.00"                                                                              // [20.n]
                                },                                                                                      // [20.n]
                                onDetail = { controller.onCampsiteDetails(navController, c.id) },                       // [20.n]
                                onEdit = { controller.onEditCampsite(navController, c.id) },                            // [20.n]
                                onCalendar = { toggleAvailability(c) },                                                 // [20.n]
                                calendarTag = "availabilityCalendarButton-${c.id}",                                     // [20.n]
                                colourPrimary = cardPrimary,                                                            // [20.n]
                                colourSecondary = cardAccent,                                                           // [20.n]
                                colourTitleText = primaryGreenTextColor,                                                // [20.n]
                                colourActionText = secondaryPurple,                                                     // [20.n]
                                tag = "Card",                                                                           // [20.n]
                                imageUrl = c.imageUrl,                                                                  // [20.n] see [32.a] in Citation.md
                            ).Draw()                                                                                    // [20.n]
                            if (expandedAvailabilityCampsiteId == c.id) {                                               // [20.n]
                                val pickableDates = remember(availabilityDates.toList()) {                              // [20.n]
                                    availabilityDates.flatMap { it.checkInAndOutDays() }.toSet()                        // [20.n]
                                }                                                                                       // [20.n]
                                val calendarState = remember(c.id, pickableDates) {                                     // [20.n]
                                    availabilityCalendarStateFor(pickableDates)                                         // [20.n]
                                }                                                                                       // [20.n]
                                Column(                                                                                 // [20.n]
                                    modifier = Modifier                                                                 // [20.n]
                                        .fillMaxWidth()                                                                 // [20.n]
                                        .padding(horizontal = 30.dp)                                                    // [20.n]
                                        .testTag("ownerAvailabilityPanel-${c.id}"),                                     // [20.n]
                                ) {                                                                                     // [20.n]
                                    when {                                                                              // [20.n]
                                        availabilityLoading -> Text("Loading availability...")                          // [20.n]
                                        !hasBookingPeriod -> Text(                                                      // [20.n]
                                            "No available booking period for this campsite.",                           // [20.n]
                                            modifier = Modifier.testTag("noOwnerBookingPeriod"),                        // [20.n]
                                        )                                                                               // [20.n]
                                        availabilityDates.isEmpty() -> Text(                                            // [20.n]
                                            "No available dates in the booking period.",                                // [20.n]
                                            modifier = Modifier.testTag("noOwnerAvailableDates"),                       // [20.n]
                                        )                                                                               // [20.n]
                                    }                                                                                   // [20.n]
                                    CampsiteAvailabilityCalendar(                                                       // [20.n]
                                        availableDates = availabilityDates,                                             // [20.n]
                                        state = calendarState,                                                          // [20.n]
                                        readOnly = true,                                                                // [20.n]
                                        showStayLegend = false,                                                         // [20.n]
                                        calendarTag = "ownerAvailabilityCalendar-${c.id}",                              // [20.n]
                                    )                                                                                   // [20.n]
                                }                                                                                       // [20.n]
                            }                                                                                           // [20.n]
                        }                                                                                               // [20.n]
                    }
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            ExtendedFloatingActionButton(
                                onClick = { controller.onRegisterCampsite(navController) },
                                shape = CircleShape,
                                containerColor = primaryPurple,
                                contentColor = primaryTextColor,
                                icon = {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = "Add Button"
                                    )
                                },
                                text = { Text("Register Campsite") },
                                modifier = Modifier
                                    .testTag("RegisterCampsiteButton")
                                    .padding(horizontal = 12.dp),
                            )
                        }
                    }
                }
            }
                Footer(

                    navController = navController,
                    backgroundColor = ownerFooterBackgroundColor,
                    textColor = ownerFooterTextColor,
                    buttonColor = ownerFooterButtonColor,
                )

        }
    }

}                                                                                                                       // [20.n]

@Preview(showBackground = true)
@Composable
fun OwnerCampsiteListViewPreview() {
    val listView = OwnerCampsiteListView(Model())
    listView.campsites = List(2) {
        Campsite(
            name = "Site - $it",
            location = "Banff $it"
        )
    }
    listView.ShowScreen(rememberNavController())
}
