package com.example.code.controllers

import Model
import com.example.code.model.Notification
import com.example.code.model.NotificationLog
import com.example.code.model.NotificationType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

// see [32] in Citation.md
/**
 * tests the searching filtering and grouping the notification logs screen uses (US 03.08.01)
 * loading the log goes to firestore so thats tested in the app
 */
class NotificationLogsControllerTest {
    private val controller = NotificationLogsController(Model())
    private val today = LocalDate.of(2026, 11, 28)

    private fun log(
        id: String,
        type: NotificationType,
        timestamp: String,
        recipient: String,
        about: String,
        delivered: Boolean = true,
    ) = NotificationLog(
        Notification(id = id, content = "notification $id", timestamp = timestamp, type = type, delivered = delivered),
        recipient,
        about,
    )

    private val message = log("message", NotificationType.MESSAGE, "2026-11-28T14:14:00", "Alex John", "Pine Ridge Site 12")
    private val won = log("won", NotificationType.LOTTERY, "2026-11-28T09:00:00", "Bob Bob", "Pine Ridge Site 12")
    private val notPicked = log("notPicked", NotificationType.LOTTERY, "2026-11-28T09:00:00", "Barney Cole", "Pine Ridge Site 12", delivered = false)
    private val waitlist = log("waitlist", NotificationType.WAITLIST, "2026-10-18T12:00:00", "Alex John", "Aspen Grove Site 7")
    private val cancelled = log("cancelled", NotificationType.CANCELLATION, "2025-10-17T08:30:00", "John Guy", "Birch Hollow Site 2")
    private val all = listOf(message, won, notPicked, waitlist, cancelled)

    @Test
    fun allChipKeepsEverything() {
        assertEquals(all, controller.filter(all, null, ""))
    }

    @Test
    fun typeChipKeepsOnlyThatType() {
        assertEquals(listOf(won, notPicked), controller.filter(all, NotificationType.LOTTERY, ""))
        assertEquals(listOf(cancelled), controller.filter(all, NotificationType.CANCELLATION, ""))
        assertTrue(controller.filter(all, NotificationType.RESERVATION, "").isEmpty())
    }

    @Test
    fun searchFindsRecipientIgnoringCase() {
        assertEquals(listOf(message, waitlist), controller.filter(all, null, "alex"))
    }

    @Test
    fun searchFindsCampsite() {
        assertEquals(listOf(waitlist), controller.filter(all, null, "  Aspen Grove "))
    }

    @Test
    fun searchDoesntLookAtWhatItSaid() {
        assertTrue(controller.filter(all, null, "notification").isEmpty())
    }

    @Test
    fun searchAndTypeTogether() {
        assertEquals(listOf(notPicked), controller.filter(all, NotificationType.LOTTERY, "barney"))
        assertTrue(controller.filter(all, NotificationType.MESSAGE, "barney").isEmpty())
    }

    @Test
    fun todayAndEarlierSections() {
        val sections = controller.sections(all, today)
        assertEquals(listOf(NotificationLogsController.TODAY, NotificationLogsController.EARLIER), sections.map { it.first })
        assertEquals(listOf(message, won, notPicked), sections[0].second)
        assertEquals(listOf(waitlist, cancelled), sections[1].second)
    }

    @Test
    fun emptySectionsAreLeftOut() {
        assertEquals(listOf(NotificationLogsController.EARLIER), controller.sections(listOf(waitlist), today).map { it.first })
        assertTrue(controller.sections(emptyList(), today).isEmpty())
    }

    @Test
    fun unreadableTimeGoesInEarlierWithNoLabel() {
        val broken = log("broken", NotificationType.OTHER, "not a time", "Someone", "")
        assertEquals(listOf(NotificationLogsController.EARLIER to listOf(broken)), controller.sections(listOf(broken), today))
        assertEquals("", controller.timeLabel(broken, today))
    }

    @Test
    fun timeLabelShowsTimeForToday() {
        assertEquals("2:14 PM", controller.timeLabel(message, today))
        assertEquals("9:00 AM", controller.timeLabel(won, today))
    }

    @Test
    fun timeLabelShowsDateForEarlier() {
        assertEquals("Oct 18", controller.timeLabel(waitlist, today))
        assertEquals("Oct 17, 2025", controller.timeLabel(cancelled, today))
    }

    @Test
    fun statusSaysIfItWasDelivered() {
        assertEquals("Delivered", controller.status(won))
        assertEquals("Not sent: notifications off", controller.status(notPicked))
    }

    @Test
    fun oldNotificationsDefaultToDeliveredOther() {
        val old = Notification(id = "old", content = "from before types")
        assertEquals(NotificationType.OTHER, old.type)
        assertTrue(old.delivered)
        assertFalse(NotificationLog(old, "Someone", "").matches("pine"))
    }
}
