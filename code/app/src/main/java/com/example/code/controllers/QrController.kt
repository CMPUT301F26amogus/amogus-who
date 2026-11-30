package com.example.code.controllers

import Model
import com.example.code.model.Campsite
import com.example.code.model.QRCodeUtils
import com.google.zxing.common.BitMatrix
import android.graphics.Bitmap
import androidx.navigation.NavController
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.code.Routes
import java.io.File
import java.io.FileOutputStream

//See [18] in nat_citation.md
/**
 * Handles QR code operations for campsite owners and users.
 *
 * This controller communicates with the [Model] to retrieve campsite
 * information and uses [QRCodeUtils] to generate and parse campsite QR codes.
 * It also handles navigation when a scanned QR code identifies a campsite
 * and allows generated QR code images to be shared with other applications.
 *
 * @property model The model responsible for retrieving campsite data.
 */
class QrController(private val model: Model) {

    /**
     * Retrieves all campsites owned by the current user.
     *
     * Uses the device ID stored in the model to identify the current owner
     * and delegates the retrieval operation to the model.
     *
     * @param onResult Callback invoked with the list of campsites belonging
     * to the current user.
     */
    fun loadMyCampsite(onResult: (List<Campsite>) -> Unit) {
        model.getCampsitesByOwner(model.currentDeviceId, onResult)
    }

    /**
     * Generates a QR code bitmap for the supplied campsite.
     *
     * First creates the campsite-specific QR code content using its ID,
     * then passes that content to [QRCodeUtils] to generate the bitmap.
     *
     * @param campsite The campsite whose ID will be encoded in the QR code.
     * @return A bitmap containing the generated campsite QR code.
     */
    fun qrFor(campsite: Campsite): Bitmap = QRCodeUtils.generateQRCode(QRCodeUtils.contentFor(campsite.id))

    /**
     * Processes the contents of a scanned QR code and opens the identified
     * campsite's details screen.
     *
     * Attempts to extract a campsite ID from the scanned text. If the text
     * is not a valid campsite QR code, an error message is sent through
     * [onMessage].
     *
     * If the QR code is valid, the model retrieves the corresponding
     * campsite. If no campsite is found, an error message is displayed.
     * Otherwise, the campsite is stored as the temporary selected campsite
     * and the application navigates to the campsite details screen.
     *
     * @param raw Raw text obtained from scanning the QR code. May be null.
     * @param navController Navigation controller used to open the campsite
     * details screen.
     * @param onMessage Callback used to communicate validation or retrieval
     * error messages to the calling view.
     */
    fun openCode(raw: String?, navController: NavController, onMessage: (String) -> Unit) {
        val id = QRCodeUtils.parseCampsiteId(raw)

        if (id == null) {
            onMessage("That QR Code isn't a campsite code")
            return
        }
        model.getCampsite(id) { campsite ->
            if (campsite == null) {
                onMessage("That campsite couldn't be found")
                return@getCampsite
            }
            model.settTempCampsite(campsite)
            navController.navigate(Routes.CAMPSITE_DETAILS)
        }
    }

    /**
     * Shares a generated campsite QR code image with another application.
     *
     * Saves the supplied bitmap as a PNG file in the application's cache
     * directory. A content URI is then created using [FileProvider] so
     * another application can access the image.
     *
     * An ACTION_SEND intent is created with the PNG image attached.
     * The Android share chooser is displayed, allowing the user to select
     * an application through which to share the QR code.
     *
     * @param context Android context used to access the cache directory,
     * retrieve the application package name, and launch the share chooser.
     * @param bitmap QR code bitmap to save and share.
     */
    fun share(context: Context, bitmap: Bitmap) {
        val dir = File(context.cacheDir, "qr").apply { mkdirs() }
        val file = File(dir, "campsite-qr.png")

        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Share QR Code"))
    }
}