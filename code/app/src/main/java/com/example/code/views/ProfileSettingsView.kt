package com.example.code.views

import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import View
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import Model
import com.example.code.controllers.ProfileSettingsController

class ProfileSettingsView(M: Model): View() {

    private var screenColors by mutableStateOf(roleColorsFor(null))                                           // nat[18]
    var oldName: String =""
    var oldEmail: String = ""
    var oldNumber: String = ""
    var oldNotifications = true
    // link to their profile picture, state so the picture shows as soon as its uploaded (US 01.08.02)
    var pictureUrl by mutableStateOf<String?>(null)

    override fun update(model: Model) {
        model.getUserObj { result ->
            screenColors = roleColorsFor(result)                                                              // nat[18]
            if (result != null) {
                oldName = result.name
                oldEmail = result.email.toString()
                oldNumber = result.phone.toString()
                oldNotifications = result.notificationsEnabled
                pictureUrl = result.profileImageUrl?.takeIf { it.isNotBlank() }
            }
        }
    }

    private var controller = ProfileSettingsController(M)
    @Composable
    public fun ShowScreen(navController: NavController) {
        val context = LocalContext.current
        var name by remember { mutableStateOf(oldName) }
        var email by remember { mutableStateOf(oldEmail) }
        var number by remember { mutableStateOf(oldNumber) }
        var notifications by remember { mutableStateOf(oldNotifications) }
        // what happened with the picture, like "Picture updated"
        var pictureMessage by remember { mutableStateOf<String?>(null) }
        // androids photo picker, no permissions needed (US 01.08.02)
        val pickPicture = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) pictureMessage = "Uploading..."
            controller.onChangePicture(uri) { pictureMessage = it }
        }
        // start the toggle at the user's saved setting
        LaunchedEffect(Unit) {
            controller.loadNotificationsEnabled { notifications = it }
        }
        Column() {
            Row() {
                Header(
                    headerText = "Profile Settings",
                    backgroundColor = screenColors.headerBackground,                                          // nat[18]
                    textColor = screenColors.headerText,                                                      // nat[18]
                )
            }
            // scrolls so Delete Profile stays reachable on short screens, the picture buttons and message take room
            Column(modifier = Modifier.fillMaxWidth().weight(1f).background(screenColors.bodyBackground)      // nat[18]
                .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally){
                Spacer(modifier = Modifier.height(10.dp))
                val picture = pictureUrl
                if (picture != null) {
                    AsyncImage(
                        model = picture,
                        contentDescription = "Profile picture",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(120.dp).clip(CircleShape).testTag("profilePicture"),
                    )
                } else {
                    Box(
                        Modifier.size(120.dp).background(entrantHeaderTextColor, shape = CircleShape)
                            .testTag("noProfilePicture")
                    )
                }
                Row {
                    ElevatedButton(
                        onClick = {
                            pickPicture.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = primaryPurple),
                        modifier = Modifier.width(160.dp).height(60.dp).testTag("changePicture"),
                    ) {
                        Text(text = if (picture == null) "Add Picture" else "Change Picture", color = Color(0xff40139a))
                    }
                    // theres only something to remove once they have a picture
                    if (picture != null) {
                        Spacer(modifier = Modifier.width(10.dp))
                        ElevatedButton(
                            onClick = { controller.onRemovePicture { pictureMessage = it } },
                            colors = ButtonDefaults.buttonColors(containerColor = primaryPurple),
                            modifier = Modifier.width(160.dp).height(60.dp).testTag("removePicture"),
                        ) {
                            Text(text = "Remove Picture", color = Color(0xff40139a))
                        }
                    }
                }
                pictureMessage?.let {
                    Text(it, color = textColor, modifier = Modifier.testTag("pictureMessage"))
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.padding(horizontal = 20.dp).background(color = creamBG)
                    .padding(20.dp).width(280.dp)) {
                    TextField(
                        value = name,
                        onValueChange = {
                            name = it
                        },
                        label = {
                            Text("Full Name")
                        },
                        modifier = Modifier.width(220.dp)
                    )
                    Text("Confirm",modifier = Modifier.padding(vertical = 15.dp, horizontal = 5.dp).clickable(
                        enabled = true,
                        onClick = {
                            controller.updateProfile(name = name, email = email, number = number)
                        }), color = textColor)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.padding(horizontal = 20.dp).background(color = creamBG)
                    .padding(20.dp).width(280.dp)) {
                    TextField(
                        value = email,
                        onValueChange = {
                            email = it
                        },
                        label = {
                            Text("email@example.com")
                        },
                        modifier = Modifier.width(220.dp)
                    )
                    Text("Confirm",modifier = Modifier.padding(vertical = 15.dp, horizontal = 5.dp).clickable(
                        enabled = true,
                        onClick = {
                            controller.updateProfile(name = name, email = email, number = number)
                        }), color = textColor)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.padding(horizontal = 20.dp).background(color = creamBG)
                    .padding(20.dp).width(280.dp)) {
                    TextField(
                        value = number,
                        onValueChange = {
                            number = it
                        },
                        label = {
                            Text("(555)-555-5555")
                        },
                        modifier = Modifier.width(220.dp)
                    )
                    Text("Confirm",modifier = Modifier.padding(vertical = 15.dp, horizontal = 5.dp).clickable(
                        enabled = true,
                        onClick = {
                            controller.updateProfile(name = name, email = email, number = number)
                        }), color = textColor)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.background(color = creamBG).padding(20.dp).width(290.dp)){
                    Text("Allow Notifications?",modifier = Modifier.padding(horizontal = 20.dp)
                        , color = textColor,
                        fontWeight = FontWeight.Bold)
                    if (notifications) {
                        Text(
                            "No",
                            modifier = Modifier.testTag("notificationsNo").clickable(
                                enabled = true,
                                onClick = {
                                    notifications = false
                                    controller.setNotificationsEnabled(false)
                                })
                            ,
                            color = textColor,
                            fontSize = 17.sp
                        )
                        Text(" | ",modifier = Modifier.padding(horizontal = 11.dp),
                            fontWeight = FontWeight.Bold,
                            fontSize = 25.sp)
                        Box(
                            modifier = Modifier.width(30.dp).height(30.dp).border(
                                width = 1.dp,
                                color = dark,
                                shape = RectangleShape)
                        ) {
                            Text(
                                "Yes",
                                color = textColor,
                                fontSize = 17.sp
                            )
                        }
                    }else{
                        Box(
                            modifier = Modifier.width(30.dp).height(30.dp).border(
                                width = 1.dp,
                                color = dark,
                                shape = RectangleShape,
                            )
                        ) {
                            Text(
                                "No",
                                color = textColor,
                                fontSize = 17.sp
                            )
                        }
                        Text(" | ",modifier = Modifier.padding(horizontal = 11.dp),
                            fontWeight = FontWeight.Bold,
                            fontSize = 25.sp)
                        Text(
                            "Yes",
                            modifier = Modifier.testTag("notificationsYes").clickable(
                                enabled = true,
                                onClick = {
                                    notifications = true
                                    controller.setNotificationsEnabled(true)
                                }),
                            color = textColor,
                            fontSize = 17.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                ElevatedButton(
                    onClick = {
                        controller.deleteProfile(navController) { message ->
                            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xfffad2cc)),
                    modifier = Modifier.width(140.dp),
                ) {
                    Text(text = "Delete Profile", color = Color(0xff2a2828))
                }
            }
            Row() {
                Footer(
                    navController = navController,
                    textColor = screenColors.footerText,                                                      // nat[18]
                    backgroundColor = screenColors.footerBackground,                                          // nat[18]
                    buttonColor = screenColors.footerButton,                                                  // nat[18]
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun ProfileSettingsViewPreview() {
    val M = Model()
    val mp = ProfileSettingsView(M)
    mp.ShowScreen(rememberNavController())
}