package com.example.code.views

import Model
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box                    // [12.n]
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues          // [12.n]
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize            // [12.n]
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Checkbox                      // [14.n]
import androidx.compose.material3.CheckboxDefaults              // [14.n]
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect                  // [11.n]
import androidx.compose.runtime.mutableStateListOf              // [14.n]
import androidx.compose.runtime.mutableStateOf                  // [11.n]
import androidx.compose.runtime.remember                        // [11.n]
import androidx.compose.ui.Alignment                            // [12.n]
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.code.Routes
import com.example.code.controllers.SearchResultsController
import com.example.code.model.Campsite
import com.example.code.ui.theme.CodeTheme
import androidx.navigation.compose.NavHost                      // [11.n]
import androidx.navigation.compose.composable                   // [11.n]

class SearchResultsView(model:Model): View() {
    var campsiteList: List<Campsite> = emptyList()

    override fun update(model: Model) {
        campsiteList = model.campsiteList
    }
    val controller = SearchResultsController(model)
    @Composable
    fun ShowScreen(navController: NavController) {
        val previousPage = navController.previousBackStackEntry?.destination?.route ?: ""
        val currentEntry = navController.currentBackStackEntry                                          // [15.n]
        val pendingSelection = currentEntry?.savedStateHandle                                           // [15.n]
            ?.get<ArrayList<String>>(SearchResultsController.PENDING_CAMPSITE_SELECTION_KEY)            // [15.n]
            ?: navController.previousBackStackEntry?.savedStateHandle                                   // [15.n]
                ?.get<ArrayList<String>>(SearchResultsController.PENDING_CAMPSITE_SELECTION_KEY)        // [15.n]
        val selectedCampsiteIds = remember(currentEntry) {                                              // [15.n]
            mutableStateListOf<String>().apply {                                                        // [15.n]
                addAll(pendingSelection.orEmpty())                                                      // [15.n]
            }                                                                                           // [15.n]
        }                                                                                               // [15.n]
        LaunchedEffect(currentEntry) {                                                                  // [15.n]
            val entry = currentEntry ?: return@LaunchedEffect                                           // [15.n]
            if (entry.savedStateHandle.get<ArrayList<String>>(                                          // [15.n]
                    SearchResultsController.PENDING_CAMPSITE_SELECTION_KEY                              // [15.n]
                ) == null && pendingSelection != null                                                   // [15.n]
            ) {                                                                                         // [15.n]
                entry.savedStateHandle[SearchResultsController.PENDING_CAMPSITE_SELECTION_KEY] =        // [15.n]
                    ArrayList(pendingSelection)                                                         // [15.n]
            }                                                                                           // [15.n]
            navController.previousBackStackEntry?.savedStateHandle?.remove<ArrayList<String>>(          // [15.n]
                SearchResultsController.PENDING_CAMPSITE_SELECTION_KEY                                  // [15.n]
            )                                                                                           // [15.n]
        }                                                                                               // [15.n]

        val headerText = if (previousPage == Routes.ADD_EDIT_LOTTERY) { "Campsites" } else { "Search Results" }
        val backgroundColor = if (previousPage == Routes.ADD_EDIT_LOTTERY) { primaryGreenColor } else { secondaryGreenColor }
        val headerBackgroundColor = if (previousPage == Routes.ADD_EDIT_LOTTERY) { ownerHeaderBackgroundColor } else { entrantHeaderBackgroundColor }
        val headerTextColor = if (previousPage == Routes.ADD_EDIT_LOTTERY) { ownerHeaderTextColor } else { entrantHeaderTextColor }
        val footerBackgroundColor = if (previousPage == Routes.ADD_EDIT_LOTTERY) { ownerFooterBackgroundColor } else { entrantFooterBackgroundColor }
        val footerTextColor = if (previousPage == Routes.ADD_EDIT_LOTTERY) { ownerFooterTextColor } else { entrantFooterTextColor }
        val footerButtonColor = if (previousPage == Routes.ADD_EDIT_LOTTERY) { ownerFooterButtonColor } else { entrantFooterButtonColor }

        Column {
            Row {
                Header(
                    headerText = headerText,
                    backgroundColor = headerBackgroundColor,
                    textColor = headerTextColor,
                )
            }
            Box(                                                                      // [12.n]
                modifier = Modifier                                                   // [12.n]
                    .weight(1f)
                    .fillMaxWidth()                                                   // [12.n]
                    .background(color = backgroundColor),
            ){                                                                        // [12.n]
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize(),                                               // [12.n]
                    contentPadding = PaddingValues(                                   // [12.n]
                        bottom = if (previousPage == Routes.ADD_EDIT_LOTTERY) 96.dp
                        else 0.dp                                                     // [12.n]
                    ),                                                                // [12.n]
                    verticalArrangement = Arrangement.spacedBy(25.dp)
                ) {
                    item { /* can be left empty */ }
                    itemsIndexed(campsiteList) { _, campsite ->
                        EntrantCampsiteCard(
                            campsite.name,
                            campsite.location,
                            campsite.maxOccupancy.toString(),
                            campsite.location,
                            if (campsite.averageRating != null)
                                {campsite.ratingText}
                            else
                                {"0.0"},
                            {controller.viewCampsite(campsite.id, navController)},
                            primaryGreenTextColor,
                            light,
                            light,
                            secondaryPurple,
                            tag = campsite.name + "Card",                                               // [14.n]
                            imageUrl = campsite.imageUrl, // see [32.a] in Citation.md
                            extraCompose = {                                                            // [14.n]
                                if (previousPage == Routes.ADD_EDIT_LOTTERY) {                          // [14.n]
                                    Checkbox(                                                           // [14.n]
                                        checked = campsite.id in selectedCampsiteIds,                   // [14.n]
                                        onCheckedChange = { isChecked ->                                // [14.n]
                                            if (isChecked) {                                            // [14.n]
                                                selectedCampsiteIds.add(campsite.id)                    // [14.n]
                                            } else {                                                    // [14.n]
                                                selectedCampsiteIds.remove(element = campsite.id)       // [14.n]
                                            }                                                           // [14.n]
                                            currentEntry?.savedStateHandle?.set(                        // [15.n]
                                                SearchResultsController.PENDING_CAMPSITE_SELECTION_KEY, // [15.n]
                                                ArrayList(selectedCampsiteIds)                          // [15.n]
                                            )                                                           // [15.n]
                                        },                                                              // [14.n]
                                        colors = CheckboxDefaults.colors(                               // [14.n]
                                            checkedColor = primaryTextColor,                            // [14.n]
                                            uncheckedColor = secondaryPurple,                           // [14.n]
                                            checkmarkColor = light,                                     // [14.n]
                                        ),                                                              // [14.n]
                                        modifier = Modifier.testTag("selectCampsite-${campsite.id}")    // [14.n]
                                    )                                                                   // [14.n]
                                }                                                                       // [14.n]
                            }                                                                           // [14.n]
                        ).Draw()
                    }
                    item { /* can be left empty */ }
                }

                if (previousPage == Routes.ADD_EDIT_LOTTERY) {
                    ExtendedFloatingActionButton(                                    // [12.n]
                        containerColor = primaryPurple,                              // [12.n]
                        contentColor = secondaryPurple,                              // [12.n]
                        shape = CircleShape,                                         // [12.n]
                        onClick = {                                                  // [12.n]
                            controller.onAddToSelection(navController, selectedCampsiteIds)             // [14.n]
                        },                                                           // [12.n]
                        icon = {                                                     // [12.n]
                            Icon(                                                    // [12.n]
                                imageVector = Icons.Filled.Add,                      // [12.n]
                                contentDescription = "Add selection",                // [12.n]
                            )                                                        // [12.n]
                        },                                                           // [12.n]
                        text = {                                                     // [12.n]
                            Text(                                                    // [12.n]
                                text = "Add lotteries",                              // [12.n]
                                fontWeight = FontWeight.Bold                         // [12.n]
                            )                                                        // [12.n]
                        },                                                           // [12.n]
                        modifier = Modifier                                          // [12.n]
                            .align(Alignment.BottomEnd)                              // [12.n]
                            .padding(20.dp)                                     // [12.n]
                            .testTag("onAdd")                                        // [12.n]
                    )                                                                // [12.n]
                }
            }
            Row {
                Footer(
                    navController = navController,
                    textColor = footerTextColor,
                    backgroundColor = footerBackgroundColor,
                    buttonColor = footerButtonColor,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun SearchResultsViewPreview() {
    val mp = SearchResultsView(Model())
    mp.campsiteList = List(2) {
        Campsite(
            name = "moderately long Site - $it",
            location = "Banff $it",
        )
    }
    CodeTheme {
        (
            mp.ShowScreen(rememberNavController())
        )
    }
}

@Preview(showBackground = true)
@Composable
fun CampsitesViewPreview() {
    val model = remember { Model() }                                            // [11.n]
    val mp = remember { SearchResultsView(model) }                              // [11.n]
    mp.campsiteList = List(2) {
        Campsite(
            name = "moderately long Site - $it",
            location = "Banff $it",
        )
    }
    val navController = rememberNavController()                                 // [11.n]
    val hasNavigated = remember { mutableStateOf(value = false) }               // [11.n]
    CodeTheme {
        NavHost(                                                                // [11.n]
            navController = navController,                                      // [11.n]
            startDestination = Routes.ADD_EDIT_LOTTERY,                         // [11.n]
        ) {                                                                     // [11.n]
            composable(Routes.ADD_EDIT_LOTTERY) {                               // [11.n]
                LaunchedEffect(key1 = Unit) {                                   // [11.n]
                    if (!hasNavigated.value) {                                  // [11.n]
                        hasNavigated.value = true                               // [11.n]
                        navController.navigate(Routes.SEARCH_RESULTS)           // [11.n]
                    }                                                           // [11.n]
                }                                                               // [11.n]
            }                                                                   // [11.n]
            composable(Routes.SEARCH_RESULTS) {                                 // [11.n]
                mp.ShowScreen(navController)                                    // [11.n]
            }                                                                   // [11.n]
        }                                                                       // [11.n]
    }
}