package com.example.code.views

import Model
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.code.controllers.OwnerCampsiteListController
import com.example.code.model.Campsite


/**
 *  OwnerCampsiteListView: the view for the owner to see their campsites
 *
 */
class OwnerCampsiteListView(private val model: Model) : View() {
   val controller = OwnerCampsiteListController(model)
    // modify to pull real list from model

    // state so the list shows up when it finishes loading even if the screen is already open, see [32.a] in Citation.md
    // campsites count as equal when their ids match so a reload with a new photo or name would look unchanged,
    // never equal makes every reload redraw
    var campsites : List<Campsite> by mutableStateOf(emptyList(), neverEqualPolicy())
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
                        OwnerCampsiteCard(
                            title = c.name,
                            subtitle = c.location,
                            rating = if (c.averageRating != null) {
                                c.averageRating.toString()
                            } else {
                                "0.00"
                            },
                            onDetail = { controller.onCampsiteDetails(navController, c.id) },
                            onEdit = { controller.onEditCampsite(navController, c.id) },
                            colourPrimary = cardPrimary,
                            colourSecondary = cardAccent,
                            colourTitleText = primaryGreenTextColor,
                            colourActionText = secondaryPurple,
                            tag = "Card",
                            imageUrl = c.imageUrl, // see [32.a] in Citation.md
                        ).Draw()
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

}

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