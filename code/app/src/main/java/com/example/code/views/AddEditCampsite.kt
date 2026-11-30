package com.example.code.views

import Model
import View
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.example.code.controllers.MapController
import com.example.code.controllers.OwnerEditCampsiteController
import com.example.code.model.Location
import com.example.code.model.AvailabilitySchedule
import com.example.code.model.Campsite
import com.example.code.model.Role                                                                            // nat[18]
import com.example.code.ui.theme.CodeTheme

class AddEditCampsite (model: Model): View(), InputFieldFunctions {

    val controller = OwnerEditCampsiteController(model)
    private val mapController = MapController(model) // see [33.a] in Citation.md

    private val screenColors = roleColorsFor(null, Role.OWNER)                                                // nat[18]
    val fieldModifier = Modifier
        .padding(horizontal = 20.dp)
        .background(color = creamBG)
        .padding(20.dp).width(290.dp)
    val fieldModifierDate = Modifier
        .background(color = creamBG)
        .padding(15.dp).width(135.dp)

    // state so the screen redraws and resets its fields when update picks a different campsite
    var oldCampsite : Campsite? by mutableStateOf(null)
    var campsiteName : String = ""
    var parkName : String = ""

    var campDescription : String = ""

    // rules and policies entrants have to agree to before reserving (US 02.11.01)
    var rules : String = ""

    var address : String = ""

    var maxGuests : String = ""

    var pricePerNight : String = ""

    var bookingPeriodStart : String = ""

    var bookingPeriodEnd : String = ""

    // search tags typed with commas between them [12.h]
    var tags : String = ""

    var headerName by mutableStateOf("")

    override fun update(model: Model) {
        val tempCampsite = model.gettTempCampsite()
        oldCampsite = tempCampsite
        if (tempCampsite != null){
            oldCampsite = tempCampsite
            campsiteName = tempCampsite.name
            campDescription = tempCampsite.description
            rules = tempCampsite.rulesAndPolicy
            parkName = tempCampsite.location
            maxGuests = tempCampsite.maxOccupancy.toString()
            pricePerNight = tempCampsite.pricePerNight.toString()
            // the saved booking period goes back in the boxes so editing shows it, see [28.a] in Citation.md
            bookingPeriodStart = controller.toDateField(tempCampsite.availability.openNights.getOrNull(0))
            bookingPeriodEnd = controller.toDateField(tempCampsite.availability.openNights.getOrNull(1))
            tags = controller.toTagsField(tempCampsite.tags) // [12.h]
            headerName = "Edit Campsite"
        }
        else {
            clear()
            headerName = "Add Campsite"
        }
    }

    @Composable
    public fun ShowScreen(navController: NavController) {
        // keyed on the campsite so picking a different one starts the fields over from it
        // but redrawing the same one keeps what was typed
        key(oldCampsite?.id) {
            Form(navController)
        }
    }

    @Composable
    private fun Form(navController: NavController) {

        val context = LocalContext.current

        // remembered so typing isnt lost when the screen redraws or the phone rotates
        val campsiteNameState = rememberTextFieldState(campsiteName)
        val parkNameState = rememberTextFieldState(parkName)
        val campDescriptionState = rememberTextFieldState(campDescription)
        val rulesState = rememberTextFieldState(rules)
        val addressState = rememberTextFieldState(address)
        val maxGuestsState = rememberTextFieldState(maxGuests)
        val pricePerNightState = rememberTextFieldState(pricePerNight)
        val bookingPeriodStartState = rememberTextFieldState(bookingPeriodStart)
        val bookingPeriodEndState = rememberTextFieldState(bookingPeriodEnd)
        val tagsState = rememberTextFieldState(tags) // [12.h]

        // see [32.a] in Citation.md
        // a photo the owner picked that isnt saved yet, and whether they took the saved one off
        // both only change the campsite when they press Save Changes
        var pickedPhoto by remember { mutableStateOf<Uri?>(null) }
        var photoRemoved by remember { mutableStateOf(false) }
        // androids photo picker, no permissions needed
        val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                pickedPhoto = uri
                photoRemoved = false
            }
        }
        val photo = controller.photoToShow(pickedPhoto, photoRemoved, oldCampsite?.imageUrl)

        // see [33.a] in Citation.md
        // where the owner dropped the pin as latitude to longitude, starting from the saved one when editing
        var pin by remember {
            mutableStateOf(oldCampsite?.mapLocation()?.let { it.latitude to it.longitude })
        }
        // the map starts on the saved pin or on edmonton and then stays where the owner moves it
        val mapStart = remember {
            oldCampsite?.mapLocation() ?: MapController.DEFAULT_CENTER
        }
        val mapStartZoom = remember { if (pin != null) MapController.CLOSE_ZOOM else MapController.WIDE_ZOOM }

        Column() {
            Row() {
                Header(
                    headerText = headerName,
                    backgroundColor = screenColors.headerBackground,                                          // nat[18]
                    textColor = screenColors.headerText,                                                      // nat[18]
                )
            }
            Column (
                Modifier
                .fillMaxWidth()
                .weight(1f).background(screenColors.bodyBackground)                                           // nat[18]
                    .verticalScroll(rememberScrollState())
            ) {
                // see [32.a] in Citation.md
                // the campsites photo, optional (US 02.01.02)
                Row(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = fieldModifier,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (photo != null) {
                            CampsitePhoto(
                                photo = photo,
                                name = campsiteNameState.text.toString().ifBlank { "the campsite" },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .testTag("campsitePhotoPreview"),
                            )
                        } else {
                            Text("No photo yet", modifier = Modifier.testTag("noCampsitePhoto"))
                        }
                        Row {
                            Button(
                                onClick = {
                                    pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.testTag("pickCampsitePhoto"),
                            ) {
                                Text(if (photo == null) "Add Photo" else "Change Photo")
                            }
                            if (photo != null) {
                                Spacer(modifier = Modifier.width(10.dp))
                                Button(
                                    onClick = {
                                        pickedPhoto = null
                                        photoRemoved = true
                                    },
                                    modifier = Modifier.testTag("removeCampsitePhoto"),
                                ) {
                                    Text("Remove Photo")
                                }
                            }
                        }
                    }
                }

                // Campsite name input field
                Row(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StringField(
                        campsiteNameState,
                        "Campsite Name",
                        fieldModifier
                    )
                }

                // park / area name input field
                Row(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StringField(
                        parkNameState,
                        "Park / Area",
                        fieldModifier
                    )
                     // end of park / area name input
                }

                // description input field
                Row(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StringField(
                        campDescriptionState,
                        "Description",
                        fieldModifier
                    )
                } // end of description input

                // rules and policies input field (US 02.11.01)
                Row(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StringField(
                        rulesState,
                        "Rules & Policies",
                        fieldModifier.testTag("campsiteRulesInputField")
                    )
                }

                // tags input field, entrants can search by these [12.h]
                Row(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StringField(
                        tagsState,
                        "Tags (separate with commas)",
                        fieldModifier.testTag("campsiteTagsInputField")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // address input field
                Row(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StringField(
                        addressState,
                        "Address",
                        fieldModifier
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // see [33.a] in Citation.md
                // the owner taps the map to drop a pin where the campsite is, campers see it on the map (US 02.01.02)
                Row(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = fieldModifier) {
                        Text("Map Location", color = entrantHeaderBackgroundColor)
                        Text("Tap the map where the campsite is", fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        OsmMap(
                            pins = pin?.let {
                                listOf(MapPin("pin", Location(it.first, it.second,
                                    campsiteNameState.text.toString().ifBlank { "This campsite" })))
                            } ?: emptyList(),
                            center = mapStart,
                            zoom = mapStartZoom,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .testTag("campsiteLocationPicker"),
                            onMapTap = { latitude, longitude -> pin = latitude to longitude },
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = pin?.let { "Pin: " + mapController.coordinatesText(it.first, it.second) } ?: "No pin yet",
                            fontSize = 13.sp,
                            modifier = Modifier.testTag("campsitePinText"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // max Guests input field
                Row(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Spacer(modifier = Modifier.width(20.dp))

                    VariableDigitIntField(
                        maxGuestsState,
                        "Max Guests",
                        2,
                        fieldModifierDate
                    )

                // price per night input field
                    VariableDigitIntField(
                        pricePerNightState,
                        "Price Per Night",
                        4,
                        fieldModifierDate
                    )
                }

                // bookings open and close date input field
                Row(
                    modifier = Modifier.fillMaxWidth()

                ) {
                    Spacer(modifier = Modifier.width(20.dp))
                    Column() {
                        DateField(
                            bookingPeriodStartState,
                            "Bookings Open",
                            fieldModifierDate
                        )
                    }

                    Column() {
                        DateField(
                            bookingPeriodEndState,
                            "Bookings End",
                            fieldModifierDate
                        )
                    }
                }

                Spacer(modifier = Modifier.width(20.dp))

                // cancel and save changes
                Row() {
                    Button(
                        onClick = {
                            controller.onCancel(navController)
                        },
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .padding(15.dp)
                    ){
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val name = campsiteNameState.text.toString().trim()
                            val description = campDescriptionState.text.toString().trim()
                            val rulesAndPolicy = rulesState.text.toString().trim()
                            val location = addressState.text.toString().trim()
                                .ifBlank { parkNameState.text.toString().trim() }

                            val campsiteTags = controller.tagsFromField(tagsState.text.toString()) // [12.h]

                            val maxOccupancy = maxGuestsState.text.toString().toIntOrNull()
                            val pricePerNight = pricePerNightState.text.toString().toDoubleOrNull()

                            if (name.isBlank()) {
                                Toast.makeText(context, "Campsite name is required", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            if (maxOccupancy == null || maxOccupancy <= 0) {
                                Toast.makeText(context, "Max guests must be at least 1", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            if (pricePerNight == null || pricePerNight < 0) {
                                Toast.makeText(context, "Enter a valid price per night", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            // see [28.a] in Citation.md
                            // without a booking period lottery winners have no dates to pick
                            val bookingOpen = bookingPeriodStartState.text.toString()
                            val bookingEnd = bookingPeriodEndState.text.toString()
                            controller.bookingPeriodError(bookingOpen, bookingEnd)?.let {
                                Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            val bookingPeriod = controller.bookingPeriod(bookingOpen, bookingEnd)

                            if (oldCampsite != null) {
                                controller.onEditCampsite(
                                    navController,
                                    oldCampsite!!,
                                    updates = mapOf(
                                        "name" to name,
                                        "location" to location,
                                        "description" to description,
                                        "rulesAndPolicy" to rulesAndPolicy,
                                        "maxOccupancy" to maxOccupancy,
                                        "pricePerNight" to pricePerNight,
                                        "availability.openNights" to bookingPeriod,
                                        "tags" to campsiteTags, // [12.h]
                                    ) + controller.pinUpdates(pin), // see [33.a] in Citation.md
                                    newPhoto = pickedPhoto, // see [32.a] in Citation.md
                                    removePhoto = photoRemoved,
                                ) { success, error ->
                                    if (success) {
                                        Toast.makeText(context, "Campsite Updated", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, error ?: "Update failed", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            } else {
                                controller.onAddCampsite(
                                    navController, name, location, description, maxOccupancy, pricePerNight,
                                    // the Bookings Open/End boxes saved as YYYY-MM-DD so search and lottery winners can use them
                                    AvailabilitySchedule(bookingPeriod, emptyList()),
                                    rulesAndPolicy,
                                    photo = pickedPhoto, // see [32.a] in Citation.md
                                    tags = campsiteTags, // [12.h]
                                    pin = pin, // see [33.a] in Citation.md
                                ) { success, photoError ->
                                    val message = when {
                                        !success -> "Could not register the campsite"
                                        photoError != null -> photoError
                                        else -> "Campsite registered"
                                    }
                                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                                }
                            }
                            // call Controller to navController to pop
                        },
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .padding(15.dp)
                    ){
                        Text("Save Changes")
                    }
                }

            }
            Row() {  //  Footer of screen
                Footer(
                    textColor = screenColors.footerText,                                                      // nat[18]
                    backgroundColor = screenColors.footerBackground,                                          // nat[18]
                    buttonColor = screenColors.footerButton,                                                  // nat[18]
                    navController = navController
                )
            }
        }
    }

    fun clear() {
        campsiteName = ""
        parkName = ""
        campDescription = ""
        rules = ""
        address = ""
        maxGuests = ""
        pricePerNight = ""
        bookingPeriodStart = ""
        bookingPeriodEnd = ""
        tags = "" // [12.h]
    }
}

@Preview(showBackground = true)
@Composable
fun AddCampsiteViewPreview() {
    val m = Model()
    val mp = AddEditCampsite(m)
    CodeTheme {
        (
                mp.ShowScreen(rememberNavController())
                )
    }
}
