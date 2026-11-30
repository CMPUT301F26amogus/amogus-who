package com.example.code.views

import Model
import android.widget.Toast
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.code.controllers.AdminCampsiteRow
import com.example.code.controllers.AdminController
import com.example.code.model.Campsite

class AdminCampsiteView(model: Model): AdminListView() {
    private val controller = AdminController(model)
    private val rows = mutableStateListOf<AdminCampsiteRow>()
    private var loading by mutableStateOf(true)
    private var pendingDelete by mutableStateOf<AdminCampsiteRow?>(null)

    @Composable
    fun ShowScreen(navController: NavController) {
        val context = LocalContext.current
        val search = remember { TextFieldState() }

        LaunchedEffect(Unit) {
            loading =true
            controller.loadCampsites { list ->
                rows.clear()
                rows.addAll(list)
                loading = false
            }
        }

        pendingDelete?.let { row ->
            ConfirmDeleteDialog(
                title = "Remove the Campsite?",
                message = "${row.campsite.name} will be removed with its availability, ratings, images and lottery. "+
                "Anyone with an active reservation there is told it was cancelled.",
                onConfirm = {
                    pendingDelete = null
                    controller.deleteCampsite(row) { ok, error ->
                        if (ok) {
                            rows.remove(row)
                            Toast.makeText(context, "Campsite removed", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, error?: "Couldn't remove campsite", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onDismiss = { pendingDelete = null }
            )
        }

        val query = search.text.toString().trim()
        val shown = rows.filter {
            query.isBlank() ||
                    it.campsite.name.contains(query, ignoreCase = true) ||
                    it.campsite.location.contains(query, ignoreCase = true) ||
                    it.ownerName.contains(query, ignoreCase = true)
        }

        AdminScreen(
            navController = navController,
            title = "Campsites",
            search = search,
            loading = loading,
            isEmpty = shown.isEmpty(),
            emptyText = "No campsites found"
        ) {
            items(shown) { row ->
                AdminRow(
                    onClick = { controller.openCampsite(row.campsite.id, navController) },
                    onDelete = { pendingDelete = row }
                ) {
                    Text(row.campsite.name, fontSize = 18.sp)
                    Text("${row.campsite.location} · owner: ${row.ownerName}", fontSize = 14.sp)
                    Text(
                        "Up to ${row.campsite.maxOccupancy} guests · \$" +
                                "%.2f".format(row.campsite.pricePerNight) + " per night · " + row.campsite.ratingText,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }

}