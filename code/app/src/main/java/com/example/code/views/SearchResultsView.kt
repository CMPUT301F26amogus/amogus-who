package com.example.code.views

import Model
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box                    // nat[12]
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues          // nat[12]
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize            // nat[12]
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Checkbox                      // nat[14]
import androidx.compose.material3.CheckboxDefaults              // nat[14]
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect                  // nat[11]
import androidx.compose.runtime.mutableStateListOf              // nat[14]
import androidx.compose.runtime.mutableStateOf                  // nat[11]
import androidx.compose.runtime.remember                        // nat[11]
import androidx.compose.ui.Alignment                            // nat[12]
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.code.Routes
import com.example.code.controllers.SearchResultsController
import com.example.code.model.Campsite
import com.example.code.ui.theme.CodeTheme
import androidx.navigation.compose.NavHost                      // nat[11]
import androidx.navigation.compose.composable                   // nat[11]

class SearchResultsView(model:Model): View() {
    var campsiteList: List<Campsite> = emptyList()

    override fun update(model: Model) {
        campsiteList = model.campsiteList
    }
    val controller = SearchResultsController(model)
    @Composable
    fun ShowScreen(navController: NavController) {
        val previousPage = navController.previousBackStackEntry?.destination?.route ?: ""
        val currentEntry = navController.currentBackStackEntry                                          // nat[15]
        val pendingSelection = currentEntry?.savedStateHandle                                           // nat[15]
            ?.get<ArrayList<String>>(SearchResultsController.PENDING_CAMPSITE_SELECTION_KEY)            // nat[15]
            ?: navController.previousBackStackEntry?.savedStateHandle                                   // nat[15]
                ?.get<ArrayList<String>>(SearchResultsController.PENDING_CAMPSITE_SELECTION_KEY)        // nat[15]
        val selectedCampsiteIds = remember(currentEntry) {                                              // nat[15]
            mutableStateListOf<String>().apply {                                                        // nat[15]
                addAll(pendingSelection.orEmpty())                                                      // nat[15]
            }                                                                                           // nat[15]
        }                                                                                               // nat[15]
        LaunchedEffect(currentEntry) {                                                                  // nat[15]
            val entry = currentEntry ?: return@LaunchedEffect                                           // nat[15]
            if (entry.savedStateHandle.get<ArrayList<String>>(                                          // nat[15]
                    SearchResultsController.PENDING_CAMPSITE_SELECTION_KEY                              // nat[15]
                ) == null && pendingSelection != null                                                   // nat[15]
            ) {                                                                                         // nat[15]
                entry.savedStateHandle[SearchResultsController.PENDING_CAMPSITE_SELECTION_KEY] =        // nat[15]
                    ArrayList(pendingSelection)                                                         // nat[15]
            }                                                                                           // nat[15]
            navController.previousBackStackEntry?.savedStateHandle?.remove<ArrayList<String>>(          // nat[15]
                SearchResultsController.PENDING_CAMPSITE_SELECTION_KEY                                  // nat[15]
            )                                                                                           // nat[15]
        }                                                                                               // nat[15]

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
            Box(                                                                      // nat[12]
                modifier = Modifier                                                   // nat[12]
                    .weight(1f)
                    .fillMaxWidth()                                                   // nat[12]
                    .background(color = backgroundColor),
            ){                                                                        // nat[12]
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize(),                                               // nat[12]
                    contentPadding = PaddingValues(                                   // nat[12]
                        bottom = if (previousPage == Routes.ADD_EDIT_LOTTERY) 96.dp
                        else 0.dp                                                     // nat[12]
                    ),                                                                // nat[12]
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
                            tag = campsite.name + "Card",                                               // nat[14]
                            imageUrl = campsite.imageUrl, // see [32.a] in Citation.md
                            extraCompose = {                                                            // nat[14]
                                if (previousPage == Routes.ADD_EDIT_LOTTERY) {                          // nat[14]
                                    Checkbox(                                                           // nat[14]
                                        checked = campsite.id in selectedCampsiteIds,                   // nat[14]
                                        onCheckedChange = { isChecked ->                                // nat[14]
                                            if (isChecked) {                                            // nat[14]
                                                selectedCampsiteIds.add(campsite.id)                    // nat[14]
                                            } else {                                                    // nat[14]
                                                selectedCampsiteIds.remove(element = campsite.id)       // nat[14]
                                            }                                                           // nat[14]
                                            currentEntry?.savedStateHandle?.set(                        // nat[15]
                                                SearchResultsController.PENDING_CAMPSITE_SELECTION_KEY, // nat[15]
                                                ArrayList(selectedCampsiteIds)                          // nat[15]
                                            )                                                           // nat[15]
                                        },                                                              // nat[14]
                                        colors = CheckboxDefaults.colors(                               // nat[14]
                                            checkedColor = primaryTextColor,                            // nat[14]
                                            uncheckedColor = secondaryPurple,                           // nat[14]
                                            checkmarkColor = light,                                     // nat[14]
                                        ),                                                              // nat[14]
                                        modifier = Modifier.testTag("selectCampsite-${campsite.id}")    // nat[14]
                                    )                                                                   // nat[14]
                                }                                                                       // nat[14]
                            }                                                                           // nat[14]
                        ).Draw()
                    }
                    item { /* can be left empty */ }
                }

                if (previousPage == Routes.ADD_EDIT_LOTTERY) {
                    ExtendedFloatingActionButton(                                    // nat[12]
                        containerColor = primaryPurple,                              // nat[12]
                        contentColor = secondaryPurple,                              // nat[12]
                        shape = CircleShape,                                         // nat[12]
                        onClick = {                                                  // nat[12]
                            controller.onAddToSelection(navController, selectedCampsiteIds)             // nat[14]
                        },                                                           // nat[12]
                        icon = {                                                     // nat[12]
                            Icon(                                                    // nat[12]
                                imageVector = Icons.Filled.Add,                      // nat[12]
                                contentDescription = "Add selection",                // nat[12]
                            )                                                        // nat[12]
                        },                                                           // nat[12]
                        text = {                                                     // nat[12]
                            Text(                                                    // nat[12]
                                text = "Add lotteries",                              // nat[12]
                                fontWeight = FontWeight.Bold                         // nat[12]
                            )                                                        // nat[12]
                        },                                                           // nat[12]
                        modifier = Modifier                                          // nat[12]
                            .align(Alignment.BottomEnd)                              // nat[12]
                            .padding(20.dp)                                     // nat[12]
                            .testTag("onAdd")                                        // nat[12]
                    )                                                                // nat[12]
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
    val model = remember { Model() }                                            // nat[11]
    val mp = remember { SearchResultsView(model) }                              // nat[11]
    mp.campsiteList = List(2) {
        Campsite(
            name = "moderately long Site - $it",
            location = "Banff $it",
        )
    }
    val navController = rememberNavController()                                 // nat[11]
    val hasNavigated = remember { mutableStateOf(value = false) }               // nat[11]
    CodeTheme {
        NavHost(                                                                // nat[11]
            navController = navController,                                      // nat[11]
            startDestination = Routes.ADD_EDIT_LOTTERY,                         // nat[11]
        ) {                                                                     // nat[11]
            composable(Routes.ADD_EDIT_LOTTERY) {                               // nat[11]
                LaunchedEffect(key1 = Unit) {                                   // nat[11]
                    if (!hasNavigated.value) {                                  // nat[11]
                        hasNavigated.value = true                               // nat[11]
                        navController.navigate(Routes.SEARCH_RESULTS)           // nat[11]
                    }                                                           // nat[11]
                }                                                               // nat[11]
            }                                                                   // nat[11]
            composable(Routes.SEARCH_RESULTS) {                                 // nat[11]
                mp.ShowScreen(navController)                                    // nat[11]
            }                                                                   // nat[11]
        }                                                                       // nat[11]
    }
}