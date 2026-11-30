package com.example.code.controllers

import Model
import com.example.code.model.UploadedImage
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// see [26.a] in Citation.md
/**
 * gets every uploaded picture for the admins images screen, does the tab and search filtering
 * and removes pictures (US 03.06.01 03.03.01)
 *
 * @param model the model to load and remove pictures with
 */
class ImagesController(private val model: Model) {

    /**
     * loads every profile and campsite picture in the app
     *
     * @param onResult gets the pictures or an empty list if it failed
     */
    fun onImages(onResult: (List<UploadedImage>) -> Unit) {
        model.getAllImages(onResult)
    }

    /**
     * keeps the pictures of one kind that match the search, newest first
     *
     * pictures with no upload time go at the end
     *
     * @param images every picture
     * @param kind the tab thats showing
     * @param query searches the uploader and what its a picture of, blank keeps everything
     * @return the matching pictures newest first
     */
    fun filter(images: List<UploadedImage>, kind: UploadedImage.Kind, query: String): List<UploadedImage> =
        images.filter { it.kind == kind && it.matches(query) }
            .sortedByDescending { it.uploadedAt ?: Long.MIN_VALUE }

    /**
     * the line above the grid, eg 9 campsite photos · newest first
     *
     * @param count how many pictures are showing
     * @param kind the tab thats showing
     * @return the label
     */
    fun countLabel(count: Int, kind: UploadedImage.Kind): String {
        val what = when (kind) {
            UploadedImage.Kind.CAMPSITE -> if (count == 1) "campsite photo" else "campsite photos"
            UploadedImage.Kind.PROFILE -> if (count == 1) "profile picture" else "profile pictures"
        }
        return "$count $what · newest first"
    }

    /**
     * the date under a picture, eg Oct 19 this year or Oct 19, 2025 before that
     *
     * @param image the picture
     * @param today the date to compare against so tests can pick one
     * @param zone the time zone to show the date in so tests can pick one
     * @return the label or blank if theres no upload time
     */
    fun dateLabel(image: UploadedImage, today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): String {
        val millis = image.uploadedAt ?: return ""
        val day = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
        val pattern = if (day.year == today.year) "MMM d" else "MMM d, yyyy"
        return day.format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))
    }

    /**
     * removes a picture as an admin, the rest of the profile or campsite stays
     *
     * @param image the picture to remove
     * @param onResult success once its gone or a failure saying why it couldnt be
     */
    fun onRemove(image: UploadedImage, onResult: (Result<Unit>) -> Unit) {
        model.removeImage(image, onResult)
    }
}
