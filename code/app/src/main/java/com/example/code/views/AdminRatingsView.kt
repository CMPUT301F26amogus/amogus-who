package com.example.code.views

import Model
import View
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.code.controllers.AdminRatingsController
import com.example.code.controllers.RatingRow

//See [20] in nat_citation.md
/**
 * Displays the administrator's rating and review management screen.
 *
 * This view retrieves all campsite ratings through [AdminRatingsController]
 * and displays them in a scrollable list. Administrators can inspect the
 * campsite name, rater, star score, review title, and review text.
 *
 * The view also allows administrators to delete ratings and their associated
 * reviews after confirming the deletion.
 *
 * The displayed list, loading status, and pending deletion are maintained
 * using Compose observable state.
 *
 * @param model The model used by [AdminRatingsController] to retrieve
 * and delete campsite ratings.
 */
class AdminRatingsView(model: Model) : View() {
    private val controller = AdminRatingsController(model)
    private val rows = mutableStateListOf<RatingRow>()
    private var loading by mutableStateOf(true)
    private var pendingDelete by mutableStateOf<RatingRow?>(null)

    /**
     * Composes and displays the administrator's ratings management screen.
     *
     * When the screen enters composition, it loads the ratings through
     * the controller. The existing list is cleared and replaced with the
     * retrieved results, and the loading state is updated when retrieval
     * completes.
     *
     * If an administrator selects a rating for deletion, an AlertDialog
     * displays the rater's name, rating score, and campsite name before
     * allowing the deletion to proceed.
     *
     * When deletion is confirmed, the controller attempts to delete the
     * selected rating. If successful, the rating is removed from the
     * displayed list and a success Toast is shown. If deletion fails,
     * an error Toast displays the returned error message or a fallback
     * message.
     *
     * The screen displays a loading message while ratings are being
     * retrieved and a "No ratings yet" message when the list is empty.
     * Otherwise, each rating is displayed with its campsite name, rater,
     * star score, optional review title, and optional review text.
     *
     * Each rating has a Delete button that selects it for deletion
     * confirmation. The screen also displays the shared admin header
     * and footer.
     *
     * @param navController Navigation controller passed to the admin
     * footer for handling navigation.
     */
    @Composable
    fun ShowScreen(navController: NavController) {
        val context = LocalContext.current

        // Reload whenever the screen opens so new ratings show up
        LaunchedEffect(Unit) {
            loading = true
            controller.load { list ->
                rows.clear()
                rows.addAll(list)
                loading = false
            }
        }

        // Ask before deleting, it can't be undone
        pendingDelete?.let { row ->
            AlertDialog(
                onDismissRequest = { pendingDelete = null },
                title = { Text("Delete this rating?") },
                text = { Text("${row.raterName}'s ${row.score}-star rating of ${row.campsiteName}, and its review, will be removed.") },
                confirmButton = {
                    TextButton(onClick = {
                        pendingDelete = null
                        controller.delete(row) { ok, error ->
                            if (ok) {
                                rows.remove(row)
                                Toast.makeText(context, "Rating deleted", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, error ?: "Couldn't delete the rating", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }) { Text("Delete") }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
                },
            )
        }

        Column {
            Header(
                headerText = "Ratings",
                backgroundColor = adminHeaderBackgroundColor,
                textColor = adminHeaderTextColor,
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(primaryGreenColor)
                    .padding(16.dp)
            ) {
                if (loading) {
                    item { Text("Loading ratings...") }
                } else if (rows.isEmpty()) {
                    item { Text("No ratings yet") }
                }
                items(count = rows.size) { index ->
                    val row = rows.getOrNull(index) ?: return@items
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape = RoundedCornerShape(6.dp))
                            .background(Color.White)
                            .padding(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(row.campsiteName, fontSize = 18.sp)
                            Text("by ${row.raterName}", fontSize = 14.sp)
                            Text("★".repeat(row.score) + "☆".repeat(5 - row.score), fontSize = 22.sp, color = Color(0xFFF5B301))
                            if (row.title.isNotBlank()) Text(row.title, fontSize = 15.sp)
                            if (row.review.isNotBlank()) Text(row.review, fontSize = 14.sp)
                        }
                        FloatingActionButton(
                            containerColor = dangerousActionColor,
                            contentColor = primaryTextColor,
                            shape = CircleShape,
                            onClick = {
                                pendingDelete = row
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
                    Spacer(Modifier.height(10.dp))
                }
            }
            Footer(
                navController = navController,
                textColor = adminFooterTextColor,
                backgroundColor = adminFooterBackgroundColor,
                buttonColor = adminFooterButtonColor,
            )
        }
    }
}