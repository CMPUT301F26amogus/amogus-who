package com.example.code.views

import android.app.DatePickerDialog
import View
import Model
import com.example.code.model.Campsite
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues              // nat[13]
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize                // nat[13]
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add // nat[10]
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState                                                          // nat[15]
import androidx.compose.runtime.LaunchedEffect                                                          // nat[14]
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.example.code.controllers.AddEditLotteryController
import com.example.code.controllers.SearchResultsController                                             // nat[14]
import com.example.code.ui.theme.CodeTheme
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.Locale

class AddEditLottery(private val model: Model) : View(), InputFieldFunctions{                           // nat[15]

    private val controller = AddEditLotteryController(model)

    /** Display variables
     *      the variable versions of each field within Lottery creation
     * */
    private var oldLottery = model.gettTheLottery()

    private val lotteryName = mutableStateOf("")
    private val availableCampsites = mutableStateListOf<Campsite>()
    private val selectedCampsites = mutableStateListOf<String>()    // reference by ID
    private val pendingCampsiteIds = mutableStateListOf<String>()  // nat[17]
    private var hasInitialized = false                                                                  // nat[15]
    private val maxWinners = mutableStateOf("")
    private val maxWaitlist = mutableStateOf("")
    private val registrationStart = mutableStateOf("")      // nat[1]
    private val registrationEnd = mutableStateOf("")        // nat[1]
    private val bookingStart = mutableStateOf("")
    private val bookingEnd = mutableStateOf("")


    private val errorMessage = mutableStateOf("")

    /** Update
     *      If this view is an edit view then it will grab the values of the lottery to be edited,
     *      otherwise it will clear the variables to be empty fields to act as an add view
     * */
    override fun update(model: Model){
        val currentLottery = model.gettTheLottery()                                                     // nat[15]
        if (!hasInitialized || currentLottery !== oldLottery) {                                         // nat[15]
            oldLottery = currentLottery                                                                 // nat[15]
            reset()                                                                                     // nat[15]
            hasInitialized = true                                                                       // nat[15]
        }                                                                                               // nat[15]

        availableCampsites.removeAll { campsite ->                                         // nat[16]
            campsite.ownerId != model.currentDeviceId && campsite.id !in selectedCampsites // nat[16]
        }                                                                                  // nat[16]
        model.getCampsitesByOwner(
            ownerId = model.currentDeviceId,
            onResult = { result ->
                val selectedCollaborators = availableCampsites.filter { campsite ->        // nat[16]
                    campsite.ownerId != model.currentDeviceId &&                           // nat[16]
                        campsite.id in selectedCampsites                                   // nat[16]
                }                                                                          // nat[16]
                availableCampsites.clear()                                                 // nat[16]
                availableCampsites.addAll(result)
                availableCampsites.addAll(selectedCollaborators)                           // nat[16]
                val selectedIdsToLoad = selectedCampsites.filterNot { campsiteId ->        // nat[16]
                    result.any { it.id == campsiteId } ||                                  // nat[16]
                        selectedCollaborators.any { it.id == campsiteId }                  // nat[16]
                }                                                                          // nat[16]
                selectedIdsToLoad.forEach { campsiteId ->                                  // nat[16]
                    model.getCampsite(campsiteId) { campsite ->                            // nat[16]
                        if (campsite != null &&                                            // nat[16]
                            campsite.ownerId != model.currentDeviceId &&                   // nat[16]
                            campsite.id in selectedCampsites &&                            // nat[16]
                            availableCampsites.none { it.id == campsite.id }               // nat[16]
                        ) {                                                                // nat[16]
                            availableCampsites.add(campsite)                               // nat[16]
                        }                                                                  // nat[16]
                    }                                                                      // nat[16]
                }                                                                          // nat[16]
            }
        )
    }

    /**clear
     *
     * resets fields when cancel is pressed
     * */
    fun reset() {
        selectedCampsites.clear()       // must clear selectedCampsites before re-adding them
        pendingCampsiteIds.clear()  // nat[17]
        if (oldLottery != null) {
            lotteryName.value = oldLottery!!.name
            selectedCampsites.addAll(oldLottery!!.campsiteIds)
            pendingCampsiteIds.addAll(oldLottery!!.pendingCampsiteIds)  // nat[17]
            selectedCampsites.addAll(oldLottery!!.pendingCampsiteIds)   // nat[17]
            maxWinners.value = oldLottery!!.numWinners.toString()
            maxWaitlist.value = oldLottery!!.waitlistCapacity.toString()
            registrationStart.value = oldLottery!!.registrationStart      // nat[1]
            registrationEnd.value = oldLottery!!.registrationEnd          // nat[1]
            bookingStart.value = oldLottery!!.bookingStart
            bookingEnd.value = oldLottery!!.bookingEnd
        } else {
            lotteryName.value = ""
            maxWinners.value = ""
            maxWaitlist.value = ""
            registrationStart.value = ""
            registrationEnd.value = ""
            bookingStart.value = ""
            bookingEnd.value = ""
            errorMessage.value = ""
        }
    }

    /*
     * Function implemented by GPT-6 Luna (GitHub Copilot) to create the component
     * 
     * "Use the screenshot as reference. I want to make a campsite dropdown menu as shown in the photo, 
     *  and it should be implemented in CampsiteSelect(). Don't provide any functionality outside of 
     *  making this component work as a user would expect to interact with it (only front-end 
     *  functionality). Expect a list of campsite objects, and display the name and location of the 
     *  campsite as found in the Campsite class. 
     * 
     *  Ask me first about any further assumptions."
     * 
     * 2026-11-26
     */
    @Composable
    private fun CampsiteSelect(
        availableCampsites: MutableList<Campsite>,                                         // nat[16]
        selectedCampsites: MutableList<String>, /* reference by ID */ // nat[10]
        pendingCampsiteIds: MutableList<String>,  // nat[17]
        currentDeviceId: String,                                                           // nat[16]
        navController: NavController, // nat[10]
    ) {
        var expanded by remember { mutableStateOf(false) }
        val fieldColor = tertiaryPurple
        val dividerColor = primaryTextColor.copy(alpha = 0.55f)
        fun toggleSelection(campsite: Campsite) {                                          // nat[16]
            if (campsite.id in selectedCampsites) {                                        // nat[16]
                selectedCampsites.remove(element = campsite.id)                            // nat[16]
                if (campsite.ownerId != currentDeviceId) {                                 // nat[16]
                    pendingCampsiteIds.remove(campsite.id)  // nat[17]
                    availableCampsites.removeAll { it.id == campsite.id }                  // nat[16]
                }                                                                          // nat[16]
            } else {                                                                       // nat[16]
                selectedCampsites.add(campsite.id)                                         // nat[16]
            }                                                                              // nat[16]
        }                                                                                  // nat[16]
        val visibleCampsites = if (expanded) {
            availableCampsites
        } else {
            availableCampsites.filter { it.id in selectedCampsites }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(fieldColor)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp)
                    .testTag("onSelectCampsites"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectedCampsites.isEmpty()) {
                        "Select Campsite(s)*"
                    } else {
                        "Selected Campsite(s)"
                    },
                    modifier = Modifier.weight(1f),
                    color = primaryTextColor
                )
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = if (expanded) {
                        "Collapse campsite options"
                    } else {
                        "Expand campsite options"
                    },
                    modifier = Modifier.rotate(if (expanded) 180f else 0f),
                    tint = primaryTextColor
                )
            }

            if (expanded || visibleCampsites.isNotEmpty()) { // nat[10]
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    visibleCampsites.forEach { campsite ->
                        val isSelected = campsite.id in selectedCampsites
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Checkbox) {
                                    toggleSelection(campsite)                              // nat[16]
                                }
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = campsite.name,
                                    color = primaryTextColor
                                )
                                if (campsite.location.isNotBlank()) {
                                    Text(
                                        text = campsite.location,
                                        color = primaryTextColor,
                                        fontSize = 12.sp
                                    )
                                }
                                if (campsite.id in pendingCampsiteIds) {                        // nat[17]
                                    Text("Pending", color = secondaryPurple, fontSize = 12.sp)  // nat[17]
                                }
                            }
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = {                                        // nat[16]
                                    toggleSelection(campsite)                              // nat[16]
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
                    if (expanded) {                                                                 // nat[10]
                        Row(                                                                        // nat[10]
                            modifier = Modifier                                                     // nat[10]
                                .fillMaxWidth()                                                     // nat[10]
                                .clickable(role = Role.Button) {                                    // nat[10]
                                    navController.currentBackStackEntry?.savedStateHandle?.set(     // nat[15]
                                        SearchResultsController.PENDING_CAMPSITE_SELECTION_KEY,     // nat[15]
                                        ArrayList(selectedCampsites)                                    // nat[15]
                                    )                                                               // nat[15]
                                    controller.onAddCollaborators(navController)                    // nat[14]
                                }                                                                   // nat[10]
                                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)     // nat[10]
                                .testTag("addMoreCampsites"),                                       // nat[10]
                            verticalAlignment = Alignment.CenterVertically                          // nat[10]
                        ) {                                                                         // nat[10]
                            Text(                                                                   // nat[10]
                                text = "Collaborate with other campsites",                          // nat[10]
                                modifier = Modifier.weight(1f),                                     // nat[10]
                                color = primaryTextColor                                            // nat[10]
                            )                                                                       // nat[10]
                            Icon(                                                                   // nat[10]
                                imageVector = Icons.Filled.Add,                                     // nat[10]
                                contentDescription = "Add more campsites",                          // nat[10]
                                tint = primaryTextColor                                             // nat[10]
                            )                                                                       // nat[10]
                        }                                                                           // nat[10]
                    }                                                                               // nat[10]
                }
            }
        }
    }

    @Composable
    private fun WinnersAndWaitlistCaps(
        winners: MutableState<String>,
        waitlist: MutableState<String>,
    ) {
        Row {
            TextField(
                value = winners.value, // required field
                onValueChange = {
                    if (it.all { char -> char in '0'..'9' }) {
                        winners.value = it
                    }
                },
                label = { Text("Max Winners*") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone
                ),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = tertiaryPurple,
                    unfocusedContainerColor = tertiaryPurple,
                    focusedTextColor = primaryTextColor,
                    unfocusedTextColor = secondaryPurple,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("onMaxWinners")
            )
            Spacer(modifier = Modifier.width(10.dp))
            TextField(
                value = waitlist.value,
                onValueChange = {
                    if (it.all { char -> char in '0'..'9' }) {
                        waitlist.value = it
                    }
                },
                label = { Text("Max Waitlist") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone
                ),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = tertiaryPurple,
                    unfocusedContainerColor = tertiaryPurple,
                    focusedTextColor = primaryTextColor,
                    unfocusedTextColor = secondaryPurple,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("onMaxWaitlist")
            )
        }
    }

    /*
     * This function was implemented by GPT-6 Luna to create the component
     * 
     * "So far the only change I made was changing the field colour to one defined previously by a 
     *  previous dev. Referring to the screenshot again, please implement Registration Period, where 
     *  selecting the field should prompt the user to select from a date picker or calendar, whatever 
     *  is supported on Android. The field should be in the format YYYY-MM-DD, such as 2027-05-21. 
     *  Only handle the front-end."
     * 
     * 2026-11-26
     */
    @Composable
    private fun PeriodSelect(
        start: MutableState<String>,                                                    // nat[1]
        end: MutableState<String>,                                                      // nat[1]
        purpose: String = "",
    ) {
        var startDate by start                                                          // nat[1]
        var endDate by end                                                              // nat[1]
        val context = LocalContext.current

        fun openDatePicker(currentDate: String, onDateSelected: (String) -> Unit) {
            val initialDate = try {
                LocalDate.parse(currentDate)
            } catch (_: DateTimeParseException) {
                LocalDate.now()
            }

            DatePickerDialog(
                context,
                { _, year, month, dayOfMonth ->
                    val selectedDate = String.format(
                        Locale.ROOT,
                        "%04d-%02d-%02d",
                        year,
                        month + 1,
                        dayOfMonth
                    )
                    onDateSelected(selectedDate)
                },
                initialDate.year,
                initialDate.monthValue - 1,
                initialDate.dayOfMonth
            ).show()
        }

        Row {
            Box(modifier = Modifier.weight(1f)) {
                TextField(
                    value = startDate,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Start Date*") },
                    placeholder = { Text("Select date") },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = tertiaryPurple,
                        unfocusedContainerColor = tertiaryPurple,
                        focusedTextColor = primaryTextColor,
                        unfocusedTextColor = secondaryPurple,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("on${purpose}Start")
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable {
                            openDatePicker(startDate) {
                                startDate = it
                            }
                        }
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                TextField(
                    value = endDate,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("End Date*") },
                    placeholder = { Text("Select date") },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = tertiaryPurple,
                        unfocusedContainerColor = tertiaryPurple,
                        focusedTextColor = primaryTextColor,
                        unfocusedTextColor = secondaryPurple,
                        ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("on${purpose}End")
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable {
                            openDatePicker(endDate) {
                                endDate = it
                            }
                        }
                )
            }
        }
    }

    @Composable
    private fun ErrorMessage(errorMessage: String = "<error message here>") {
        if (errorMessage.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(size = 6.dp))
                    .fillMaxWidth()
                    .background(color = dangerousActionColor)
                    .padding(10.dp)
            ) {
                Text(
                    text = errorMessage,
                    color = primaryTextColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    /**
     *  This function renders this page
     *
     *  @param navController the controller that handles navigation
     */
    @Composable
    fun ShowScreen(navController: NavController) {
        val currentEntry = navController.currentBackStackEntry                                          // nat[14]
        val addedCampsiteIds = currentEntry?.savedStateHandle                                           // nat[15]
            ?.getStateFlow<ArrayList<String>?>(                                                         // nat[15]
                SearchResultsController.SELECTED_CAMPSITE_IDS_KEY,                                      // nat[15]
                null                                                                                    // nat[15]
            )?.collectAsState()?.value                                                                  // nat[15]
        LaunchedEffect(currentEntry, addedCampsiteIds) {                                                // nat[15]
            val entry = currentEntry ?: return@LaunchedEffect                                           // nat[15]
            val campsiteIds = addedCampsiteIds ?: return@LaunchedEffect                                 // nat[15]
            val returnedIds = campsiteIds.distinct()                                                                                     // nat[17]
            val foreignSearchIds = model.campsiteList.filter { it.ownerId != model.currentDeviceId }.map { it.id }.toSet()               // nat[17]
            val acceptedIds = oldLottery?.campsiteIds?.toSet().orEmpty()                                                                 // nat[17]
            selectedCampsites.clear()                                                                                                    // nat[17]
            selectedCampsites.addAll(returnedIds)                                                                                        // nat[17]
            pendingCampsiteIds.removeAll { it !in returnedIds }                                                                          // nat[17]
            pendingCampsiteIds.addAll(returnedIds.filter { it in foreignSearchIds && it !in acceptedIds && it !in pendingCampsiteIds })  // nat[17]
            availableCampsites.removeAll { it.ownerId != model.currentDeviceId && it.id !in returnedIds }                                // nat[17]
            returnedIds.forEach { campsiteId ->                                                                                          // nat[17]
                if (availableCampsites.none { it.id == campsiteId }) {                                                                   // nat[17]
                    model.getCampsite(campsiteId) { campsite ->                                                                          // nat[17]
                        if (campsite != null && campsite.ownerId != model.currentDeviceId && campsite.id in selectedCampsites &&         // nat[17]
                            availableCampsites.none { it.id == campsite.id }                                                             // nat[17]
                        ) {                                                                                                              // nat[17]
                            availableCampsites.add(campsite)                                                                             // nat[17]
                        }                                                                                                                // nat[17]
                    }                                                                                                                    // nat[17]
                }                                                                                                                        // nat[17]
            }                                                                                                                            // nat[17]
            entry.savedStateHandle.remove<ArrayList<String>>(                                           // nat[14]
                SearchResultsController.SELECTED_CAMPSITE_IDS_KEY                                       // nat[14]
            )                                                                                           // nat[14]
        }                                                                                               // nat[14]

        Column(
            modifier = Modifier
        ) {
            Header(
                headerText = if (oldLottery != null) { "Edit Lottery" } else { "Add Lottery" },
                backgroundColor = ownerHeaderBackgroundColor,
                textColor = ownerHeaderTextColor,
            )

            Box(                                                                   // nat[13]
                modifier = Modifier.fillMaxWidth()                                 // nat[13]
                    .weight(1f)
                    .background(primaryGreenColor)
                    .fillMaxHeight()
                    .padding(horizontal = 20.dp),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),                             // nat[13]
                    contentPadding = PaddingValues(                                // nat[13]
                        bottom = if (errorMessage.value.isEmpty()) {               // nat[13]
                            100.dp                                                 // nat[13]
                        } else {                                                   // nat[13]
                            180.dp                                                 // nat[13]
                        }                                                          // nat[13]
                    ),                                                             // nat[13]
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item { /* empty spacer */}
                    item {
                        Row(
                            modifier = Modifier
                                .clip(shape = RoundedCornerShape(6.dp))
                                .background(light)
                                .fillMaxWidth()
                                .padding(10.dp)
                        ) {
                            TextField(
                                value = lotteryName.value,
                                onValueChange = { lotteryName.value = it },
                                label = { Text("Name") },
                                placeholder = { Text("Name this lottery") },
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = tertiaryPurple,
                                    unfocusedContainerColor = tertiaryPurple,
                                    focusedTextColor = primaryTextColor,
                                    unfocusedTextColor = secondaryPurple,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onLotteryName")
                            )
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .clip(shape = RoundedCornerShape(6.dp))
                                .background(light)
                                .fillMaxWidth()
                                .padding(10.dp)
                        ) {
                            CampsiteSelect(
                                availableCampsites,
                                selectedCampsites,
                                pendingCampsiteIds,  // nat[17]
                                currentDeviceId = model.currentDeviceId,                   // nat[16]
                                navController = navController, // nat[10]
                            )
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier
                                .clip(shape = RoundedCornerShape(6.dp))
                                .background(light)
                                .fillMaxWidth()
                                .padding(10.dp)
                        ) {
                            WinnersAndWaitlistCaps(maxWinners, maxWaitlist)
                        }
                    }

                    item {
                        Column(
                            modifier = Modifier
                                .clip(shape = RoundedCornerShape(6.dp))
                                .background(light)
                                .fillMaxWidth()
                                .padding(10.dp)) {

                            Text(
                                text = "Registration Period",
                                modifier = Modifier.padding(bottom = 5.dp),
                                color = primaryTextColor
                            )

                            Row(
                                modifier = Modifier
                            ) {
                                PeriodSelect(
                                    start = registrationStart,    // nat[1]
                                    end = registrationEnd,        // nat[1]
                                )
                            }

                        }
                    }

                    item {
                        Column(
                            modifier = Modifier
                                .clip(shape = RoundedCornerShape(6.dp))
                                .background(light)
                                .fillMaxWidth()
                                .padding(10.dp)) {

                            Text(
                                text = "Booking Period",
                                modifier = Modifier.padding(bottom = 5.dp),
                                color = primaryTextColor
                            )
                            // see [37.a] in Citation.md
                            // the only booking period in the app so its worth saying what it means
                            Text(
                                text = "The nights winners can stay, from the first night to the last check out day",
                                fontSize = 12.sp,
                                modifier = Modifier.padding(bottom = 5.dp).testTag("bookingPeriodHint"),
                                color = primaryTextColor
                            )

                            Row(
                                modifier = Modifier
                            ) {
                                PeriodSelect(
                                    start = bookingStart,
                                    end = bookingEnd,
                                )
                            }
                        }
                    }
                }

                Column(                                                              // nat[13]
                    modifier = Modifier                                              // nat[13]
                        .align(Alignment.BottomCenter)                               // nat[13]
                        .fillMaxWidth()                                              // nat[13]
                ) {                                                                  // nat[13]
                    Spacer(modifier = Modifier.height(10.dp))
                    ErrorMessage(errorMessage.value)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                    ) {
                        ExtendedFloatingActionButton(
                            containerColor = light,
                            contentColor = primaryTextColor,
                            shape = CircleShape,
                            onClick = {
                                reset()
                                controller.onCancel(navController)
                            },
                            icon = {
                                Icon(
                                    imageVector = Icons.Filled.Clear,
                                    contentDescription = "Cancel"
                                )
                            },
                            text = {
                                Text("Cancel")
                            },
                            modifier = Modifier
                                .testTag("onCancel")
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        if (oldLottery != null) {
                            FloatingActionButton(
                                containerColor = dangerousActionColor,
                                contentColor = primaryTextColor,
                                shape = CircleShape,
                                onClick = {
                                    controller.onDelete(
                                        lottery = oldLottery!!,
                                        navController = navController
                                    )
                                },
                                content = {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = "Delete Lottery",
                                    )
                                },
                                modifier = Modifier
                                    .testTag("onDelete")
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        ExtendedFloatingActionButton(
                            containerColor = secondaryGreenColor,
                            contentColor = primaryGreenTextColor,
                            shape = CircleShape,
                            onClick = {
                                val officialCampsites = selectedCampsites.filterNot { it in pendingCampsiteIds }    // nat[17]
                                val pendingCampsitesToSave = pendingCampsiteIds.filter { it in selectedCampsites }  // nat[17]
                                errorMessage.value = ""                                                             // nat[17]
                                if (officialCampsites.isEmpty()) {                                                  // nat[17]
                                    errorMessage.value = "Select at least one owned or accepted campsite"           // nat[17]
                                } else controller.onSave(                                                           // nat[17]
                                    navController = navController,
                                    campsites = officialCampsites,              // nat[17]
                                    pendingCampsites = pendingCampsitesToSave,  // nat[17]
                                    numWinners = maxWinners.value,
                                    waitlistCapacity = maxWaitlist.value,
                                    registrationStart = registrationStart.value,
                                    registrationEnd = registrationEnd.value,
                                    bookingStart = bookingStart.value,
                                    bookingEnd = bookingEnd.value,
                                    name = lotteryName.value,
                                ) {
                                    result ->
                                    result.onFailure {
                                        errorMessage.value = it.message ?: "Couldn't save the lottery"
                                    }
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Save Lottery",
                                )
                            },
                            text = {
                                Text(
                                    text = "Save",
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            modifier = Modifier
                                .testTag("onSave")
                        )
                    }
                    Spacer(modifier = Modifier.height(20.dp))                      // nat[13]
                }                                                                  // nat[13]
            }

            Footer(
                textColor = ownerFooterTextColor,
                backgroundColor = ownerFooterBackgroundColor,
                buttonColor = ownerFooterButtonColor,
                navController = navController
            )
        }
    }
}


@Preview(showBackground = true)
@Composable
fun AddLotteryViewPreview() {
    val m = Model()
    val mp = AddEditLottery(m)
    CodeTheme {
        (
            mp.ShowScreen(rememberNavController())
        )
    }
}
