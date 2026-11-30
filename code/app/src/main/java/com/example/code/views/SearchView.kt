package com.example.code.views

import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import View
import java.util.Locale
import java.time.format.DateTimeFormatter
import java.time.ZoneId
import java.time.LocalDate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.code.ui.theme.CodeTheme
import Model
import com.example.code.controllers.SearchController

/**
 * the entrants search screen, every filter is optional (US 01.01.01 01.01.02)
 *
 * one search box for the campsite, then cards for where, when, how many and tags
 *
 * @param M the model the search reads campsites from
 */
class SearchView(M: Model): View() {
    var controller = SearchController(M)

    // the grey the rounded boxes are filled with, same as the admin search boxes
    private val fieldColor = Color(0xffece6f0)

    @Composable
    public fun ShowScreen(navController: NavController) {
        var search by remember {mutableStateOf("")}
        var arrival by remember {mutableStateOf("")}
        var departure by remember {mutableStateOf("")}
        var park by remember {mutableStateOf("")}
        var guests by remember { mutableStateOf("") }
        var tags by remember {mutableStateOf("")}
        // shown above the buttons if a filter isn't valid, eg a bad date
        var errorMessage by remember { mutableStateOf<String?>(null) }
        // the search box and the Search button do the same search with every filter (US 01.01.02)
        val runSearch = {
            errorMessage = null
            controller.search(
                name = search,
                navController = navController,
                location = park,
                guests = guests,
                arrival = arrival,
                departure = departure,
                tags = tags, // [11.h]
            ) { errorMessage = it }
        }
        Column {
            Header(headerText = "Search")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(secondaryGreenColor)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // the main box, pressing search on the keyboard searches too
                RoundedField(
                    value = search,
                    onChange = { search = it },
                    placeholder = "Campsite name, park or description",
                    icon = Icons.Outlined.Search,
                    tag = "searchBox",
                    keyboard = KeyboardOptions(imeAction = ImeAction.Search),
                    actions = KeyboardActions(onSearch = { runSearch() }),
                )

                FilterCard(title = "Where", icon = Icons.Outlined.LocationOn) {
                    RoundedField(
                        value = park,
                        onChange = { park = it },
                        placeholder = "Park or town, eg Jasper",
                        tag = "searchPark",
                    )
                }

                FilterCard(
                    title = "When",
                    icon = Icons.Outlined.DateRange,
                    onClear = if (arrival.isNotEmpty() || departure.isNotEmpty()) {
                        { arrival = ""; departure = "" }
                    } else null,
                    clearTag = "clearDates",
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f)) {
                            SmallLabel("Arrival")
                            // no nights in the past
                            DateBox(date = arrival, tag = "searchArrival", earliest = LocalDate.now()) { picked ->
                                arrival = picked
                                // a departure on or before the new arrival cant be right anymore
                                if (departure.isNotEmpty() && LocalDate.parse(departure) <= LocalDate.parse(picked)) {
                                    departure = ""
                                }
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            SmallLabel("Departure")
                            // at least the day after arrival
                            val earliest = arrival.takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it).plusDays(1) }
                                ?: LocalDate.now().plusDays(1)
                            DateBox(date = departure, tag = "searchDeparture", earliest = earliest) { departure = it }
                        }
                    }
                }

                FilterCard(title = "Guests", icon = Icons.Outlined.Person) {
                    RoundedField(
                        value = guests,
                        onChange = { guests = it },
                        placeholder = "How many people, eg 4",
                        tag = "searchGuests",
                        keyboard = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }

                FilterCard(title = "Tags", icon = Icons.AutoMirrored.Outlined.List) {
                    RoundedField(
                        value = tags,
                        onChange = { tags = it },
                        placeholder = "eg lake, hiking",
                        tag = "searchTags",
                    )
                }

                errorMessage?.let {
                    Text(
                        text = it,
                        color = Color(0xffb3261e),
                        fontSize = 14.sp,
                        modifier = Modifier.testTag("searchError"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            search = ""
                            arrival = ""
                            departure = ""
                            park = ""
                            guests = ""
                            tags = ""
                            errorMessage = null
                        },
                        modifier = Modifier.weight(1f).height(50.dp).testTag("clearSearch"),
                    ) {
                        Text("Clear all", color = secondaryPurple)
                    }
                    Button(
                        onClick = { runSearch() },
                        colors = ButtonDefaults.buttonColors(containerColor = primaryGreenTextColor),
                        modifier = Modifier.weight(1f).height(50.dp).testTag("searchButton"),
                    ) {
                        Icon(Icons.Outlined.Search, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Search", fontWeight = FontWeight.Bold)
                    }
                }
            }
            Footer(
                navController = navController,
                textColor = entrantFooterTextColor,
                backgroundColor = entrantFooterBackgroundColor,
                buttonColor = entrantFooterButtonColor,
            )
        }
    }

    // a white rounded card with a title for one group of filters
    @Composable
    private fun FilterCard(
        title: String,
        icon: ImageVector,
        onClear: (() -> Unit)? = null,
        clearTag: String = "",
        content: @Composable () -> Unit,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(light, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = primaryGreenTextColor)
                Spacer(Modifier.width(8.dp))
                Text(
                    title,
                    color = primaryGreenTextColor,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (onClear != null) {
                    IconButton(onClick = onClear, modifier = Modifier.height(24.dp).testTag(clearTag)) {
                        Icon(Icons.Outlined.Clear, contentDescription = "Clear $title", tint = secondaryPurple)
                    }
                }
            }
            content()
        }
    }

    /**
     * a rounded box showing a picked date, tapping it opens a calendar like the lottery dates do
     *
     * @param date the picked date as YYYY-MM-DD, or blank for none
     * @param tag the test tag
     * @param earliest the first day that can be picked
     * @param onPick gets the picked date as YYYY-MM-DD, which the search reads
     */
    @Composable
    private fun DateBox(date: String, tag: String, earliest: LocalDate, onPick: (String) -> Unit) {
        val context = LocalContext.current
        val shown = date.takeIf { it.isNotEmpty() }?.let {
            LocalDate.parse(it).format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(fieldColor)
                .clickable {
                    val start = date.takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it) } ?: earliest
                    DatePickerDialog(
                        context,
                        { _, year, month, day -> onPick(LocalDate.of(year, month + 1, day).toString()) },
                        start.year,
                        start.monthValue - 1,
                        start.dayOfMonth,
                    ).apply {
                        datePicker.minDate = earliest.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    }.show()
                }
                .padding(horizontal = 16.dp)
                .testTag(tag),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = shown ?: "Pick a date",
                color = if (shown == null) primaryTextColor.copy(alpha = 0.7f) else primaryTextColor,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.Outlined.DateRange, contentDescription = null, tint = primaryTextColor)
        }
    }

    @Composable
    private fun SmallLabel(text: String) {
        Text(text, color = primaryTextColor, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
    }

    // a rounded grey text box with no underline, like the search boxes on the admin screens
    @Composable
    private fun RoundedField(
        value: String,
        onChange: (String) -> Unit,
        placeholder: String,
        tag: String,
        icon: ImageVector? = null,
        keyboard: KeyboardOptions = KeyboardOptions.Default,
        actions: KeyboardActions = KeyboardActions.Default,
    ) {
        TextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            placeholder = { Text(placeholder, fontSize = 15.sp) },
            leadingIcon = icon?.let { { Icon(it, contentDescription = null) } },
            trailingIcon = if (value.isNotEmpty()) {
                {
                    IconButton(onClick = { onChange("") }) {
                        Icon(Icons.Outlined.Clear, contentDescription = "Clear")
                    }
                }
            } else null,
            keyboardOptions = keyboard,
            keyboardActions = actions,
            shape = RoundedCornerShape(28.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = fieldColor,
                unfocusedContainerColor = fieldColor,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth().testTag(tag),
        )
    }
}

@Preview(showBackground = true)
@Composable
fun SearchViewPreview() {
    val mp = SearchView(Model())
    CodeTheme {
        (
            mp.ShowScreen(rememberNavController())
        )
    }
}
