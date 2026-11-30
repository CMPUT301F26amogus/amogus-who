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

abstract class AdminListView: View() {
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

    /** one row: the details on the left (tap them to open) and a Delete button on the right */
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

    /** asks before deleting, none of these can be undone */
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