package com.example.code.views

import Model
import View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.example.code.controllers.NotificationLogsController
import com.example.code.model.Notification
import com.example.code.model.NotificationLog
import com.example.code.model.NotificationType
import com.example.code.ui.theme.CodeTheme
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

// see [22.a] in Citation.md
/**
 * the admins log of every notification the app sent (US 03.08.01)
 *
 * search by recipient or campsite, filter by type with the chips and each row says
 * who got it and if it was delivered or held back because they turned notifications off
 *
 * @param model the model to load the log from
 */
class NotificationLogsView(model: Model) : View() {
    val controller = NotificationLogsController(model)

    // every row, filtering happens on the screen so the chips and search dont reload anything
    val logs = mutableStateListOf<NotificationLog>()

    // false until the first load answers so the screen can say its loading instead of empty
    var loaded by mutableStateOf(false)

    private val chipSelected = Color(0xff033131)
    private val bellBackground = Color(0xffcae99d)
    private val typePill = Color(0xffdde3dc)
    private val deliveredPill = Color(0xffc5e8a5)
    private val notSentPill = Color(0xfffad2cc)
    private val notSentText = Color(0xff8c1d18)

    // loads the log fresh every time the screen opens
    private fun loadLogs() {
        controller.onLogs {
            logs.clear()
            logs.addAll(it)
            loaded = true
        }
    }

    @Composable
    fun ShowScreen(navController: NavController) {
        var query by remember { mutableStateOf("") }
        // null is the All chip
        var type by remember { mutableStateOf<NotificationType?>(null) }

        LaunchedEffect(Unit) { loadLogs() }

        val sections = controller.sections(controller.filter(logs, type, query))

        Column {
            Row {
                Header(
                    headerText = "Notification Logs",
                    backgroundColor = adminHeaderBackgroundColor,
                    textColor = adminHeaderTextColor,
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(primaryGreenColor),
            ) {
                SearchBox(query) { query = it }
                TypeChips(type) { type = it }
                Box(modifier = Modifier.fillMaxSize()) {
                    if (sections.isEmpty()) {
                        Text(
                            text = when {
                                !loaded -> "Loading notifications..."
                                logs.isEmpty() -> "No notifications have been sent"
                                else -> "No notifications match"
                            },
                            color = primaryGreenTextColor,
                            fontSize = 16.sp,
                            modifier = Modifier.align(Alignment.Center).testTag("noLogs"),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize().testTag("notificationLogList"),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            // no keys since older notifications can have a blank or repeated id
                            sections.forEach { (title, rows) ->
                                item {
                                    Text(
                                        text = title.uppercase(),
                                        color = primaryGreenTextColor,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 6.dp).testTag("logSection-$title"),
                                    )
                                }
                                items(rows) { LogRow(it) }
                            }
                        }
                    }
                }
            }
            Row {
                Footer(
                    navController = navController,
                    textColor = adminFooterTextColor,
                    backgroundColor = adminFooterBackgroundColor,
                    buttonColor = adminFooterButtonColor,
                )
            }
        }
    }

    // the rounded search bar at the top, the x clears it
    @Composable
    private fun SearchBox(query: String, onChange: (String) -> Unit) {
        TextField(
            value = query,
            onValueChange = onChange,
            singleLine = true,
            placeholder = { Text("Search recipient or campsite") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onChange("") }, modifier = Modifier.testTag("clearLogSearch")) {
                        Icon(Icons.Outlined.Clear, contentDescription = "Clear search")
                    }
                }
            },
            shape = RoundedCornerShape(28.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color(0xffece6f0),
                unfocusedContainerColor = Color(0xffece6f0),
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 14.dp)
                .testTag("logSearch"),
        )
    }

    // all plus one chip per type, picking one shows only that type
    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun TypeChips(selected: NotificationType?, onPick: (NotificationType?) -> Unit) {
        // info is the untyped fallback, mostly old notifications, so it doesnt get a chip
        val choices = listOf<NotificationType?>(null) + NotificationType.entries.filter { it != NotificationType.INFO }
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            choices.forEach { choice ->
                val label = choice?.label ?: "All"
                FilterChip(
                    selected = choice == selected,
                    onClick = { onPick(choice) },
                    label = { Text(label, fontWeight = FontWeight.Medium) },
                    shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = light,
                        labelColor = primaryGreenTextColor,
                        selectedContainerColor = chipSelected,
                        selectedLabelColor = Color.White,
                    ),
                    modifier = Modifier.testTag("logFilter-$label"),
                )
            }
        }
    }

    // one notification with the bell, what it said, who got it and the type and status pills
    @Composable
    private fun LogRow(log: NotificationLog) {
        val notification = log.notification
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(light)
                .padding(12.dp)
                .testTag("logRow-${notification.id}"),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier.size(36.dp).clip(CircleShape).background(bellBackground),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Notifications, contentDescription = null, tint = primaryGreenTextColor, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        text = notification.content,
                        color = primaryGreenTextColor,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(controller.timeLabel(log), color = primaryGreenTextColor, fontSize = 12.sp)
                }
                // the campsite only shows when theres one to show
                val to = listOf(log.recipientName, log.about).filter { it.isNotBlank() }.joinToString(" · ")
                Text("To: $to", color = primaryTextColor, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.size(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill(notification.type.label, typePill, primaryTextColor)
                    if (notification.delivered) {
                        Pill(controller.status(log), deliveredPill, primaryGreenTextColor, "logStatus-${notification.id}")
                    } else {
                        Pill(controller.status(log), notSentPill, notSentText, "logStatus-${notification.id}")
                    }
                }
            }
        }
    }

    // the small rounded tags under a row
    @Composable
    private fun Pill(text: String, background: Color, textColor: Color, tag: String = "") {
        Text(
            text = text,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(background)
                .padding(horizontal = 8.dp, vertical = 2.dp)
                .testTag(tag),
        )
    }
}

@Preview(showBackground = true)
@Composable
fun NotificationLogsViewPreview() {
    val view = NotificationLogsView(Model())
    val now = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS)
    fun at(time: LocalDateTime) = time.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
    view.logs.addAll(
        listOf(
            NotificationLog(Notification(id = "1", content = "New message about Pine Ridge Site 12: see you friday", timestamp = at(now), type = NotificationType.MESSAGE), "Alex John", "Pine Ridge Site 12"),
            NotificationLog(Notification(id = "2", content = "You won the lottery, you can book your dates now", timestamp = at(now.minusHours(3)), type = NotificationType.LOTTERY), "Bob Bob", "Summer Lottery"),
            NotificationLog(Notification(id = "3", content = "You were not selected in the lottery this time", timestamp = at(now.minusHours(3)), type = NotificationType.LOTTERY, delivered = false), "Barney Cole", "Summer Lottery"),
            NotificationLog(Notification(id = "4", content = "Your reservation at Birch Hollow from 2026-12-01 to 2026-12-03 was cancelled", timestamp = at(now.minusDays(9)), type = NotificationType.CANCELLATION), "John Guy", "Birch Hollow"),
        )
    )
    view.loaded = true
    CodeTheme {
        view.ShowScreen(rememberNavController())
    }
}
