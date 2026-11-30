package com.example.code.model

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

//See [18] in nat_citation.md
/**
 * Provides utility functions for generating and parsing campsite QR codes.
 *
 * Each campsite QR code contains text in the format
 * `campsite://campsite/<campsiteId>`.
 *
 * The QR code is generated dynamically using the campsite ID, so the
 * generated image does not need to be stored in the database.
 * When a QR code is scanned, its contents can be parsed to retrieve
 * the corresponding campsite ID.
 */
object QRCodeUtils {
    private const val PREFIX = "campsite://campsite/"

    /**
     * Creates the text content used inside a campsite QR code.
     *
     * Combines the campsite URI prefix with the supplied campsite ID.
     * The resulting text can be passed to [generateQRCode] to create
     * a QR code image.
     *
     * @param campsiteId The unique ID of the campsite.
     * @return The formatted campsite URI used as the QR code content.
     */
    fun contentFor(campsiteId: String): String = PREFIX + campsiteId

    /**
     * Extracts a campsite ID from scanned QR code text.
     *
     * Trims whitespace from the scanned text and checks whether it begins
     * with the expected campsite URI prefix. If the prefix is valid,
     * it removes the prefix and checks that the remaining ID is not blank
     * and does not contain a forward slash.
     *
     * @param raw The raw text obtained from scanning a QR code.
     * @return The extracted campsite ID, or null if the scanned text
     * is not a valid campsite QR code.
     */
    fun parseCampsiteId(raw: String?): String? {
        val id = raw?.trim()?.takeIf { it.startsWith(PREFIX) }?.removePrefix(PREFIX) ?: return null
        return id.takeIf { it.isNotBlank() && '/' !in it }
    }

    /**
     * Generates a QR code image from the supplied text.
     *
     * Uses the ZXing [QRCodeWriter] to encode the content into a QR code
     * bit matrix. The bit matrix is then converted into an Android [Bitmap],
     * where black pixels represent the QR code modules and white pixels
     * represent the background.
     *
     * The generated QR code uses a margin of 1 and medium error correction.
     *
     * @param content The text to encode in the QR code.
     * @param size The width and height of the generated bitmap in pixels.
     * Defaults to 512 pixels.
     * @return A square [Bitmap] containing the generated QR code.
     */
    fun generateQRCode(content: String, size: Int = 512): Bitmap {
        val hints = mapOf(
            EncodeHintType.MARGIN to 1,
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M
        )

        val bitMatrix = QRCodeWriter()
            .encode(content, BarcodeFormat.QR_CODE, size, size, hints)

        val bitMap = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)

        for (x in 0 until size) {
            for (y in 0 until size) {
                bitMap.setPixel(x, y, if (bitMatrix[x, y])
                                                Color.BLACK
                                            else
                                                Color.WHITE)
            }
        }

        return bitMap
    }
}