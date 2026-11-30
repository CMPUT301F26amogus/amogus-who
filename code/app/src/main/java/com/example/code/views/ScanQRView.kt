package com.example.code.views

import Model
import View
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.example.code.controllers.QrController
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicBoolean

//See [18] in nat_citation.md
/**
 * Provides the QR code scanning screen for campsite entrants.
 *
 * Entrants can use their device's camera to scan a campsite QR code.
 * When a valid code is scanned, the corresponding campsite is retrieved
 * and the entrant is navigated to its details screen.
 *
 * The [QrController] handles QR code processing, campsite retrieval,
 * and navigation.
 *
 * Camera permission is requested when the screen opens. If permission
 * is denied, the entrant can try again or open the application's
 * settings to enable camera access.
 *
 * @param model The application's [Model], used by the QR controller
 * to retrieve campsite information.
 */
class ScanQRView(model: Model) : View() {
    private val controller = QrController(model)

    /**
     * Checks whether the application currently has camera permission.
     *
     * Uses [ContextCompat.checkSelfPermission] to determine whether
     * the camera permission has been granted by the user.
     *
     * @param context The Android context used to check the permission.
     * @return True if camera permission is granted, false otherwise.
     */
    private fun cameraAllowed(context: Context) =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

    /**
     * Displays the QR code scanning screen.
     *
     * The screen first checks whether camera permission has been granted.
     * If permission is missing, it automatically requests access when
     * the screen opens.
     *
     * When permission is available, [QRCameraPreview] displays the
     * camera preview and processes scanned QR codes. An [AtomicBoolean]
     * prevents the same QR code from triggering multiple campsite
     * lookups while the camera continues detecting it.
     *
     * If a scan produces an error message, the message is displayed
     * temporarily for 2.5 seconds before scanning is enabled again.
     *
     * If camera permission is unavailable, the screen displays options
     * to request permission again or open the application's settings.
     *
     * @param navController The navigation controller used to navigate
     * to the campsite details screen and other application screens.
     */
    @Composable
    fun ShowScreen(navController: NavController) {
        val context = LocalContext.current
        var hasPermission by remember { mutableStateOf(cameraAllowed(context)) }
        var message by remember { mutableStateOf<String?>(null) }

        // Prevents repeated processing of the same scanned QR code.
        // The camera may detect the same code multiple times per second.
        val busy = remember { AtomicBoolean(false) }

        val permissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted -> hasPermission = granted }

        // Request camera permission when the screen first opens.
        LaunchedEffect(Unit) {
            if (!hasPermission) {
                permissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }

        // Display an error message temporarily, then allow scanning again.
        LaunchedEffect(message) {
            if (message != null) {
                delay(2500)
                message = null
                busy.set(false)
            }
        }

        Column {
            Header(
                headerText = "Scan QR Code",
                backgroundColor = entrantHeaderBackgroundColor,
                textColor = entrantHeaderTextColor,
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(secondaryGreenColor)
            ) {
                if (hasPermission) {
                    QRCameraPreview(modifier = Modifier.fillMaxSize()) { raw ->
                        if (busy.compareAndSet(false, true)) {
                            controller.openCode(raw, navController) {
                                message = it
                            }
                        }
                    }

                    // Displays a square indicating where the entrant
                    // should position the QR code in the camera preview.
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(240.dp)
                            .border(
                                3.dp,
                                Color.White,
                                RoundedCornerShape(16.dp)
                            )
                    )

                    Text(
                        text = "Point the camera at a campsite QR code",
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(16.dp)
                            .background(Color(0x99000000))
                            .padding(10.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("The camera is needed to scan QR codes")

                        Spacer(Modifier.height(16.dp))

                        Button(
                            onClick = {
                                permissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        ) {
                            Text("Allow camera")
                        }

                        Spacer(Modifier.height(10.dp))

                        // Opens application settings so the user can
                        // manually enable camera permission if necessary.
                        Button(onClick = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null)
                                )
                            )
                        }) {
                            Text("Open settings")
                        }
                    }
                }

                // Displays any error or status message returned by the controller.
                message?.let {
                    Text(
                        text = it,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(16.dp)
                            .background(Color(0xCC000000))
                            .padding(12.dp)
                    )
                }
            }
            Footer(
                navController = navController,
                textColor = entrantFooterTextColor,
                backgroundColor = entrantFooterBackgroundColor,
                buttonColor = entrantFooterButtonColor,
            )
        }
    }
}