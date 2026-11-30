package com.example.code.controllers

import Model
import com.example.code.model.UploadedImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

// see [26.a] in Citation.md
/**
 * tests the tabs search order and labels the admin images screen uses (US 03.06.01)
 * loading and removing pictures goes to firebase so thats tested in the app
 */
class ImagesControllerTest {
    private val controller = ImagesController(Model())
    private val today = LocalDate.of(2026, 11, 28)

    // dates are read in utc so the tests dont depend on the computers time zone
    private fun on(day: LocalDate) = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private val pineNew = UploadedImage("pine.png", UploadedImage.Kind.CAMPSITE, "pine", "Pine Ridge Site 12", "Alex John", on(LocalDate.of(2026, 10, 19)))
    private val lakeOld = UploadedImage("lake.png", UploadedImage.Kind.CAMPSITE, "lake", "Lakeside Site 4", "Bob Bob", on(LocalDate.of(2025, 10, 17)))
    private val linked = UploadedImage("https://example.com/birch.png", UploadedImage.Kind.CAMPSITE, "birch", "Birch Hollow Site 2", "Alex John")
    private val alex = UploadedImage("alex.png", UploadedImage.Kind.PROFILE, "alex", "Alex John", "Alex John", on(LocalDate.of(2026, 11, 1)))
    private val all = listOf(linked, lakeOld, alex, pineNew)

    @Test
    fun eachTabOnlyShowsItsKind() {
        assertEquals(listOf(pineNew, lakeOld, linked), controller.filter(all, UploadedImage.Kind.CAMPSITE, ""))
        assertEquals(listOf(alex), controller.filter(all, UploadedImage.Kind.PROFILE, ""))
    }

    @Test
    fun newestFirstAndNoDateLast() {
        val order = controller.filter(all, UploadedImage.Kind.CAMPSITE, "").map { it.ownerId }
        assertEquals(listOf("pine", "lake", "birch"), order)
    }

    @Test
    fun searchFindsTheUploader() {
        assertEquals(listOf(pineNew, linked), controller.filter(all, UploadedImage.Kind.CAMPSITE, "alex"))
    }

    @Test
    fun searchFindsTheCampsiteIgnoringCaseAndSpaces() {
        assertEquals(listOf(lakeOld), controller.filter(all, UploadedImage.Kind.CAMPSITE, "  LAKESIDE "))
    }

    @Test
    fun searchNobodyMatchesIsEmpty() {
        assertTrue(controller.filter(all, UploadedImage.Kind.CAMPSITE, "nobody").isEmpty())
    }

    @Test
    fun countLabelSaysHowManyAndWhatKind() {
        assertEquals("9 campsite photos · newest first", controller.countLabel(9, UploadedImage.Kind.CAMPSITE))
        assertEquals("1 campsite photo · newest first", controller.countLabel(1, UploadedImage.Kind.CAMPSITE))
        assertEquals("2 profile pictures · newest first", controller.countLabel(2, UploadedImage.Kind.PROFILE))
        assertEquals("1 profile picture · newest first", controller.countLabel(1, UploadedImage.Kind.PROFILE))
    }

    @Test
    fun dateLabelLeavesOutThisYear() {
        assertEquals("Oct 19", controller.dateLabel(pineNew, today, ZoneOffset.UTC))
    }

    @Test
    fun dateLabelShowsOlderYears() {
        assertEquals("Oct 17, 2025", controller.dateLabel(lakeOld, today, ZoneOffset.UTC))
    }

    @Test
    fun dateLabelBlankWithNoUploadTime() {
        assertEquals("", controller.dateLabel(linked, today, ZoneOffset.UTC))
    }
}
