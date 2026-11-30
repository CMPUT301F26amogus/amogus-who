package com.example.code.views

import Model
import View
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Search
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
import com.example.code.controllers.MessageLogsController
import com.example.code.model.Message
import com.example.code.model.MessageLog
import com.example.code.ui.theme.CodeTheme
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * the admins log of every message a campsite owner sent to an entrant who reserved
 * their campsite (US 03.12.01), laid out like the notification logs
 *
 * search by owner, camper, campsite or what was said, each row says who sent it to who
 *
 * @param model the model to load the log from
 */
class MessageLogsView(model: Model) : View() {
    val controller = MessageLogsController(model)

    // every row, searching happens on the screen so typing doesnt reload anything
    val logs = mutableStateListOf<MessageLog>()

    // false until the first load answers so the screen can say its loading instead of empty
    var loaded by mutableStateOf(false)

    private val iconBackground = Color(0xffcae99d)

    // loads the log fresh every time the screen opens, like the notification logs
    private fun loadLogs() {
        controller.onLogs {
            logs.clear()
            logs.addAll(it)
            loaded = true
        }
    }

    @Composable
    fun ShowScreen(navController: NavController) {
        var query by remember { mutableStateOf(controller.startingSearch()) }

        LaunchedEffect(Unit) { loadLogs() }

        val sections = controller.sections(controller.filter(logs, query))

        Column {
            Row {
                Header(
                    headerText = "Message Logs",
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
                Box(modifier = Modifier.fillMaxSize()) {
                    if (sections.isEmpty()) {
                        Text(
                            text = when {
                                !loaded -> "Loading messages..."
                                logs.isEmpty() -> "No owner has messaged an entrant yet"
                                else -> "No messages match"
                            },
                            color = primaryGreenTextColor,
                            fontSize = 16.sp,
                            modifier = Modifier.align(Alignment.Center).testTag("noMessageLogs"),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize().testTag("messageLogList"),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            sections.forEach { (title, rows) ->
                                item {
                                    Text(
                                        text = title.uppercase(),
                                        color = primaryGreenTextColor,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 6.dp).testTag("messageLogSection-$title"),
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
            placeholder = { Text("Search owner, camper, campsite or message") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onChange("") }, modifier = Modifier.testTag("clearMessageLogSearch")) {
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
                .testTag("messageLogSearch"),
        )
    }

    // one message with what it said, who sent it to who, which campsite, and when
    @Composable
    private fun LogRow(log: MessageLog) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(light)
                .padding(12.dp)
                .testTag("messageLogRow-${log.message.id}"),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier.size(36.dp).clip(CircleShape).background(iconBackground),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Email, contentDescription = null, tint = primaryGreenTextColor, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        text = log.message.contents,
                        color = primaryGreenTextColor,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(controller.timeLabel(log), color = primaryGreenTextColor, fontSize = 12.sp)
                }
                Text(
                    "From: ${log.ownerName} (owner)",
                    color = primaryTextColor,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "To: ${log.entrantName} (camper)",
                    color = primaryTextColor,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (log.campsiteName.isNotBlank()) {
                    Text(
                        "Campsite: ${log.campsiteName}",
                        color = primaryTextColor,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun MessageLogsViewPreview() {
    val view = MessageLogsView(Model())
    val now = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS)
    fun at(time: LocalDateTime) = time.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
    view.logs.addAll(
        listOf(
            MessageLog(Message(id = "1", contents = "Check in is from noon, see you friday", timestamp = at(now)), "Olivia Owner", "Ethan Entrant", "Pine Ridge Site 12"),
            MessageLog(Message(id = "2", contents = "Theres firewood by the fire pit", timestamp = at(now.minusDays(3))), "Olivia Owner", "Maya Camper", "Birch Hollow"),
        )
    )
    view.loaded = true
    CodeTheme {
        view.ShowScreen(rememberNavController())
    }
}
