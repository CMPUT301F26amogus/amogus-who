package com.example.code.views

import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import View
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import Model
import com.example.code.controllers.ProfileSettingsController

/**
 * the signed in users own profile, their picture, details, notifications and deleting it
 * (US 01.07.03 01.08.01 01.08.02 01.10.01)
 *
 * @param M the model the profile is loaded from and saved to
 */
class ProfileSettingsView(M: Model): View() {

    private var screenColors by mutableStateOf(roleColorsFor(null))                                           // [18.n]
    var oldName: String =""
    var oldEmail: String = ""
    var oldNumber: String = ""
    var oldNotifications = true
    // link to their profile picture, state so the picture shows as soon as its uploaded (US 01.08.02)
    var pictureUrl by mutableStateOf<String?>(null)

    // the grey the text boxes are filled with, same as the search page
    private val fieldColor = Color(0xffece6f0)
    private val deleteColor = Color(0xffb3261e)

    override fun update(model: Model) {
        model.getUserObj { result ->
            screenColors = roleColorsFor(result)                                                              // [18.n]
            if (result != null) {
                oldName = result.name
                // a missing email or phone is null, so dont show or save the word null
                oldEmail = result.email ?: ""
                oldNumber = result.phone ?: ""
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
        // shown under the details once they're saved
        var savedMessage by remember { mutableStateOf<String?>(null) }
        // deleting cant be undone so it asks first
        var confirmDelete by remember { mutableStateOf(false) }
        // androids photo picker, no permissions needed (US 01.08.02)
        val pickPicture = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) pictureMessage = "Uploading..."
            controller.onChangePicture(uri) { pictureMessage = it }
        }
        // start the toggle at the user's saved setting
        LaunchedEffect(Unit) {
            controller.loadNotificationsEnabled { notifications = it }
        }
        Column {
            Header(
                headerText = "Profile Settings",
                backgroundColor = screenColors.headerBackground,                                              // [18.n]
                textColor = screenColors.headerText,                                                          // [18.n]
            )
            // scrolls so Delete Profile stays reachable on short screens
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(screenColors.bodyBackground)                                                  // [18.n]
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // the picture with the name under it
                Card {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val picture = pictureUrl
                        if (picture != null) {
                            AsyncImage(
                                model = picture,
                                contentDescription = "Profile picture",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(120.dp).clip(CircleShape).testTag("profilePicture"),
                            )
                        } else {
                            // the first letter of their name until they add a picture
                            Box(
                                modifier = Modifier
                                    .size(120.dp)
                                    .background(secondaryGreenColor, CircleShape)
                                    .testTag("noProfilePicture"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = oldName.trim().take(1).uppercase(),
                                    fontSize = 48.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = primaryGreenTextColor,
                                )
                            }
                        }
                        Text(
                            text = oldName.ifBlank { "Your profile" },
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryGreenTextColor,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    pickPicture.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = primaryGreenTextColor),
                                modifier = Modifier.testTag("changePicture"),
                            ) {
                                Text(if (picture == null) "Add Picture" else "Change Picture")
                            }
                            // theres only something to remove once they have a picture
                            if (picture != null) {
                                OutlinedButton(
                                    onClick = { controller.onRemovePicture { pictureMessage = it } },
                                    modifier = Modifier.testTag("removePicture"),
                                ) {
                                    Text("Remove Picture", color = secondaryPurple)
                                }
                            }
                        }
                        pictureMessage?.let {
                            Text(it, color = textColor, fontSize = 14.sp, modifier = Modifier.testTag("pictureMessage"))
                        }
                    }
                }

                // name, email and phone with one save button
                Card {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CardTitle("Your details")
                        RoundedField(name, { name = it; savedMessage = null }, "Full name", Icons.Outlined.Person, "profileName")
                        RoundedField(
                            email, { email = it; savedMessage = null }, "Email", Icons.Outlined.Email, "profileEmail",
                            KeyboardOptions(keyboardType = KeyboardType.Email),
                        )
                        RoundedField(
                            number, { number = it; savedMessage = null }, "Phone number", Icons.Outlined.Phone, "profilePhone",
                            KeyboardOptions(keyboardType = KeyboardType.Phone),
                        )
                        Button(
                            onClick = {
                                controller.updateProfile(name = name.trim(), email = email.trim(), number = number.trim())
                                savedMessage = "Changes saved"
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = primaryGreenTextColor),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("saveProfile"),
                        ) {
                            Text("Save changes", fontWeight = FontWeight.Bold)
                        }
                        savedMessage?.let {
                            Text(it, color = textColor, fontSize = 14.sp, modifier = Modifier.testTag("profileSaved"))
                        }
                    }
                }

                // notifications on or off (US 01.10.01)
                Card {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Notifications, contentDescription = null, tint = primaryGreenTextColor)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Notifications", color = primaryGreenTextColor, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Text(
                                if (notifications) "You'll hear about lotteries and reservations" else "You won't get any notifications",
                                color = primaryTextColor,
                                fontSize = 13.sp,
                            )
                        }
                        Switch(
                            checked = notifications,
                            onCheckedChange = {
                                notifications = it
                                controller.setNotificationsEnabled(it)
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = primaryGreenTextColor),
                            modifier = Modifier.testTag("notificationsSwitch"),
                        )
                    }
                }

                // deleting is set apart at the bottom since it cant be undone
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("deleteProfile"),
                ) {
                    Text("Delete Profile", color = deleteColor, fontWeight = FontWeight.Bold)
                }
            }
            Footer(
                navController = navController,
                textColor = screenColors.footerText,                                                          // [18.n]
                backgroundColor = screenColors.footerBackground,                                              // [18.n]
                buttonColor = screenColors.footerButton,                                                      // [18.n]
            )
        }

        if (confirmDelete) {
            AlertDialog(
                onDismissRequest = { confirmDelete = false },
                title = { Text("Delete your profile?") },
                text = { Text("Your profile, campsites, lotteries, reservations and messages will be deleted. This can't be undone.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            confirmDelete = false
                            controller.deleteProfile(navController) { message ->
                                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                            }
                        },
                        modifier = Modifier.testTag("confirmDeleteProfile"),
                    ) { Text("Delete", color = deleteColor) }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
                },
            )
        }
    }

    // a white rounded card around one part of the page
    @Composable
    private fun Card(content: @Composable () -> Unit) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(light, RoundedCornerShape(14.dp))
                .padding(16.dp),
        ) {
            content()
        }
    }

    @Composable
    private fun CardTitle(text: String) {
        Text(text, color = primaryGreenTextColor, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }

    // a rounded grey text box with an icon, like the search page
    @Composable
    private fun RoundedField(
        value: String,
        onChange: (String) -> Unit,
        label: String,
        icon: ImageVector,
        tag: String,
        keyboard: KeyboardOptions = KeyboardOptions.Default,
    ) {
        TextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            label = { Text(label) },
            leadingIcon = { Icon(icon, contentDescription = null) },
            keyboardOptions = keyboard,
            shape = RoundedCornerShape(28.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = fieldColor,
                unfocusedContainerColor = fieldColor,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth().testTag(tag),
        )
    }
}

@Preview(showBackground = true)
@Composable
fun ProfileSettingsViewPreview() {
    val M = Model()
    val mp = ProfileSettingsView(M)
    mp.ShowScreen(rememberNavController())
}
