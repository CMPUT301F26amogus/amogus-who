package com.example.code.views

import View
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController

/**
 * Provides reusable UI components for administrator list screens.
 *
 * This abstract view contains shared composable functions for displaying
 * an admin screen with a header, search field, list content, and footer.
 * It also provides reusable list rows and a confirmation dialog for
 * destructive actions such as deleting an item.
 *
 * Other admin list views can inherit from this class to maintain a
 * consistent layout and appearance.
 */
abstract class AdminListView: View() {

    /**
     * Displays the common layout for an administrator list screen.
     *
     * The screen consists of:
     * - A header displaying the provided title.
     * - A search field that uses the supplied [TextFieldState].
     * - A scrollable list that displays loading or empty-state text when
     *   appropriate, followed by the supplied list content.
     * - A footer containing the administrator navigation controls.
     *
     * The list content is provided through a [LazyListScope] receiver,
     * allowing subclasses to define their own list items.
     *
     * @param navController Navigation controller passed to the footer
     * for handling navigation.
     * @param title Title displayed in the screen header.
     * @param search State of the search text field.
     * @param loading Whether the screen is currently loading its data.
     * @param isEmpty Whether the displayed list contains no items.
     * @param emptyText Message displayed when the list is empty and
     * loading is complete.
     * @param content Composable lazy-list content supplied by the
     * subclass to display the screen's items.
     */
    @Composable
    protected fun AdminScreen(
        navController: NavController,
        title: String,
        search: TextFieldState,
        loading: Boolean,
        isEmpty: Boolean,
        emptyText: String,
        content: LazyListScope.() -> Unit,
    ) {
        Column {
            Header(
                headerText = title,
                backgroundColor = adminHeaderBackgroundColor,
                textColor = adminHeaderTextColor,
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(secondaryGreenColor)
            ) {
                TextField(
                    state = search,
                    label = { Text("Search") },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp)
                ) {
                    if (loading) {
                        item { Text("Loading...") }
                    } else if (isEmpty) {
                        item { Text(emptyText) }
                    }
                    content()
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

    /**
     * Displays a single row in an administrator list.
     *
     * The row contains a details section on the left and a Delete button
     * on the right. If [onClick] is provided, the details section becomes
     * clickable and invokes that callback when selected. The Delete button
     * invokes [onDelete] and can be disabled using [deleteEnabled].
     *
     * The supplied [details] content is displayed inside a [Column],
     * allowing callers to provide multiple pieces of information about
     * the item.
     *
     * @param onClick Optional callback invoked when the details section
     * is clicked. If null, the details section is not clickable.
     * @param deleteEnabled Whether the Delete button is enabled.
     * @param onDelete Callback invoked when the Delete button is clicked.
     * @param details Composable content displayed in the details section
     * of the row.
     */
    @Composable
    protected fun AdminRow(
        onClick: (() -> Unit)? = null,
        deleteEnabled: Boolean = true,
        onDelete: () -> Unit,
        details: @Composable ColumnScope.() -> Unit,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
                content = details
            )
            Button(onClick = onDelete, enabled = deleteEnabled) { Text("Delete") }
        }
        Spacer(Modifier.height(10.dp))
    }

    /**
     * Displays a confirmation dialog before performing a deletion.
     *
     * The dialog displays the supplied title and message, along with
     * Delete and Cancel buttons. Selecting Delete invokes [onConfirm].
     * Selecting Cancel or dismissing the dialog invokes [onDismiss].
     *
     * This allows the calling screen to request confirmation before
     * performing an action that cannot easily be undone.
     *
     * @param title Title displayed at the top of the dialog.
     * @param message Explanation of the action being confirmed.
     * @param onConfirm Callback invoked when the user confirms deletion.
     * @param onDismiss Callback invoked when the user cancels or dismisses
     * the dialog.
     */
    @Composable
    protected fun ConfirmDeleteDialog(
        title: String,
        message: String,
        onConfirm: () -> Unit,
        onDismiss: () -> Unit,
    ) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(title) },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = onConfirm) { Text("Delete") } },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        )
    }
}