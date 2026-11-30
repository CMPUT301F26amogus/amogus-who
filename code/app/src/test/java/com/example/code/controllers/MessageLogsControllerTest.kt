package com.example.code.controllers

import Model
import com.example.code.model.Message
import com.example.code.model.MessageLog
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/**
 * Tests the searching, grouping and time labels on the admins message log
 * (US 03.12.01). Loading the log goes to Firestore, so that's tested in the app.
 */
class MessageLogsControllerTest {
    private val controller = MessageLogsController(Model())
    private val today = LocalDate.of(2026, 11, 29)

    private fun log(
        id: String,
        contents: String,
        timestamp: String,
        owner: String = "Olivia Owner",
        entrant: String = "Ethan Entrant",
        campsite: String = "Pine Ridge",
    ) = MessageLog(Message(id = id, contents = contents, timestamp = timestamp), owner, entrant, campsite)

    private val logs = listOf(
        log("1", "Check in is from noon", "2026-11-29T14:05:00"),
        log("2", "Firewood is by the pit", "2026-11-26T09:00:00", entrant = "Maya Camper", campsite = "Birch Hollow"),
        log("3", "Bring bug spray", "2025-07-01T08:30:00", owner = "Sam Host"),
    )

    @Test
    fun blankSearchKeepsEverything() {
        assertEquals(listOf("1", "2", "3"), controller.filter(logs, "  ").map { it.message.id })
    }

    @Test
    fun searchesTheOwnerEntrantCampsiteAndMessage() {
        assertEquals(listOf("3"), controller.filter(logs, "sam").map { it.message.id })
        assertEquals(listOf("2"), controller.filter(logs, "MAYA").map { it.message.id })
        assertEquals(listOf("2"), controller.filter(logs, "birch").map { it.message.id })
        assertEquals(listOf("1"), controller.filter(logs, "noon").map { it.message.id })
    }

    @Test
    fun splitsIntoTodayAndEarlier() {
        val sections = controller.sections(logs, today)
        assertEquals(listOf(controller.today, controller.earlier), sections.map { it.first })
        assertEquals(listOf("1"), sections[0].second.map { it.message.id })
        assertEquals(listOf("2", "3"), sections[1].second.map { it.message.id })
    }

    @Test
    fun emptySectionsAreLeftOut() {
        val sections = controller.sections(logs.drop(1), today)
        assertEquals(listOf(controller.earlier), sections.map { it.first })
    }

    @Test
    fun timeLabelDependsOnHowLongAgo() {
        assertEquals("2:05 PM", controller.timeLabel(logs[0], today))
        assertEquals("Nov 26", controller.timeLabel(logs[1], today))
        assertEquals("Jul 1, 2025", controller.timeLabel(logs[2], today))
    }

    @Test
    fun unreadableTimeHasNoLabel() {
        assertEquals("", controller.timeLabel(log("4", "hi", "not a time"), today))
    }
}
