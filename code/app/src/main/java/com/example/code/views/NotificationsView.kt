package com.example.code.views

import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavController
import View
import Model
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.example.code.model.Notification
import com.example.code.model.NotificationType
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.code.controllers.NotificationsController
import com.example.code.ui.theme.CodeTheme

/**
 * Displays the notifications that belong to the current user.
 *
 * When [model] is given, the screen loads the user's notifications through
 * [NotificationsController] when it opens. This is where reservation and
 * cancellation confirmations show up (US 01.05.01, 01.07.02).
 *
 * each notification is shown by its type: INFO is just text, LOTTERY_INVITE
 * also has Accept and Deny buttons
 *
 * @param model the app's model, or null to skip loading (used by the preview)
 * @param initialNotifications messages to show before anything is loaded (used by the preview)
 */
class NotificationsView(
    model: Model? = null,
    initialNotifications: List<Notification> = emptyList(),
) : View() {
    private val notifications = mutableStateListOf<Notification>().apply { addAll(initialNotifications) }
    private val controller = model?.let { NotificationsController(it) }

    private val bgColor = secondaryGreenColor
    private val headerbgColor = entrantHeaderBackgroundColor
    private val headerTextColor = entrantHeaderTextColor
    private val footerTextColor = entrantFooterTextColor
    private val footerbgColor = entrantFooterBackgroundColor
    private val footerButtonColor = entrantFooterButtonColor

    /**
     * Loads the current user's notifications, newest first, and shows their messages.
     *
     * Does nothing if there's no model. The query runs asynchronously, so [onResult]
     * is called with the messages once they arrive.
     *
     * @param onResult called with the loaded notifications
     */
    fun getMyNotifications(onResult: (List<Notification>) -> Unit = {}) {
        val c = controller ?: return
        c.onNotifications { loaded ->
            val shown = loaded.filter { it.content.isNotBlank() }
            notifications.clear()
            notifications.addAll(shown)
            onResult(shown)
        }
    }

    /** update
     * reloads the notifications when the model changes, like after an invite is answered
     *
     * @param model the model, passed in when it notifies its views
     */
    override fun update(model: Model) {
        getMyNotifications()
    }

    @Composable
    fun ShowScreen(navController: NavController) {
        LaunchedEffect(Unit) { getMyNotifications() }
        Column {
            Row {
                Header(
                    headerText = "Notifications",
                    backgroundColor = headerbgColor,
                    textColor = headerTextColor,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(bgColor)
            ) {
                if (notifications.isEmpty()) {
                    Text(
                        text = "No notifications",
                        color = gray,
                        fontSize = 18.sp,
                        modifier = Modifier.align(Alignment.Center),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("NotificationsList"),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(notifications, key = { it.id.ifBlank { it.content } }) { notification ->
                            NotificationRow(notification)
                        }
                    }
                }
            }
            Row {
                Footer(
                    navController = navController,
                    textColor = footerTextColor,
                    backgroundColor = footerbgColor,
                    buttonColor = footerButtonColor,
                )
            }
        }
    }

    @Composable
    private fun NotificationRow(notification: Notification) {
        var error by remember { mutableStateOf<String?>(null) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(light)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Notifications,
                    contentDescription = null,
                    tint = entrantHeaderBackgroundColor,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = notification.content,
                    color = textColor,
                    fontSize = 16.sp,
                )
            }
            // invites need an answer so they get buttons, the notification goes away once answered
            if (notification.type == NotificationType.LOTTERY_INVITE) {
                Spacer(modifier = Modifier.size(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ElevatedButton(
                        onClick = { controller?.onAcceptInvite(notification) { error = it } },
                        colors = ButtonDefaults.buttonColors(containerColor = primaryGreenColor),
                        modifier = Modifier.testTag("acceptInvite-${notification.id}"),
                    ) {
                        Text("Accept", color = textColor)
                    }
                    ElevatedButton(
                        onClick = { controller?.onDeclineInvite(notification) { error = it } },
                        colors = ButtonDefaults.buttonColors(containerColor = light),
                        modifier = Modifier.testTag("declineInvite-${notification.id}"),
                    ) {
                        Text("Deny", color = textColor)
                    }
                }
            }
            error?.let {
                Text(it, color = Color(0xffb3261e), fontSize = 14.sp)
            }
        }
    }

}

@Preview(showBackground = true)
@Composable
fun NotificationsViewPreview() {
    val nv = NotificationsView(
        initialNotifications = listOf(
            Notification(id = "1", content = "You won the lottery for Pine Ridge Campground!"),
            Notification(id = "2", content = "Your reservation at Lakeview Site 12 is confirmed."),
            Notification(
                id = "3",
                content = "You have been invited to add your campsite to a lottery.",
                type = NotificationType.LOTTERY_INVITE,
            ),
            Notification(id = "4", content = "Your reservation at Banff Tunnel Mountain was cancelled."),
        )
    )
    CodeTheme {
        nv.ShowScreen(rememberNavController())
    }
}