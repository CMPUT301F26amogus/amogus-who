package com.example.code

import Model
import android.annotation.SuppressLint
import android.provider.Settings
import android.os.SystemClock
import android.location.LocationManager
import android.location.Criteria
import android.Manifest
import java.io.File
import android.net.Uri
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.code.controllers.AddEditLotteryController
import com.example.code.controllers.ReserveCampsiteController
import com.example.code.model.AvailabilitySchedule
import com.example.code.model.Campsite
import com.example.code.model.EntrantReservation
import com.example.code.model.Lottery
import com.example.code.model.MessageLog
import com.example.code.model.Message
import com.example.code.model.LotteryStatus
import com.example.code.model.Notification
import com.example.code.model.NotificationLog
import com.example.code.model.NotificationType
import com.example.code.model.Reservation
import com.example.code.model.ReservationStatus
import com.example.code.model.Role
import com.example.code.model.User
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.Firebase
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FieldValue  // [17.n]
import com.google.firebase.firestore.firestore
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.rules.TestRule
import org.junit.runners.model.Statement
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import androidx.compose.material3.Text
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.code.model.EntryStatus
import com.example.code.model.WaitlistEntry
import com.example.code.views.LotteriesView
import com.example.code.views.ReserveCampsite
import org.junit.After
import org.junit.Before

/**
 * one test or more per user story
 *
 * named after the story id so its easy to match them up with the spec
 * the seed rule signs this device in as an entrant for us_01 tests and an owner for the rest
 * puts the test data in firestore then puts the devices real profile back when the test is done
 */
@RunWith(AndroidJUnit4::class)
class UserStoryTests {
    // the device id the app will read in MainActivity
    @SuppressLint("HardwareIds")
    private val deviceId: String = Settings.Secure.getString(
        InstrumentationRegistry.getInstrumentation().targetContext.contentResolver,
        Settings.Secure.ANDROID_ID,
    )

    private val usersRef by lazy { Firebase.firestore.collection("users") }
    private val campsiteRef by lazy { Firebase.firestore.collection("campsites") }
    private val reservationRef by lazy { Firebase.firestore.collection("reservations") }
    private val notificationRef by lazy { Firebase.firestore.collection("notifications") }
    private val lotteryRef by lazy { Firebase.firestore.collection("lotteries") }
    private val userDoc by lazy { usersRef.document(deviceId) }

    // made up names so the test can find its own card and not someone elses
    // ids end in the device id so two people running the tests dont share data
    private val testCampsite = Campsite(
        id = "us-02-07-site-$deviceId",
        ownerId = deviceId,
        name = "US 02.07.01 Campsite",
        location = "Test Park",
    )

    /* START AI-generated implementation here [2] */
    private val firstLotteryCampsite = Campsite(
        id = "us-02-04-first-site-$deviceId",
        ownerId = deviceId,
        name = "US 02.04 Lottery Campsite One",
        location = "Test Park",
    )

    private val secondLotteryCampsite = Campsite(
        id = "us-02-04-second-site-$deviceId",
        ownerId = deviceId,
        name = "US 02.04 Lottery Campsite Two",
        location = "Test Park",
    )
    /* END AI-generated implementation here [2]  */

    // reservations only keep the entrants id so each entrant gets a user doc for the name on the card
    private val seededEntrants = mutableListOf<User>()

    // makes a reservation at the test campsite with its own entrant so each card can be found by name
    private fun seededReservation(
        key: String,
        entrantName: String,
        checkInDaysFromNow: Long,
        status: ReservationStatus,
    ): Reservation {
        val entrant = User(deviceId = "us-02-07-$key-entrant-$deviceId", name = entrantName)
        seededEntrants.add(entrant)
        return Reservation(
            id = "us-02-07-$key-$deviceId",
            campsiteId = testCampsite.id,
            entrantId = entrant.deviceId,
            checkIn = LocalDate.now().plusDays(checkInDaysFromNow).toString(),
            checkOut = LocalDate.now().plusDays(checkInDaysFromNow + 2).toString(),
            numGuests = 2,
            status = status,
        )
    }

    // the name on this reservations card
    private fun nameOf(reservation: Reservation): String =
        seededEntrants.first { it.deviceId == reservation.entrantId }.name

    private val activeReservation =
        seededReservation("active", "US 02.07.01 Entrant", 7, ReservationStatus.ACTIVE)
    private val testEntrant = seededEntrants.single { it.deviceId == activeReservation.entrantId }
    // still saved as active since nothing sets PAST but check out was a week ago
    private val finishedReservation =
        seededReservation("finished", "US 02.07.02 Finished Entrant", -10, ReservationStatus.ACTIVE)
    private val markedPastReservation =
        seededReservation("marked-past", "US 02.07.02 Marked Past Entrant", -20, ReservationStatus.PAST)
    // lists sort by check in and only cards on screen can be found
    // so dates are picked so each test's cards are at the top of their tab
    private val cancelledReservation =
        seededReservation("cancelled", "US 02.07.03 Cancelled Entrant", 30, ReservationStatus.CANCELLED)
    // the owner rejected this one so it shows in the cancelled tab labelled rejected (US 02.08.01)
    private val rejectedReservation =
        seededReservation("rejected", "US 02.07.03 Rejected Entrant", 7, ReservationStatus.REJECTED)
    // start active and get cancelled or declined by the entrant during the test
    // check in after the 02.07.01 one so it stays first under active
    private val toCancelReservation =
        seededReservation("to-cancel", "US 02.07.03 Cancels Entrant", 8, ReservationStatus.ACTIVE)
    private val toDeclineReservation =
        seededReservation("to-decline", "US 02.07.03 Declines Entrant", 9, ReservationStatus.ACTIVE)
    // starts active and the owner rejects it during the 02.08.01 tests
    // checks in before every other active one so its card is first under active
    private val toRejectReservation =
        seededReservation("to-reject", "US 02.08.01 Rejected Entrant", 6, ReservationStatus.ACTIVE)

    private val seededReservations = listOf(
        activeReservation,
        finishedReservation,
        markedPastReservation,
        cancelledReservation,
        rejectedReservation,
        toCancelReservation,
        toDeclineReservation,
        toRejectReservation,
    )

    // entrant cards show the campsite not the entrant so each entrant reservation gets its own campsite
    // they belong to a made up owner so they never show up in the owner tests
    private val entrantCampsites = mutableListOf<Campsite>()

    // makes a reservation for this device at its own campsite so the card can be found by campsite name
    private fun entrantReservation(
        key: String,
        campsiteName: String,
        checkInDaysFromNow: Long,
        status: ReservationStatus,
    ): Reservation {
        val campsite = Campsite(
            id = "us-01-$key-site-$deviceId",
            ownerId = "us-01-owner-$deviceId",
            name = campsiteName,
            location = "Test Park",
        )
        entrantCampsites.add(campsite)
        return Reservation(
            id = "us-01-$key-$deviceId",
            campsiteId = campsite.id,
            entrantId = deviceId,
            checkIn = LocalDate.now().plusDays(checkInDaysFromNow).toString(),
            checkOut = LocalDate.now().plusDays(checkInDaysFromNow + 2).toString(),
            numGuests = 3,
            status = status,
        )
    }

    // the campsite name on this reservations card
    private fun campsiteOf(reservation: Reservation): String =
        entrantCampsites.first { it.id == reservation.campsiteId }.name

    // current cards sort by check in so the one the cancel test uses comes first
    private val myToCancelReservation =
        entrantReservation("to-cancel", "US 01.07.01 Cancel Campsite", 3, ReservationStatus.ACTIVE)
    private val myUpcomingReservation =
        entrantReservation("upcoming", "US 01.06.01 Upcoming Campsite", 5, ReservationStatus.ACTIVE)
    // past cards sort newest first so the finished one comes first
    // still saved as active since nothing sets PAST but check out was a week ago
    private val myFinishedReservation =
        entrantReservation("finished", "US 01.06.02 Finished Campsite", -10, ReservationStatus.ACTIVE)
    private val myMarkedPastReservation =
        entrantReservation("marked-past", "US 01.06.02 Marked Past Campsite", -20, ReservationStatus.PAST)
    // cancelled and rejected ones shouldnt show on either tab
    private val myCancelledReservation =
        entrantReservation("cancelled", "US 01.06 Cancelled Campsite", 12, ReservationStatus.CANCELLED)
    private val myRejectedReservation =
        entrantReservation("rejected", "US 01.06 Rejected Campsite", 14, ReservationStatus.REJECTED)

    private val entrantReservations = listOf(
        myToCancelReservation,
        myUpcomingReservation,
        myFinishedReservation,
        myMarkedPastReservation,
        myCancelledReservation,
        myRejectedReservation,
    )

    // a campsite with nothing booked that the 01.05 tests reserve through the controller
    // fits 4 so the guest check passes
    private val reserveCampsite = Campsite(
        id = "us-01-05-site-$deviceId",
        ownerId = "us-01-owner-$deviceId",
        name = "US 01.05.01 Reserve Campsite",
        location = "Test Park",
        maxOccupancy = 4,
    ).also { entrantCampsites.add(it) }

    // see [22.a] in Citation.md
    // someone the admin log tests sent notifications to, seeded like the other entrants so their notifications get cleaned up
    private val logEntrant = User(deviceId = "us-03-08-entrant-$deviceId", name = "US 03.08.01 Camper")
        .also { seededEntrants.add(it) }
    private val logCampsite = "US 03.08.01 Log Site"

    // see [31.a] in Citation.md
    // a link that goes nowhere so the picture stays blank, the screens still draw it
    private val myPictureUrl = "https://example.com/us-profile-picture.png"

    // see [32.a] in Citation.md
    // a campsite this device owns with a photo, seeded before the app opens since My Campsites loads at the start
    // the link goes nowhere so it stays blank but still draws
    private val photoCampsite = Campsite(
        id = "us-02-01-02-shown-site-$deviceId",
        ownerId = deviceId,
        name = "US 02.01.02 Shown Photo Site",
        location = "Test Park",
        imageUrl = "https://example.com/us-02-01-02-site.png",
    )

    // see [26.a] in Citation.md
    // someone with a profile picture who also owns the campsite with a photo, for the admin images tests
    // the links go nowhere so the tiles stay grey, removing one skips storage since nothing is stored there
    private val imageUploader = User(
        deviceId = "us-03-06-uploader-$deviceId",
        name = "US 03.06.01 Uploader",
        profileImageUrl = "https://example.com/us-03-06-profile.png",
    ).also { seededEntrants.add(it) }

    // runs before the compose rule because the app picks owner or entrant home as soon as it opens
    // every test gets all the data since owner and entrant data cant show up in each others lists
    @get:Rule(order = 0)
    val seedData = TestRule { base, description ->
        object : Statement() {
            override fun evaluate() {
                // entrant stories start with us_01 and need the entrant home, admin ones start with us_03
                // and need the admin home so everything else is an owner
                val role = when {
                    description.methodName.startsWith("us_01") -> Role.ENTRANT
                    description.methodName.startsWith("us_03") -> Role.ADMIN // see [22.a] in Citation.md
                    else -> Role.OWNER
                }
                // opted out tests check the csv still works when notifications are off (US 01.10.01)
                val notificationsOn = !description.methodName.contains("opted_out")
                // keep whatever profile this device had so we can put it back after
                val savedUser = await(userDoc.get()).data
                // reserving and cancelling make docs with new ids so remember what was already there
                val reservationsBefore = myDocIds(reservationRef)
                val notificationsBefore = myDocIds(notificationRef)
                // ownerId is a list now so the cleanup looks inside it, see [30.a] in Citation.md
                val lotteriesBefore = await(lotteryRef.whereArrayContains("ownerId", deviceId).get())   // [2.n]
                    .documents.map { it.id }.toSet()
                try {
                    await(userDoc.set(User(
                        deviceId = deviceId,
                        name = "US Test ${role.name}",
                        notificationsEnabled = notificationsOn,
                        role = role,
                        // the profile settings picture test needs one before the app loads the profile, see [31.a] in Citation.md
                        profileImageUrl = if (description.methodName.contains("shows_picture")) myPictureUrl else null,
                    )))
                    await(campsiteRef.document(testCampsite.id).set(testCampsite))                      // [2.n]
                    await(campsiteRef.document(firstLotteryCampsite.id).set(firstLotteryCampsite))      // [2.n]
                    await(campsiteRef.document(secondLotteryCampsite.id).set(secondLotteryCampsite))    // [2.n]
                    entrantCampsites.forEach { await(campsiteRef.document(it.id).set(it)) }
                    // see [32.a] in Citation.md
                    if (description.methodName.contains("campsite_photo")) {
                        await(campsiteRef.document(photoCampsite.id).set(photoCampsite))
                    }
                    seededEntrants.forEach { await(usersRef.document(it.deviceId).set(it)) }
                    (seededReservations + entrantReservations).forEach {
                        await(reservationRef.document(it.id).set(it))
                    }
                    base.evaluate()
                } finally {
                    (seededReservations + entrantReservations).forEach {
                        await(reservationRef.document(it.id).delete())
                    }
                    seededEntrants.forEach {
                        // rejecting sends the seeded entrant a notification (US 02.08.01)
                        deleteNewDocs(notificationRef, emptySet(), it.deviceId)
                        await(usersRef.document(it.deviceId).delete())
                    }
                    entrantCampsites.forEach { await(campsiteRef.document(it.id).delete()) }
                    await(campsiteRef.document(photoCampsite.id).delete()) // see [32.a] in Citation.md
                    await(campsiteRef.document(testCampsite.id).delete())
                    await(campsiteRef.document(firstLotteryCampsite.id).delete())                // [2.n]
                    await(campsiteRef.document(secondLotteryCampsite.id).delete())               // [2.n]
                    await(lotteryRef.whereEqualTo("ownerId", deviceId).get()).documents          // [2.n] [30.a]
                        .filter { it.id !in lotteriesBefore }                                                         // [2.n]
                        .forEach { await(it.reference.delete()) }                                              // [2.n]
                    deleteNewDocs(reservationRef, reservationsBefore)
                    deleteNewDocs(notificationRef, notificationsBefore)
                    if (savedUser != null) await(userDoc.set(savedUser)) else await(userDoc.delete())
                }
            }
        }
    }

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<MainActivity>() // access MainActivity

    // blocks until firestore answers so the data is there before the app opens
    private fun <T> await(task: Task<T>): T = Tasks.await(task, 10, TimeUnit.SECONDS)

    // ids of this devices docs in a collection thats keyed by entrantId
    private fun myDocIds(ref: CollectionReference): Set<String> =
        await(ref.whereEqualTo("entrantId", deviceId).get()).documents.map { it.id }.toSet()

    // deletes this devices docs the test made and leaves the ones that were there before
    // or a seeded entrants docs when given their id
    private fun deleteNewDocs(ref: CollectionReference, before: Set<String>, entrantId: String = deviceId) {
        await(ref.whereEqualTo("entrantId", entrantId).get()).documents
            .filter { it.id !in before }
            .forEach { await(it.reference.delete()) }
    }

    // what every notification sent to this device says or to a seeded entrant when given their id
    // ones held back because notifications were off are only in the admin log so they dont count (see [22.a] in Citation.md)
    private fun myNotifications(entrantId: String = deviceId): List<String> =
        await(notificationRef.whereEqualTo("entrantId", entrantId).get()).documents
            .filter { it.getBoolean("delivered") != false }
            .mapNotNull { it.getString("content") }

    /* START AI-generated implementation here [2] */
    private fun lotteryDates(startOffset: Long = 30): List<String> {
        val registrationStart = LocalDate.now().plusDays(startOffset)
        val registrationEnd = registrationStart.plusDays(3)
        return listOf(
            registrationStart.toString(),
            registrationEnd.toString(),
            registrationEnd.plusDays(1).toString(),
            registrationEnd.plusDays(8).toString(),
        )
    }

    private fun createLottery(
        campsiteIds: List<String>,
        numWinners: Int = 1,
        waitlistCapacity: Int = 0,
        dates: List<String> = lotteryDates(),
    ): Lottery {
        var result: Result<Lottery>? = null
        val completed = CountDownLatch(1)
        Model().apply {
            setDeviceInformation(deviceId)
            createLottery(
                campsiteIds = campsiteIds,
                registrationStart = dates[0],
                registrationEnd = dates[1],
                bookingStart = dates[2],
                bookingEnd = dates[3],
                numWinners = numWinners,
                waitlistCapacity = waitlistCapacity,
            ) {
                result = it
                completed.countDown()
            }
        }
        assertTrue("lottery creation never answered", completed.await(10, TimeUnit.SECONDS))
        return result!!.getOrThrow()
    }
    /* END AI-generated implementation here [2]  */

    // the model sends notifications without handing back a task so keep checking until one shows up
    private fun waitForNotification(vararg parts: String): String = waitForNotificationTo(deviceId, *parts)

    // same as waitForNotification but for someone other than this device like a seeded entrant
    private fun waitForNotificationTo(entrantId: String, vararg parts: String): String {
        val giveUpAt = System.currentTimeMillis() + 10_000
        while (true) {
            myNotifications(entrantId).firstOrNull { message -> parts.all { it in message } }?.let { return it }
            check(System.currentTimeMillis() < giveUpAt) { "No notification saying ${parts.toList()}" }
            Thread.sleep(250)
        }
    }

    // see [37.a] in Citation.md
    // a fresh lottery win at the campsite for this device since winning is the only way to book
    // owned by this device so the seed rule deletes it after, its booking period covers the next 4 months
    private fun winLotteryFor(campsite: Campsite): Lottery {
        val today = LocalDate.now()
        val id = "us-test-win-${campsite.id}-${System.nanoTime()}"
        val lottery = Lottery(
            name = "US Test Win",
            id = id,
            ownerId = listOf(deviceId),
            campsiteIds = listOf(campsite.id),
            registrationStart = today.minusDays(10).toString(),
            registrationEnd = today.minusDays(1).toString(),
            bookingStart = today.toString(),
            bookingEnd = today.plusDays(120).toString(),
            numWinners = 1,
            status = LotteryStatus.DRAWN,
            waitlist = listOf(WaitlistEntry(deviceId = deviceId, lotteryId = id, status = EntryStatus.SELECTED)),
        )
        await(lotteryRef.document(id).set(lottery))
        return lottery
    }

    // wins a lottery for the campsite then reserves through the same controller the reserve screen uses
    // and waits for the answer
    private fun reserve(
        campsite: Campsite,
        checkIn: LocalDate,
        checkOut: LocalDate,
        guests: String,
    ): Result<EntrantReservation> {
        var result: Result<EntrantReservation>? = null
        val done = CountDownLatch(1)
        val model = Model().apply { setDeviceInformation(deviceId) }
        ReserveCampsiteController(model).makeLotteryReservation(
            campsite, winLotteryFor(campsite), checkIn, checkOut, guests,
        ) {
            result = it
            done.countDown()
        }
        assertTrue("reserve never answered", done.await(10, TimeUnit.SECONDS))
        return result!!
    }

    // goes from the entrant home to the notifications screen
    private fun openEntrantNotifications() {
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithTag("My Reservations")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule
            .onNodeWithContentDescription("Notifications")
            .performClick()
        composeTestRule
            .onNodeWithTag("Header: Notifications")
            .assertExists()
    }

    // cancels the first current reservation through the popup like an entrant would
    private fun cancelFirstCurrentReservation() {
        openEntrantReservations("Current")
        waitForText(campsiteOf(myToCancelReservation))
        composeTestRule
            .onAllNodesWithText("Cancel")
            .onFirst()
            .performClick()
        composeTestRule
            .onNodeWithText("Yes, cancel")
            .performClick()
    }

    // waits for firestore to load something onto the screen
    private fun waitForText(text: String) {
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithText(text, substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    // goes from the owner home to one tab of the reservations screen
    private fun openOwnerReservations(tab: String) {
        // the app shows a spinner until it loads the user so wait for the owner home
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithTag("Reservations")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule
            .onNodeWithTag("Reservations")
            .performClick()
        composeTestRule
            .onNodeWithTag("Header: Reservations")
            .assertExists()
        composeTestRule
            .onNodeWithText(tab)
            .performClick()
    }

    // the card for this entrant is on screen
    private fun assertShown(entrantName: String) {
        composeTestRule
            .onAllNodesWithText(entrantName)
            .onFirst()
            .assertIsDisplayed()
    }

    // the card for this entrant isnt on this tab
    private fun assertNotShown(entrantName: String) {
        composeTestRule
            .onNodeWithText(entrantName)
            .assertDoesNotExist()
    }

    // cancel and decline dont hand back a task so keep checking firestore until the status changes
    private fun waitForStatus(reservationId: String, status: ReservationStatus) {
        val giveUpAt = System.currentTimeMillis() + 10_000
        while (await(reservationRef.document(reservationId).get()).getString("status") != status.name) {
            check(System.currentTimeMillis() < giveUpAt) { "Reservation $reservationId never became $status" }
            Thread.sleep(250)
        }
    }

    // goes from the entrant home to one tab of the reservations screen
    private fun openEntrantReservations(tab: String) {
        // the app shows a spinner until it loads the user so wait for the entrant home
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithTag("My Reservations")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule
            .onNodeWithTag("My Reservations")
            .performClick()
        composeTestRule
            .onNodeWithTag("Header: Reservations")
            .assertExists()
        composeTestRule
            .onNodeWithText(tab)
            .performClick()
    }

    // the dates the way the cards show them like Jun 12, 2027 then Jun 15, 2027
    private fun cardDates(reservation: Reservation): List<String> {
        val format = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())
        return listOf(LocalDate.parse(reservation.checkIn).format(format), LocalDate.parse(reservation.checkOut).format(format))
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "Implement an android test case for user story 02.07.01", 2026-11-23
    see [1.a] in Citation.md
    */
    // US 02.07.01
    // as a campsite owner i want to view a list of active reservations
    @Test
    fun us_02_07_01_owner_views_active_reservations() {
        // the app shows a spinner until it loads the user so wait for the owner home
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithTag("Reservations")
                .fetchSemanticsNodes().isNotEmpty()
        }

        // open reservations from the owner home
        composeTestRule
            .onNodeWithTag("Reservations")
            .performClick()
        composeTestRule
            .onNodeWithTag("Header: Reservations")
            .assertExists()

        // active reservations are the ones under the active tab
        composeTestRule
            .onNodeWithText("Active")
            .performClick()

        // the seeded reservation shows up with its entrant and campsite
        waitForText(testEntrant.name)
        composeTestRule
            .onAllNodesWithText(testEntrant.name)
            .onFirst()
            .assertIsDisplayed()
        composeTestRule
            .onAllNodesWithText(testCampsite.name, substring = true)
            .onFirst()
            .assertIsDisplayed()

        // active ones can be rejected (US 02.08.01) but theyre already booked so theres nothing to accept
        composeTestRule
            .onAllNodesWithText("Reject")
            .onFirst()
            .assertIsDisplayed()
        composeTestRule
            .onNodeWithText("Accept")
            .assertDoesNotExist()
    }

    /*
    * ==============================================================================================
    * ==============================================================================================
    *
    * USER STORY UNIT TESTS START HERE
    *
    * Each dev should implement or generate their own tests for each user story.
    * Organize them in numerical order so that they're easy to find.
    * Use the user_stories.md file found at the root of this project as reference.
    * Consider edge cases where applicable.
    *
    * ==============================================================================================
    * ==============================================================================================
    */

    /* The following function is from Anthropic, Claude Opus 5.5, "Implement an android test case for user story 02.07.02", 2026-11-23
    see [2.a] in Citation.md
    */
    // US 02.07.02
    // as a campsite owner i want to view a list of past reservations
    @Test
    fun us_02_07_02_owner_views_past_reservations() {
        openOwnerReservations("Past")

        // finished stays show up whether theyre still saved as active or marked past
        waitForText(nameOf(finishedReservation))
        assertShown(nameOf(finishedReservation))
        assertShown(nameOf(markedPastReservation))

        // active cancelled and rejected ones dont belong here
        assertNotShown(testEntrant.name)
        assertNotShown(nameOf(cancelledReservation))
        assertNotShown(nameOf(rejectedReservation))

        // past ones are over so theres nothing to accept or reject
        composeTestRule
            .onNodeWithText("Reject")
            .assertDoesNotExist()
        composeTestRule
            .onNodeWithText("Accept")
            .assertDoesNotExist()

        // and a finished stay isnt still listed as active
        composeTestRule
            .onNodeWithText("Active")
            .performClick()
        waitForText(testEntrant.name)
        assertNotShown(nameOf(finishedReservation))
        assertNotShown(nameOf(markedPastReservation))
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "Implement an android test case for user story 02.07.03", 2026-11-23
    see [3.a] in Citation.md
    */
    // US 02.07.03
    // as a campsite owner i want to view a list of cancelled reservations
    @Test
    fun us_02_07_03_owner_views_cancelled_reservations() {
        openOwnerReservations("Cancelled")

        waitForText(nameOf(cancelledReservation))
        assertShown(nameOf(cancelledReservation))
        composeTestRule
            .onNodeWithTag("reservationLabel-${cancelledReservation.id}")
            .assertTextEquals("Cancelled by entrant")

        // rejected ones are here too but labelled so the owner can tell them apart (US 02.08.01)
        assertShown(nameOf(rejectedReservation))
        composeTestRule
            .onNodeWithTag("reservationLabel-${rejectedReservation.id}")
            .assertTextEquals("Rejected by you")

        assertNotShown(testEntrant.name)
        assertNotShown(nameOf(finishedReservation))

        // cancelled ones are already done so theres nothing to accept or reject
        composeTestRule
            .onNodeWithText("Reject")
            .assertDoesNotExist()
        composeTestRule
            .onNodeWithText("Accept")
            .assertDoesNotExist()
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "Implement an android test case for user story 02.07.03", 2026-11-23
    see [3.a] in Citation.md
    */
    // US 02.07.03
    // an entrant cancelling or declining through the app should land in the owners cancelled list
    @Test
    fun us_02_07_03_entrant_cancel_and_decline_show_as_cancelled() {
        val model = Model()
        model.cancelReservation(toCancelReservation)
        model.declineReservation(toDeclineReservation)
        waitForStatus(toCancelReservation.id, ReservationStatus.CANCELLED)
        waitForStatus(toDeclineReservation.id, ReservationStatus.CANCELLED)

        openOwnerReservations("Cancelled")
        waitForText(nameOf(toCancelReservation))
        assertShown(nameOf(toCancelReservation))
        assertShown(nameOf(toDeclineReservation))

        // and theyre gone from active
        composeTestRule
            .onNodeWithText("Active")
            .performClick()
        waitForText(testEntrant.name)
        assertNotShown(nameOf(toCancelReservation))
        assertNotShown(nameOf(toDeclineReservation))
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "lets start with writing the user story tests for these" (US 02.08.01), 2026-11-26
    see [10.a] in Citation.md
    */
    // US 02.08.01
    // as a campsite owner i want to reject a reservation
    @Test
    fun us_02_08_01_owner_rejects_reservation() {
        openOwnerReservations("Active")
        waitForText(nameOf(toRejectReservation))
        val rejectButton = "rejectReservation-${toRejectReservation.id}"

        // backing out of the popup leaves the reservation alone
        composeTestRule
            .onNodeWithTag(rejectButton)
            .performClick()
        composeTestRule
            .onNodeWithText("Reject reservation?")
            .assertIsDisplayed()
        composeTestRule
            .onNodeWithText("Keep it")
            .performClick()
        composeTestRule
            .onNodeWithText("Reject reservation?")
            .assertDoesNotExist()
        assertEquals(
            ReservationStatus.ACTIVE.name,
            await(reservationRef.document(toRejectReservation.id).get()).getString("status"),
        )

        // confirming actually rejects it
        composeTestRule
            .onNodeWithTag(rejectButton)
            .performClick()
        composeTestRule
            .onNodeWithText("Yes, reject")
            .performClick()
        waitForStatus(toRejectReservation.id, ReservationStatus.REJECTED)

        // the active list reloads without it but the other active stays are still there
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithText(nameOf(toRejectReservation))
                .fetchSemanticsNodes().isEmpty()
        }
        assertShown(testEntrant.name)
        assertEquals(
            ReservationStatus.ACTIVE.name,
            await(reservationRef.document(activeReservation.id).get()).getString("status"),
        )

        // and it moves to the cancelled tab labelled rejected instead of disappearing
        composeTestRule
            .onNodeWithText("Cancelled")
            .performClick()
        waitForText(nameOf(toRejectReservation))
        composeTestRule
            .onNodeWithTag("reservationLabel-${toRejectReservation.id}")
            .assertTextEquals("Rejected by you")
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "lets start with writing the user story tests for these" (US 02.08.01), 2026-11-26
    see [10.a] in Citation.md
    */
    // US 02.08.01
    // the entrant gets told when the owner rejects their reservation
    @Test
    fun us_02_08_01_entrant_notified_of_rejection() {
        var result: Result<Unit>? = null
        val done = CountDownLatch(1)
        Model().apply { setDeviceInformation(deviceId) }.rejectReservation(toRejectReservation) {
            result = it
            done.countDown()
        }
        assertTrue("reject never answered", done.await(10, TimeUnit.SECONDS))
        assertTrue(result!!.isSuccess)

        // the notification goes to whoever booked it not the owner and names the campsite and dates
        val message = waitForNotificationTo(
            toRejectReservation.entrantId,
            "rejected",
            testCampsite.name,
            toRejectReservation.checkIn,
            toRejectReservation.checkOut,
        )
        assertTrue(message.isNotBlank())
        assertFalse(myNotifications().any { "rejected" in it })
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "lets start with writing the user story tests for these" (US 02.08.01), 2026-11-26
    see [10.a] in Citation.md
    */
    // US 02.08.01
    // a stay thats already over cant be rejected even though its still saved as active
    @Test
    fun us_02_08_01_owner_cannot_reject_finished_stay() {
        var result: Result<Unit>? = null
        val done = CountDownLatch(1)
        Model().apply { setDeviceInformation(deviceId) }.rejectReservation(finishedReservation) {
            result = it
            done.countDown()
        }
        assertTrue("reject never answered", done.await(10, TimeUnit.SECONDS))

        assertTrue(result!!.isFailure)
        assertEquals(
            ReservationStatus.ACTIVE.name,
            await(reservationRef.document(finishedReservation.id).get()).getString("status"),
        )
        // and nobody gets told it was rejected
        assertTrue(myNotifications(finishedReservation.entrantId).none { "rejected" in it })
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "Implement an android test case for user story 01.06.01", 2026-11-24
    see [4.a] in Citation.md
    */
    // US 01.06.01
    // as an entrant i want to view a list of my active reservations
    @Test
    fun us_01_06_01_entrant_views_active_reservations() {
        openEntrantReservations("Current")

        // both upcoming stays show up
        waitForText(campsiteOf(myUpcomingReservation))
        assertShown(campsiteOf(myToCancelReservation))
        assertShown(campsiteOf(myUpcomingReservation))

        // the card shows the real dates and guests not placeholders
        cardDates(myUpcomingReservation).forEach { assertShown(it) }
        composeTestRule
            .onAllNodesWithText("Guests: 3")
            .onFirst()
            .assertIsDisplayed()

        // finished cancelled and rejected ones dont belong here
        assertNotShown(campsiteOf(myFinishedReservation))
        assertNotShown(campsiteOf(myMarkedPastReservation))
        assertNotShown(campsiteOf(myCancelledReservation))
        assertNotShown(campsiteOf(myRejectedReservation))
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "Implement an android test case for user story 01.06.02", 2026-11-24
    see [5.a] in Citation.md
    */
    // US 01.06.02
    // as an entrant i want to view a list of my past reservations
    @Test
    fun us_01_06_02_entrant_views_past_reservations() {
        openEntrantReservations("Previous")

        // finished stays show up whether theyre still saved as active or marked past
        waitForText(campsiteOf(myFinishedReservation))
        assertShown(campsiteOf(myFinishedReservation))
        assertShown(campsiteOf(myMarkedPastReservation))
        cardDates(myFinishedReservation).forEach { assertShown(it) }

        // upcoming cancelled and rejected ones dont belong here
        assertNotShown(campsiteOf(myUpcomingReservation))
        assertNotShown(campsiteOf(myToCancelReservation))
        assertNotShown(campsiteOf(myCancelledReservation))
        assertNotShown(campsiteOf(myRejectedReservation))

        // a stay thats over cant be cancelled
        composeTestRule
            .onNodeWithText("Cancel")
            .assertDoesNotExist()

        // and a finished stay isnt still listed as current
        composeTestRule
            .onNodeWithText("Current")
            .performClick()
        waitForText(campsiteOf(myUpcomingReservation))
        assertNotShown(campsiteOf(myFinishedReservation))
        assertNotShown(campsiteOf(myMarkedPastReservation))
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "Implement an android test case for user story 01.07.01", 2026-11-24
    see [6.a] in Citation.md
    */
    // US 01.07.01
    // as an entrant i want to cancel my campsite reservation
    @Test
    fun us_01_07_01_entrant_cancels_reservation() {
        openEntrantReservations("Current")
        waitForText(campsiteOf(myToCancelReservation))

        // the reservation to cancel checks in first so its cancel button is the first one
        composeTestRule
            .onAllNodesWithText("Cancel")
            .onFirst()
            .performClick()

        // backing out of the popup leaves the reservation alone
        composeTestRule
            .onNodeWithText("Cancel reservation?")
            .assertIsDisplayed()
        composeTestRule
            .onNodeWithText("Keep it")
            .performClick()
        composeTestRule
            .onNodeWithText("Cancel reservation?")
            .assertDoesNotExist()
        assertEquals(
            ReservationStatus.ACTIVE.name,
            await(reservationRef.document(myToCancelReservation.id).get()).getString("status"),
        )

        // confirming actually cancels it
        composeTestRule
            .onAllNodesWithText("Cancel")
            .onFirst()
            .performClick()
        composeTestRule
            .onNodeWithText("Yes, cancel")
            .performClick()
        waitForText("was cancelled")
        waitForStatus(myToCancelReservation.id, ReservationStatus.CANCELLED)
        // close the cancelled popup from US 01.07.02 so the tabs can be clicked
        composeTestRule
            .onNodeWithText("OK")
            .performClick()

        // the list reloads without it but the other upcoming stay is still there
        // exact text so the banner that names the campsite doesnt count
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithText(campsiteOf(myToCancelReservation))
                .fetchSemanticsNodes().isEmpty()
        }
        assertShown(campsiteOf(myUpcomingReservation))

        // and it doesnt turn up as previous either
        composeTestRule
            .onNodeWithText("Previous")
            .performClick()
        waitForText(campsiteOf(myFinishedReservation))
        assertNotShown(campsiteOf(myToCancelReservation))
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "Implement an android test case for user story 01.07.01", 2026-11-24
    see [6.a] in Citation.md
    */
    // US 01.07.01
    // a stay thats already over cant be cancelled even though its still saved as active
    @Test
    fun us_01_07_01_entrant_cannot_cancel_finished_stay() {
        var result: Result<Unit>? = null
        val done = CountDownLatch(1)
        Model().cancelReservation(myFinishedReservation) {
            result = it
            done.countDown()
        }
        assertTrue("cancel never answered", done.await(10, TimeUnit.SECONDS))

        assertTrue(result!!.isFailure)
        assertEquals(
            ReservationStatus.ACTIVE.name,
            await(reservationRef.document(myFinishedReservation.id).get()).getString("status"),
        )
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "make the userstorytests" (US 01.05.01), 2026-11-26
    see [8.a] in Citation.md
    */
    // US 01.05.01
    // as an entrant i want to receive confirmation of my campsite reservation
    @Test
    fun us_01_05_01_entrant_gets_reservation_confirmation() {
        val checkIn = LocalDate.now().plusDays(40)
        val checkOut = checkIn.plusDays(2)
        val result = reserve(reserveCampsite, checkIn, checkOut, "2")

        // the reservation is saved as active for this device
        assertTrue("reserve failed: ${result.exceptionOrNull()?.message}", result.isSuccess)
        val saved = await(reservationRef.document(result.getOrThrow().reservation.id).get())
        assertEquals(ReservationStatus.ACTIVE.name, saved.getString("status"))
        assertEquals(deviceId, saved.getString("entrantId"))
        assertEquals(reserveCampsite.id, saved.getString("campsiteId"))
        assertEquals(checkIn.toString(), saved.getString("checkIn"))
        assertEquals(checkOut.toString(), saved.getString("checkOut"))

        // a confirmation is sent naming the campsite and dates
        waitForNotification(reserveCampsite.name, checkIn.toString(), "is confirmed")

        // and the entrant sees it on their notifications screen
        openEntrantNotifications()
        waitForText("${reserveCampsite.name} from $checkIn to $checkOut is confirmed")
        composeTestRule
            .onAllNodesWithText("is confirmed", substring = true)
            .onFirst()
            .assertIsDisplayed()
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "make the userstorytests" (US 01.05.01), 2026-11-26
    see [8.a] in Citation.md
    */
    // US 01.05.01
    // dates someone already booked arent confirmed and nothing is sent
    @Test
    fun us_01_05_01_entrant_not_confirmed_for_booked_dates() {
        val campsite = entrantCampsites.first { it.id == myUpcomingReservation.campsiteId }
        val bookedCheckIn = LocalDate.parse(myUpcomingReservation.checkIn)
        val before = myDocIds(reservationRef)

        // starts on the second night of the existing stay so they overlap
        val result = reserve(campsite, bookedCheckIn.plusDays(1), bookedCheckIn.plusDays(3), "1")

        assertTrue(result.isFailure)
        assertEquals("Those dates aren't available", result.exceptionOrNull()?.message)
        assertEquals(before, myDocIds(reservationRef))
        assertFalse(myNotifications().any { campsite.name in it && "is confirmed" in it })
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "make the userstorytests" (US 01.05.02), 2026-11-26
    see [8.a] in Citation.md
    */
    // US 01.05.02
    // as an entrant i want to receive my reservation by notification or downloadable csv
    @Test
    fun us_01_05_02_entrant_downloads_reservation_csv() {
        openEntrantReservations("Current")
        waitForText(campsiteOf(myToCancelReservation))

        CsvPickerStub().use { picker ->
            // the reservation checking in first is the first card so its csv link is the first one
            composeTestRule
                .onAllNodesWithTag("reservationCsv")
                .onFirst()
                .performClick()
            waitForText("CSV saved")

            assertEquals("reservation-${myToCancelReservation.id}.csv", picker.suggestedName)
            val lines = picker.lines()
            assertEquals(2, lines.size)
            assertEquals(Reservation.CSV_HEADER, lines[0])
            assertEquals(
                myToCancelReservation.toCsvRow(campsiteOf(myToCancelReservation)),
                lines[1],
            )
            assertTrue(lines[1].endsWith(",ACTIVE"))
        }
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "make the userstorytests" (US 01.05.02), 2026-11-26
    see [8.a] in Citation.md
    */
    // US 01.05.02
    // an entrant who turned notifications off still gets their reservation as a csv
    @Test
    fun us_01_05_02_opted_out_entrant_gets_csv_not_notification() {
        val checkIn = LocalDate.now().plusDays(50)
        val result = reserve(reserveCampsite, checkIn, checkIn.plusDays(2), "3")
        assertTrue("reserve failed: ${result.exceptionOrNull()?.message}", result.isSuccess)

        // give the model time to have sent one if it was going to
        Thread.sleep(3_000)
        assertFalse(myNotifications().any { reserveCampsite.name in it })

        // the csv for that reservation still has everything in it
        val lines = result.getOrThrow().toCsv().trimEnd().lines()
        assertEquals(Reservation.CSV_HEADER, lines[0])
        assertTrue(lines[1].startsWith("${result.getOrThrow().reservation.id},${reserveCampsite.name},"))
        assertTrue(lines[1].contains(",$checkIn,"))
        assertTrue(lines[1].endsWith(",3,ACTIVE"))
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "make the userstorytests" (US 01.07.02), 2026-11-26
    see [8.a] in Citation.md
    */
    // US 01.07.02
    // as an entrant i want to receive confirmation of cancellation by notification or downloadable csv
    @Test
    fun us_01_07_02_entrant_gets_cancellation_notification() {
        cancelFirstCurrentReservation()

        // the app confirms it straight away
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithTag("cancelConfirmation")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule
            .onNodeWithText("Reservation cancelled")
            .assertIsDisplayed()
        waitForStatus(myToCancelReservation.id, ReservationStatus.CANCELLED)

        // and sends a notification naming the campsite and dates
        val campsite = campsiteOf(myToCancelReservation)
        waitForNotification(campsite, myToCancelReservation.checkIn, "was cancelled")

        // which shows on the notifications screen
        composeTestRule
            .onNodeWithText("OK")
            .performClick()
        composeTestRule
            .onNodeWithTag("Home")
            .performClick()
        openEntrantNotifications()
        waitForText("$campsite from ${myToCancelReservation.checkIn}")
        composeTestRule
            .onAllNodesWithText("was cancelled", substring = true)
            .onFirst()
            .assertIsDisplayed()
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "make the userstorytests" (US 01.07.02), 2026-11-26
    see [8.a] in Citation.md
    */
    // US 01.07.02
    // an entrant who turned notifications off can download the cancellation as a csv instead
    @Test
    fun us_01_07_02_opted_out_entrant_downloads_cancellation_csv() {
        cancelFirstCurrentReservation()
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithTag("downloadCancellationCsv")
                .fetchSemanticsNodes().isNotEmpty()
        }
        waitForStatus(myToCancelReservation.id, ReservationStatus.CANCELLED)

        CsvPickerStub().use { picker ->
            composeTestRule
                .onNodeWithTag("downloadCancellationCsv")
                .performClick()
            waitForText("CSV saved")

            assertEquals("cancellation-${myToCancelReservation.id}.csv", picker.suggestedName)
            val lines = picker.lines()
            assertEquals(Reservation.CSV_HEADER, lines[0])
            assertTrue(lines[1].startsWith("${myToCancelReservation.id},${campsiteOf(myToCancelReservation)},"))
            assertTrue(lines[1].endsWith(",CANCELLED"))
        }

        // they turned notifications off so none was sent
        Thread.sleep(3_000)
        assertFalse(myNotifications().any { "was cancelled" in it })
    }

    /* START AI-generated implementation here [2] */
    @Test
    fun us_02_04_01_owner_lists_campsite_in_lottery_for_period() {
        val dates = lotteryDates()
        val lottery = createLottery(listOf(firstLotteryCampsite.id), dates = dates)

        // lotteries can have more than one owner so ownerId is a list now, see [30.a] in Citation.md
        assertEquals(listOf(deviceId), lottery.ownerId)
        assertEquals(listOf(firstLotteryCampsite.id), lottery.campsiteIds)
        assertEquals(LotteryStatus.INACTIVE, lottery.status) // [7.n]
        assertEquals(dates[0], lottery.registrationStart)
        assertEquals(dates[1], lottery.registrationEnd)
        assertEquals(dates[2], lottery.bookingStart)
        assertEquals(dates[3], lottery.bookingEnd)
        assertEquals(
            lottery.id,
            await(campsiteRef.document(firstLotteryCampsite.id).get()).getString("lotteryId"),
        )
    }

    @Test
    fun us_02_04_02_owner_lists_multiple_campsites_in_one_lottery() {
        val lottery = createLottery(
            listOf(firstLotteryCampsite.id, secondLotteryCampsite.id),
        )

        assertEquals(
            setOf(firstLotteryCampsite.id, secondLotteryCampsite.id),
            lottery.campsiteIds.toSet(),
        )
        assertEquals(
            lottery.id,
            await(campsiteRef.document(firstLotteryCampsite.id).get()).getString("lotteryId"),
        )
        assertEquals(
            lottery.id,
            await(campsiteRef.document(secondLotteryCampsite.id).get()).getString("lotteryId"),
        )
    }

    @Test
    fun us_02_04_03_owner_sets_registration_period() {
        val dates = lotteryDates()
        val lottery = createLottery(listOf(firstLotteryCampsite.id), dates = dates)
        val saved = await(lotteryRef.document(lottery.id).get())

        assertEquals(dates[0], saved.getString("registrationStart"))
        assertEquals(dates[1], saved.getString("registrationEnd"))
        assertTrue(lottery.registrationOpenOn(LocalDate.parse(dates[0])))
        assertFalse(lottery.registrationOpenOn(LocalDate.parse(dates[1])))
    }

    @Test
    fun us_02_04_04_owner_sets_booking_period() {
        val dates = lotteryDates()
        val lottery = createLottery(listOf(firstLotteryCampsite.id), dates = dates)
        val saved = await(lotteryRef.document(lottery.id).get())

        assertEquals(dates[2], saved.getString("bookingStart"))
        assertEquals(dates[3], saved.getString("bookingEnd"))
        assertTrue(lottery.bookingOpenOn(LocalDate.parse(dates[2])))
        assertFalse(lottery.bookingOpenOn(LocalDate.parse(dates[3])))
    }

    @Test
    fun us_02_04_05_owner_sets_number_of_lottery_winners() {
        val dates = lotteryDates()
        val model = Model().apply { setDeviceInformation(deviceId) }
        val completed = CountDownLatch(1)
        var result: Result<Lottery>? = null

        AddEditLotteryController(model).onSave(
            campsites = listOf(firstLotteryCampsite.id),
            numWinners = "4",
            waitlistCapacity = "",
            registrationStart = dates[0],
            registrationEnd = dates[1],
            bookingStart = dates[2],
            bookingEnd = dates[3],
        ) {
            result = it
            completed.countDown()
        }

        assertTrue("lottery creation never answered", completed.await(10, TimeUnit.SECONDS))
        assertTrue("lottery creation failed: ${result?.exceptionOrNull()?.message}", result!!.isSuccess)
        val lottery = result!!.getOrThrow()
        assertEquals(4, lottery.numWinners)
        assertEquals(0, lottery.waitlistCapacity)
        val saved = await(lotteryRef.document(lottery.id).get())
        assertEquals(4L, saved.getLong("numWinners"))
        assertEquals(0L, saved.getLong("waitlistCapacity"))
    }

    @Test
    fun us_02_04_06_owner_updates_lottery_listing() {
        val original = createLottery( // START [7.n]
            listOf(firstLotteryCampsite.id),
            dates = lotteryDates(startOffset = -1),
        ) // END [7.n]
        val updatedDates = lotteryDates(startOffset = 60)
        val updated = Lottery(
            id = original.id,
            ownerId = original.ownerId,
            campsiteIds = original.campsiteIds,
            registrationStart = updatedDates[0],
            registrationEnd = updatedDates[1],
            bookingStart = updatedDates[2],
            bookingEnd = updatedDates[3],
            numWinners = 3,
            waitlistCapacity = 8,
            status = original.status,
        )
        var result: Result<Lottery>? = null  // [17.n]
        val completed = CountDownLatch(1)
        Model().apply { setDeviceInformation(deviceId) }.updateLottery(  // [17.n]
            lotteryId = updated.id,
            campsiteIds = updated.campsiteIds,
            registrationStart = updatedDates[0],
            registrationEnd = updatedDates[1],
            bookingStart = updatedDates[2],
            bookingEnd = updatedDates[3],
            numWinners = updated.numWinners,
            waitlistCapacity = updated.waitlistCapacity,
            name = updated.name,
        ) {
            result = it
            completed.countDown()
        }

        assertTrue("lottery update never answered", completed.await(10, TimeUnit.SECONDS))
        assertTrue("lottery update failed: ${result?.exceptionOrNull()?.message}", result!!.isSuccess)
        assertEquals(updated.campsiteIds, result!!.getOrThrow().campsiteIds)  // [17.n]
        val saved = await(lotteryRef.document(original.id).get())
        assertEquals(updatedDates[0], saved.getString("registrationStart"))
        assertEquals(updatedDates[1], saved.getString("registrationEnd"))
        assertEquals(updatedDates[2], saved.getString("bookingStart"))
        assertEquals(updatedDates[3], saved.getString("bookingEnd"))
        assertEquals(LotteryStatus.INACTIVE.name, saved.getString("status")) // [7.n]
        assertEquals(3L, saved.getLong("numWinners"))
        assertEquals(8L, saved.getLong("waitlistCapacity"))
    }

    @Test
    fun us_02_04_07_owner_can_set_optional_waitlist_capacity() {
        val unlimited = createLottery(listOf(firstLotteryCampsite.id))
        val capped = createLottery(
            listOf(secondLotteryCampsite.id),
            waitlistCapacity = 5,
        )

        assertEquals(0, unlimited.waitlistCapacity)
        assertEquals(0L, await(lotteryRef.document(unlimited.id).get()).getLong("waitlistCapacity"))
        assertEquals(5, capped.waitlistCapacity)
        assertEquals(5L, await(lotteryRef.document(capped.id).get()).getLong("waitlistCapacity"))
    }
    /* END AI-generated implementation here [2]  */

    // START citation [6]
    // US 02.09.01
    // as a campsite owner i want to view entrants on my campsite lottery waitlist
    @Test
    fun us_02_09_01_owner_views_lottery_waitlist() {
        val lottery = createLottery(listOf(firstLotteryCampsite.id))
        val entrants = listOf(
            User(deviceId = "us-02-09-01-waiting-$deviceId", name = "US 02.09.01 Waiting Entrant"),
            User(deviceId = "us-02-09-01-selected-$deviceId", name = "US 02.09.01 Selected Entrant"),
        )
        val entries = listOf(
            WaitlistEntry(entrants[0].deviceId, lottery.id, EntryStatus.WAITING),
            WaitlistEntry(entrants[1].deviceId, lottery.id, EntryStatus.SELECTED),
        )
        val waitlistTag = "lotteryWaitlist-${lottery.id}"
        try {
            entrants.forEach { await(usersRef.document(it.deviceId).set(it)) }
            await(lotteryRef.document(lottery.id).update(
                mapOf(
                    "name" to "US 02.09.01 Lottery $deviceId",
                    "waitlist" to entries,
                    "entrantIds" to entrants.map { it.deviceId },
                ),
            ))
            composeTestRule.waitUntil(10_000) {
                composeTestRule.onAllNodesWithTag("Lotteries")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithTag("Lotteries").performClick()
            composeTestRule.onNodeWithTag("Header: Lotteries").assertIsDisplayed()
            composeTestRule.onNodeWithTag(waitlistTag).performClick()
            composeTestRule.onNodeWithTag("Header: Waitlist").assertIsDisplayed()
            waitForText(entrants[0].name)
            assertShown(entrants[0].name)
            assertShown(entrants[1].name)
            composeTestRule.onNodeWithText(EntryStatus.WAITING.toString()).assertIsDisplayed()
            composeTestRule.onNodeWithText(EntryStatus.SELECTED.toString()).assertIsDisplayed()
        } finally {
            await(lotteryRef.document(lottery.id).delete())
            entrants.forEach { await(usersRef.document(it.deviceId).delete()) }
        }
    } // END citation [6]

    /* The following function is from Anthropic, Claude Opus 5.5, "ok lets do # 17" (US 02.10.02), 2026-11-27
    */
    // US 02.10.02
    // as a campsite owner i want to view a list of all notifications i have sent
    @Test
    fun us_02_10_02_owner_views_sent_notifications() {
        // rejecting tells the entrant, so the owner has sent them a notification
        openOwnerReservations("Active")
        waitForText(nameOf(toRejectReservation))
        composeTestRule
            .onNodeWithTag("rejectReservation-${toRejectReservation.id}")
            .performClick()
        composeTestRule
            .onNodeWithText("Yes, reject")
            .performClick()
        waitForNotificationTo(toRejectReservation.entrantId, "rejected", testCampsite.name)

        // it shows up on the sent notifications screen from the owner home
        composeTestRule
            .onNodeWithText("Home")
            .performClick()
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithTag("Sent Notifications")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule
            .onNodeWithTag("Sent Notifications")
            .performClick()
        composeTestRule
            .onNodeWithTag("Header: Sent Notifications")
            .assertExists()
        waitForText("was rejected by the campsite owner")
        composeTestRule
            .onAllNodesWithText(testCampsite.name, substring = true)
            .onFirst()
            .assertIsDisplayed()
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "ok lets do # 17" (US 02.10.02), 2026-11-27
    */
    // US 02.10.02
    // only notifications the owner sent are listed, not ones the app sent on its own
    @Test
    fun us_02_10_02_sent_list_only_has_owners_notifications() {
        // the app confirms a reservation by itself so that one has no sender
        assertTrue(reserve(reserveCampsite, LocalDate.now().plusDays(40), LocalDate.now().plusDays(42), "2").isSuccess)
        waitForNotification("is confirmed", reserveCampsite.name)

        // the owner rejecting a stay is sent by the owner
        val model = Model().apply { setDeviceInformation(deviceId) }
        val rejected = CountDownLatch(1)
        model.rejectReservation(toRejectReservation) { rejected.countDown() }
        assertTrue("reject never answered", rejected.await(10, TimeUnit.SECONDS))
        waitForNotificationTo(toRejectReservation.entrantId, "rejected", testCampsite.name)

        var sent: List<com.example.code.model.Notification> = emptyList()
        val loaded = CountDownLatch(1)
        model.getSentNotifications {
            sent = it
            loaded.countDown()
        }
        assertTrue("sent notifications never loaded", loaded.await(10, TimeUnit.SECONDS))

        assertTrue(sent.any { "rejected" in it.content && testCampsite.name in it.content })
        assertTrue(sent.all { it.ownerId == deviceId })
        assertFalse(sent.any { "is confirmed" in it.content })
    }

    // see [22.a] in Citation.md
    // saves a notification to the log entrant straight into firestore like the app would have sent it
    private fun seedLog(key: String, type: NotificationType, sentAt: LocalDateTime, delivered: Boolean): Notification {
        val notification = Notification(
            id = "us-03-08-$key-$deviceId",
            entrantId = logEntrant.deviceId,
            content = "US 03.08.01 $key notification",
            timestamp = sentAt.truncatedTo(ChronoUnit.SECONDS).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
            type = type,
            delivered = delivered,
            campsiteName = logCampsite,
        )
        await(notificationRef.document(notification.id).set(notification))
        return notification
    }

    // goes from the admin home to the notification logs and searches for something so only the tests rows show
    private fun openNotificationLogs(search: String) {
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithTag("Notification Logs")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule
            .onNodeWithTag("Notification Logs")
            .performClick()
        composeTestRule
            .onNodeWithTag("Header: Notification Logs")
            .assertExists()
        composeTestRule
            .onNodeWithTag("logSearch")
            .performTextInput(search)
    }

    // waits for a log row to load
    private fun waitForLogRow(id: String) {
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithTag("logRow-$id")
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    // US 03.08.01
    // as an administrator i want to review logs of all notifications
    // each row says what it was, who got it, what campsite and if it was delivered
    @Test
    fun us_03_08_01_admin_reviews_notification_logs() {
        val delivered = seedLog("reservation", NotificationType.RESERVATION, LocalDateTime.now(), delivered = true)
        val heldBack = seedLog("lottery", NotificationType.LOTTERY, LocalDateTime.now().minusDays(3), delivered = false)

        openNotificationLogs(logCampsite)
        waitForLogRow(delivered.id)
        waitForLogRow(heldBack.id)

        // what it said and who it went to about which campsite
        composeTestRule
            .onNodeWithText(delivered.content)
            .assertIsDisplayed()
        composeTestRule
            .onNodeWithText(heldBack.content)
            .assertIsDisplayed()
        composeTestRule
            .onAllNodesWithText("To: ${logEntrant.name} · $logCampsite")
            .onFirst()
            .assertIsDisplayed()

        // whether it reached them
        composeTestRule
            .onNodeWithTag("logStatus-${delivered.id}")
            .assertTextEquals("Delivered")
        composeTestRule
            .onNodeWithTag("logStatus-${heldBack.id}")
            .assertTextEquals("Not sent: notifications off")

        // split into today and earlier like the mockup
        composeTestRule
            .onNodeWithTag("logSection-Today")
            .assertIsDisplayed()
        composeTestRule
            .onNodeWithTag("logSection-Earlier")
            .assertIsDisplayed()
    }

    // US 03.08.01
    // the admin can filter the log by type and search it by recipient or campsite
    @Test
    fun us_03_08_01_admin_filters_notification_logs() {
        val reservation = seedLog("reservation", NotificationType.RESERVATION, LocalDateTime.now(), delivered = true)
        val lottery = seedLog("lottery", NotificationType.LOTTERY, LocalDateTime.now().minusHours(1), delivered = true)
        val message = seedLog("message", NotificationType.MESSAGE, LocalDateTime.now().minusHours(2), delivered = true)

        openNotificationLogs(logCampsite)
        waitForLogRow(reservation.id)
        waitForLogRow(lottery.id)
        waitForLogRow(message.id)

        // the lottery chip only shows lottery notifications
        composeTestRule
            .onNodeWithTag("logFilter-Lottery")
            .performClick()
        composeTestRule
            .onNodeWithTag("logRow-${lottery.id}")
            .assertIsDisplayed()
        composeTestRule
            .onNodeWithTag("logRow-${reservation.id}")
            .assertDoesNotExist()
        composeTestRule
            .onNodeWithTag("logRow-${message.id}")
            .assertDoesNotExist()

        // all brings them back
        composeTestRule
            .onNodeWithTag("logFilter-All")
            .performClick()
        waitForLogRow(reservation.id)
        waitForLogRow(message.id)

        // searching by who it went to finds them too
        composeTestRule
            .onNodeWithTag("clearLogSearch")
            .performClick()
        composeTestRule
            .onNodeWithTag("logSearch")
            .performTextInput(logEntrant.name)
        waitForLogRow(reservation.id)
        waitForLogRow(lottery.id)

        // and a search nobody matches says so
        composeTestRule
            .onNodeWithTag("clearLogSearch")
            .performClick()
        composeTestRule
            .onNodeWithTag("logSearch")
            .performTextInput("nobody is called this $deviceId")
        composeTestRule
            .onNodeWithText("No notifications match")
            .assertIsDisplayed()
    }

    // US 03.08.01
    // a notification the app really sends shows in the log with its type and campsite
    @Test
    fun us_03_08_01_sent_notification_shows_in_log() {
        val checkIn = LocalDate.now().plusDays(60)
        assertTrue(reserve(reserveCampsite, checkIn, checkIn.plusDays(2), "2").isSuccess)
        waitForNotification("is confirmed", reserveCampsite.name)

        openNotificationLogs(reserveCampsite.name)
        composeTestRule
            .onNodeWithTag("logFilter-Reservation")
            .performClick()
        waitForText("$checkIn to ${checkIn.plusDays(2)} is confirmed")
        composeTestRule
            .onAllNodesWithText("To: US Test ADMIN · ${reserveCampsite.name}")
            .onFirst()
            .assertIsDisplayed()
        composeTestRule
            .onAllNodesWithText("Delivered")
            .onFirst()
            .assertIsDisplayed()
    }

    // US 03.08.01
    // someone with notifications off doesnt get it but the admin still sees it was held back
    @Test
    fun us_03_08_01_opted_out_notification_is_logged_not_delivered() {
        val model = Model().apply { setDeviceInformation(deviceId) }
        val content = "US 03.08.01 held back ${System.currentTimeMillis()}"
        model.notifyUser(content, deviceId, type = NotificationType.RESERVATION, campsiteName = logCampsite)

        // the model doesnt hand back a task so keep checking until its saved
        val giveUpAt = System.currentTimeMillis() + 10_000
        var saved: Notification? = null
        while (saved == null) {
            saved = await(notificationRef.whereEqualTo("entrantId", deviceId).get())
                .toObjects(Notification::class.java).firstOrNull { it.content == content }
            check(saved != null || System.currentTimeMillis() < giveUpAt) { "notification was never logged" }
            if (saved == null) Thread.sleep(250)
        }
        val logged = checkNotNull(saved)
        assertFalse(logged.delivered)
        assertEquals(NotificationType.RESERVATION, logged.type)

        // the user never sees it
        var mine: List<Notification> = emptyList()
        val gotMine = CountDownLatch(1)
        model.getNotifications(deviceId) {
            mine = it
            gotMine.countDown()
        }
        assertTrue("notifications never loaded", gotMine.await(10, TimeUnit.SECONDS))
        assertFalse(mine.any { it.id == logged.id })
        assertFalse(content in myNotifications())

        // but the admin log has it with who it was for
        var logs: List<NotificationLog> = emptyList()
        val gotLogs = CountDownLatch(1)
        model.getNotificationLogs {
            logs = it
            gotLogs.countDown()
        }
        assertTrue("logs never loaded", gotLogs.await(15, TimeUnit.SECONDS))
        val row = logs.first { it.notification.id == logged.id }
        assertEquals("US Test ADMIN", row.recipientName)
        assertEquals(logCampsite, row.about)
    }

    // see [26.a] in Citation.md
    // a campsite with a photo, only made by the image tests so it doesnt show up in anyone elses
    private fun seedImageCampsite(): Campsite {
        val campsite = Campsite(
            id = "us-03-06-site-$deviceId",
            ownerId = imageUploader.deviceId,
            name = "US 03.06.01 Photo Site",
            location = "Test Park",
            imageUrl = "https://example.com/us-03-06-site.png",
        )
        await(campsiteRef.document(campsite.id).set(campsite))
        return campsite
    }

    // goes from the admin home to the images screen and searches so only the tests pictures show
    private fun openImages(search: String) {
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithTag("Browse Images").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule
            .onNodeWithTag("Browse Images")
            .performClick()
        composeTestRule
            .onNodeWithTag("Header: Images")
            .assertExists()
        composeTestRule
            .onNodeWithTag("imageSearch")
            .performTextInput(search)
    }

    private fun waitForTag(tag: String) {
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForTagGone(tag: String) {
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty()
        }
    }

    // US 03.06.01
    // as an administrator i want to browse uploaded images so i can remove them if necessary
    // campsite photos and profile pictures each have a tab and the search finds the uploader
    @Test
    fun us_03_06_01_admin_browses_images() {
        val campsite = seedImageCampsite()
        try {
            val siteTile = "imageTile-CAMPSITE-${campsite.id}"
            val profileTile = "imageTile-PROFILE-${imageUploader.deviceId}"
            openImages("US 03.06.01")

            // campsite photos is the first tab
            waitForTag(siteTile)
            composeTestRule
                .onNodeWithText(campsite.name)
                .assertIsDisplayed()
            composeTestRule
                .onNodeWithTag("imageCount")
                .assertTextEquals("1 campsite photo · newest first")
            composeTestRule
                .onNodeWithTag(profileTile)
                .assertDoesNotExist()

            // the profile pictures tab has the uploaders picture and not the campsite
            composeTestRule
                .onNodeWithText("Profile pictures")
                .performClick()
            waitForTag(profileTile)
            composeTestRule
                .onNodeWithTag(siteTile)
                .assertDoesNotExist()

            // back on campsite photos searching by who uploaded it finds the campsite photo
            composeTestRule
                .onNodeWithText("Campsite photos")
                .performClick()
            composeTestRule
                .onNodeWithTag("clearImageSearch")
                .performClick()
            composeTestRule
                .onNodeWithTag("imageSearch")
                .performTextInput(imageUploader.name)
            waitForTag(siteTile)

            // and a search nobody matches says so
            composeTestRule
                .onNodeWithTag("clearImageSearch")
                .performClick()
            composeTestRule
                .onNodeWithTag("imageSearch")
                .performTextInput("nobody is called this $deviceId")
            composeTestRule
                .onNodeWithText("No pictures match")
                .assertIsDisplayed()
        } finally {
            await(campsiteRef.document(campsite.id).delete())
        }
    }

    // US 03.03.01
    // as an administrator i want to remove images, cancel keeps it and remove takes it off the campsite
    @Test
    fun us_03_03_01_admin_removes_campsite_image() {
        val campsite = seedImageCampsite()
        try {
            val tile = "imageTile-CAMPSITE-${campsite.id}"
            openImages(campsite.name)
            waitForTag(tile)

            // cancel leaves it alone
            composeTestRule
                .onNodeWithTag("removeImage-CAMPSITE-${campsite.id}")
                .performClick()
            composeTestRule
                .onNodeWithText("Remove picture?")
                .assertIsDisplayed()
            composeTestRule
                .onNodeWithText("Cancel")
                .performClick()
            composeTestRule
                .onNodeWithTag(tile)
                .assertIsDisplayed()
            assertEquals(campsite.imageUrl, await(campsiteRef.document(campsite.id).get()).getString("imageUrl"))

            // remove takes the photo off and the campsite stays
            composeTestRule
                .onNodeWithTag("removeImage-CAMPSITE-${campsite.id}")
                .performClick()
            composeTestRule
                .onNodeWithTag("confirmRemoveImage")
                .performClick()
            waitForTagGone(tile)
            val saved = await(campsiteRef.document(campsite.id).get())
            assertEquals(null, saved.getString("imageUrl"))
            assertEquals(campsite.name, saved.getString("name"))
        } finally {
            await(campsiteRef.document(campsite.id).delete())
        }
    }

    // US 03.03.01
    // removing a profile picture only takes the picture, the profile stays
    @Test
    fun us_03_03_01_admin_removes_profile_image() {
        val tile = "imageTile-PROFILE-${imageUploader.deviceId}"
        openImages(imageUploader.name)
        composeTestRule
            .onNodeWithText("Profile pictures")
            .performClick()
        waitForTag(tile)

        composeTestRule
            .onNodeWithTag("removeImage-PROFILE-${imageUploader.deviceId}")
            .performClick()
        composeTestRule
            .onNodeWithTag("confirmRemoveImage")
            .performClick()
        waitForTagGone(tile)

        val saved = await(usersRef.document(imageUploader.deviceId).get())
        assertTrue(saved.exists())
        assertEquals(null, saved.getString("profileImageUrl"))
        assertEquals(imageUploader.name, saved.getString("name"))
    }

    /* The following functions are from Anthropic, Claude Opus 5.5, "go ahead ona new branch off dev" (notification types for lottery invites), 2026-11-28
    */
    // another owner's lottery that this device gets invited to, its id ends in the device id so tests dont share it                                   // [17.n]
    private var createdInviteLotteryId = ""                                                                                                            // [17.n]
    private fun invitingOwnerId() = "us-02-04-08-inviter-$deviceId"                                                                                    // [17.n]
    private fun inviteLotteryId() = createdInviteLotteryId                                                                                             // [17.n]
    private fun inviteDocumentId(campsiteId: String = firstLotteryCampsite.id) = "invite_${inviteLotteryId()}_$campsiteId"                             // [17.n]
    private fun invitingOwnerCampsite() = Campsite(                                                                                                    // [17.n]
        id = "us-02-04-08-owner-site-$deviceId",                                                                                                       // [17.n]
        ownerId = invitingOwnerId(),                                                                                                                   // [17.n]
        name = "US 02.04.08 Inviter Campsite",                                                                                                         // [17.n]
        location = "Test Park",                                                                                                                        // [17.n]
    )                                                                                                                                                  // [17.n]

    // creates a lottery with this device's campsite pending through the same save path as the editor                                                  // [17.n]
    private fun sendInviteToMe(                                                                                                                        // [17.n]
        pendingCampsiteIds: List<String> = listOf(firstLotteryCampsite.id),                                                                            // [17.n]
    ): List<Notification> {                                                                                                                            // [17.n]
        val campsite = invitingOwnerCampsite()                                                                                                         // [17.n]
        val dates = lotteryDates()                                                                                                                     // [17.n]
        await(campsiteRef.document(campsite.id).set(campsite))                                                                                         // [17.n]
        val completed = CountDownLatch(1)                                                                                                              // [17.n]
        var result: Result<Lottery>? = null                                                                                                            // [17.n]
        Model().apply { setDeviceInformation(invitingOwnerId()) }.createLottery(                                                                       // [17.n]
            campsiteIds = listOf(campsite.id),                                                                                                         // [17.n]
            pendingCampsiteIds = pendingCampsiteIds,                                                                                                   // [17.n]
            registrationStart = dates[0],                                                                                                              // [17.n]
            registrationEnd = dates[1],                                                                                                                // [17.n]
            bookingStart = dates[2],                                                                                                                   // [17.n]
            bookingEnd = dates[3],                                                                                                                     // [17.n]
            numWinners = 1,                                                                                                                            // [17.n]
            name = "US 02.04.08 Invite Lottery",                                                                                                       // [17.n]
        ) { saved ->                                                                                                                                   // [17.n]
            result = saved                                                                                                                             // [17.n]
            completed.countDown()                                                                                                                      // [17.n]
        }                                                                                                                                              // [17.n]
        assertTrue("lottery save never answered", completed.await(10, TimeUnit.SECONDS))                                                               // [17.n]
        createdInviteLotteryId = result!!.getOrThrow().id                                                                                              // [17.n]
        return pendingCampsiteIds.map { campsiteId ->                                                                                                  // [17.n]
            await(notificationRef.document(inviteDocumentId(campsiteId)).get()).toObject(Notification::class.java)!!                                   // [17.n]
        }                                                                                                                                              // [17.n]
    }                                                                                                                                                  // [17.n]

    // removes the test invite, lottery, campsite locks, and notification pointer                                                                      // [17.n]
    private fun deleteInviteLottery() {                                                                                                                // [17.n]
        if (createdInviteLotteryId.isNotBlank()) {                                                                                                     // [17.n]
            listOf(firstLotteryCampsite.id, secondLotteryCampsite.id).forEach { campsiteId ->                                                          // [17.n]
                val inviteId = inviteDocumentId(campsiteId)                                                                                            // [17.n]
                await(notificationRef.document(inviteId).delete())                                                                                     // [17.n]
                await(userDoc.update("notifications", FieldValue.arrayRemove(inviteId)))                                                               // [17.n]
            }                                                                                                                                          // [17.n]
            await(lotteryRef.document(inviteLotteryId()).delete())                                                                                     // [17.n]
        }                                                                                                                                              // [17.n]
        await(campsiteRef.document(firstLotteryCampsite.id).update(mapOf("lotteryId" to "", "pendingLotteryId" to "")))                                // [17.n]
        await(campsiteRef.document(secondLotteryCampsite.id).update(mapOf("lotteryId" to "", "pendingLotteryId" to "")))                               // [17.n]
        await(campsiteRef.document(invitingOwnerCampsite().id).update("lotteryId", ""))                                                                // [17.n]
        createdInviteLotteryId = ""                                                                                                                    // [17.n]
    }                                                                                                                                                  // [17.n]

    // goes from the owner home to notifications and waits for the campsite-specific invite                                                            // [17.n]
    private fun openInviteInNotifications() {                                                                                                          // [17.n]
        composeTestRule.waitUntil(10_000) {                                                                                                            // [17.n]
            composeTestRule.onAllNodesWithTag("Reservations").fetchSemanticsNodes().isNotEmpty()                                                       // [17.n]
        }                                                                                                                                              // [17.n]
        composeTestRule.onNodeWithContentDescription("Notifications").performClick()                                                                   // [17.n]
        waitForText(firstLotteryCampsite.name)                                                                                                         // [17.n]
    }                                                                                                                                                  // [17.n]

    // waits until the answered invite is gone from firestore                                                                                          // [17.n]
    private fun waitForNotificationDeleted(id: String) {                                                                                               // [17.n]
        val giveUpAt = System.currentTimeMillis() + 10_000                                                                                             // [17.n]
        while (await(notificationRef.document(id).get()).exists()) {                                                                                   // [17.n]
            check(System.currentTimeMillis() < giveUpAt) { "Invite notification $id was never deleted" }                                               // [17.n]
            Thread.sleep(250)                                                                                                                          // [17.n]
        }                                                                                                                                              // [17.n]
    }                                                                                                                                                  // [17.n]

    // the save keeps a foreign campsite pending and out of the official campsite ids until accepted                                                   // [17.n]
    @Test                                                                                                                                              // [17.n]
    fun us_02_04_08_owner_saves_foreign_campsite_as_pending() {                                                                                        // [17.n]
        try {                                                                                                                                          // [17.n]
            val invite = sendInviteToMe().single()                                                                                                     // [17.n]
            val lottery = await(lotteryRef.document(inviteLotteryId()).get()).toObject(Lottery::class.java)!!                                          // [17.n]
            assertEquals(inviteDocumentId(firstLotteryCampsite.id), invite.id)                                                                         // [17.n]
            assertEquals(listOf(invitingOwnerCampsite().id), lottery.campsiteIds)                                                                      // [17.n]
            assertEquals(listOf(firstLotteryCampsite.id), lottery.pendingCampsiteIds)                                                                  // [17.n]
            assertEquals(listOf(invitingOwnerId()), lottery.ownerId)                                                                                   // [17.n]
            val campsite = await(campsiteRef.document(firstLotteryCampsite.id).get())                                                                  // [17.n]
            assertEquals("", campsite.getString("lotteryId"))                                                                                          // [17.n]
            assertEquals(inviteLotteryId(), campsite.getString("pendingLotteryId"))                                                                    // [17.n]
        } finally {                                                                                                                                    // [17.n]
            deleteInviteLottery()                                                                                                                      // [17.n]
        }                                                                                                                                              // [17.n]
    }                                                                                                                                                  // [17.n]

    // a separate invitation is sent for each selected campsite, even when they share an owner                                                         // [17.n]
    @Test                                                                                                                                              // [17.n]
    fun us_02_04_08_owner_sends_one_invite_per_campsite() {                                                                                            // [17.n]
        try {                                                                                                                                          // [17.n]
            val invites = sendInviteToMe(listOf(firstLotteryCampsite.id, secondLotteryCampsite.id))                                                    // [17.n]
            assertEquals(2, invites.size)                                                                                                              // [17.n]
            assertEquals(setOf(firstLotteryCampsite.id, secondLotteryCampsite.id), invites.map { it.campsiteId }.toSet())                              // [17.n]
            assertEquals(setOf(inviteDocumentId(firstLotteryCampsite.id), inviteDocumentId(secondLotteryCampsite.id)), invites.map { it.id }.toSet())  // [17.n]
            val lottery = await(lotteryRef.document(inviteLotteryId()).get()).toObject(Lottery::class.java)!!                                          // [17.n]
            assertEquals(setOf(firstLotteryCampsite.id, secondLotteryCampsite.id), lottery.pendingCampsiteIds.toSet())                                 // [17.n]
            assertTrue(lottery.campsiteIds.none { it in lottery.pendingCampsiteIds })                                                                  // [17.n]
        } finally {                                                                                                                                    // [17.n]
            deleteInviteLottery()                                                                                                                      // [17.n]
        }                                                                                                                                              // [17.n]
    }                                                                                                                                                  // [17.n]

    // accepting promotes the campsite into the official list and adds its owner to the lottery                                                        // [17.n]
    @Test                                                                                                                                              // [17.n]
    fun us_02_04_08_owner_accepts_lottery_invite_from_notification() {                                                                                 // [17.n]
        try {                                                                                                                                          // [17.n]
            val invite = sendInviteToMe().single()                                                                                                     // [17.n]
            openInviteInNotifications()                                                                                                                // [17.n]
            composeTestRule.onNodeWithTag("acceptInvite-${invite.id}").performClick()                                                                  // [17.n]
            waitForNotificationDeleted(invite.id)                                                                                                      // [17.n]
            val lottery = await(lotteryRef.document(inviteLotteryId()).get()).toObject(Lottery::class.java)!!                                          // [17.n]
            assertEquals(setOf(invitingOwnerId(), deviceId), lottery.ownerId.toSet())                                                                  // [17.n]
            assertEquals(setOf(invitingOwnerCampsite().id, firstLotteryCampsite.id), lottery.campsiteIds.toSet())                                      // [17.n]
            assertTrue(lottery.pendingCampsiteIds.isEmpty())                                                                                           // [17.n]
            val campsite = await(campsiteRef.document(firstLotteryCampsite.id).get())                                                                  // [17.n]
            assertEquals(inviteLotteryId(), campsite.getString("lotteryId"))                                                                           // [17.n]
            assertEquals("", campsite.getString("pendingLotteryId"))                                                                                   // [17.n]
            composeTestRule.waitUntil(10_000) {                                                                                                        // [17.n]
                composeTestRule.onAllNodesWithTag("acceptInvite-${invite.id}").fetchSemanticsNodes().isEmpty()                                         // [17.n]
            }                                                                                                                                          // [17.n]
        } finally {                                                                                                                                    // [17.n]
            deleteInviteLottery()                                                                                                                      // [17.n]
        }                                                                                                                                              // [17.n]
    }                                                                                                                                                  // [17.n]

    // declining removes the pending campsite and releases it for another lottery                                                                      // [17.n]
    @Test                                                                                                                                              // [17.n]
    fun us_02_04_08_owner_declines_lottery_invite_from_notification() {                                                                                // [17.n]
        try {                                                                                                                                          // [17.n]
            val invite = sendInviteToMe().single()                                                                                                     // [17.n]
            openInviteInNotifications()                                                                                                                // [17.n]
            composeTestRule.onNodeWithTag("declineInvite-${invite.id}").performClick()                                                                 // [17.n]
            waitForNotificationDeleted(invite.id)                                                                                                      // [17.n]
            val lottery = await(lotteryRef.document(inviteLotteryId()).get()).toObject(Lottery::class.java)!!                                          // [17.n]
            assertEquals(listOf(invitingOwnerId()), lottery.ownerId)                                                                                   // [17.n]
            assertEquals(listOf(invitingOwnerCampsite().id), lottery.campsiteIds)                                                                      // [17.n]
            assertTrue(lottery.pendingCampsiteIds.isEmpty())                                                                                           // [17.n]
            val campsite = await(campsiteRef.document(firstLotteryCampsite.id).get())                                                                  // [17.n]
            assertEquals("", campsite.getString("lotteryId"))                                                                                          // [17.n]
            assertEquals("", campsite.getString("pendingLotteryId"))                                                                                   // [17.n]
        } finally {                                                                                                                                    // [17.n]
            deleteInviteLottery()                                                                                                                      // [17.n]
        }                                                                                                                                              // [17.n]
    }                                                                                                                                                  // [17.n]

    /* The following functions are from Anthropic, Claude Opus 5.5, "nathaniel gave me the go to finish up #29, #35, #38 lets sdo that" (automatic lottery draw), 2026-11-28
    */
    private fun drawLotteryId() = "us-02-05-lottery-$deviceId"

    // this device owns a lottery with two seeded entrants waiting and one winner spot
    private fun seedDrawLottery(registrationEndDaysFromNow: Long): Lottery {
        val today = LocalDate.now()
        val lottery = Lottery(
            name = "Pine Test",
            id = drawLotteryId(),
            ownerId = listOf(deviceId),
            campsiteIds = listOf(firstLotteryCampsite.id),
            registrationStart = today.minusDays(10).toString(),
            registrationEnd = today.plusDays(registrationEndDaysFromNow).toString(),
            bookingStart = today.plusDays(30).toString(),
            bookingEnd = today.plusDays(35).toString(),
            numWinners = 1,
            waitlist = seededEntrants.take(2).map { WaitlistEntry(deviceId = it.deviceId, lotteryId = drawLotteryId()) },
        )
        await(lotteryRef.document(lottery.id).set(lottery))
        return lottery
    }

    // runs the automatic draw from a device and waits until the lottery is drawn
    private fun runAutomaticDrawFrom(drawingDeviceId: String): Lottery {
        Model().apply { setDeviceInformation(drawingDeviceId) }.drawEndedLotteries()
        val giveUpAt = System.currentTimeMillis() + 10_000
        while (true) {
            val saved = await(lotteryRef.document(drawLotteryId()).get()).toObject(Lottery::class.java)!!
            if (saved.status == LotteryStatus.DRAWN) return saved
            check(System.currentTimeMillis() < giveUpAt) { "Lottery was never drawn" }
            Thread.sleep(250)
        }
    }

    // the seeded entrants notifications are cleaned by the seed rule but the lottery isnt
    private fun deleteDrawLottery() {
        await(lotteryRef.document(drawLotteryId()).delete())
    }

    // US 02.05.01
    // once registration ends the lottery is drawn without the owner doing anything
    @Test
    fun us_02_05_01_lottery_drawn_automatically_after_registration_ends() {
        try {
            seedDrawLottery(registrationEndDaysFromNow = -1)
            // an entrants phone does the draw, its whoever opens the app first
            val drawn = runAutomaticDrawFrom(seededEntrants[0].deviceId)

            assertEquals(LotteryStatus.DRAWN, drawn.status)
            assertEquals(1, drawn.waitlist.count { it.status == EntryStatus.SELECTED })
            assertEquals(1, drawn.waitlist.count { it.status == EntryStatus.NOT_SELECTED })
        } finally {
            deleteDrawLottery()
        }
    }

    // US 02.05.01
    // a lottery still taking sign ups is left alone
    @Test
    fun us_02_05_01_lottery_not_drawn_before_registration_ends() {
        try {
            seedDrawLottery(registrationEndDaysFromNow = 3)
            val done = CountDownLatch(1)
            var ready = -1
            Model().apply { setDeviceInformation(deviceId) }.drawEndedLotteries {
                ready = it
                done.countDown()
            }
            assertTrue("draw never answered", done.await(10, TimeUnit.SECONDS))
            Thread.sleep(2_000)

            val saved = await(lotteryRef.document(drawLotteryId()).get()).toObject(Lottery::class.java)!!
            assertEquals(LotteryStatus.OPEN, saved.status)
            assertTrue(saved.waitlist.all { it.status == EntryStatus.WAITING })
            assertTrue(seededEntrants.take(2).all { myNotifications(it.deviceId).none { m -> "Pine Test" in m } })
        } finally {
            deleteDrawLottery()
        }
    }

    // US 02.05.01
    // once registration closes nobody can join, or theyd be stuck waiting on a drawn lottery
    @Test
    fun us_02_05_01_cant_join_after_registration_ends() {
        try {
            val lottery = seedDrawLottery(registrationEndDaysFromNow = 0)
            var joined: Boolean? = null
            val done = CountDownLatch(1)
            Model().apply { setDeviceInformation(deviceId) }.joinWaitlist(lottery) {
                joined = it
                done.countDown()
            }
            assertTrue("join never answered", done.await(10, TimeUnit.SECONDS))
            assertFalse(joined!!)
            val saved = await(lotteryRef.document(drawLotteryId()).get()).toObject(Lottery::class.java)!!
            assertTrue(saved.waitlist.none { it.deviceId == deviceId })
        } finally {
            deleteDrawLottery()
        }
    }

    // US 01.03.01
    // the winner is told they won, and it comes from the owner
    @Test
    fun us_01_03_01_winner_gets_win_notification() {
        try {
            seedDrawLottery(registrationEndDaysFromNow = -1)
            val drawn = runAutomaticDrawFrom(seededEntrants[0].deviceId)
            val winner = drawn.waitlist.single { it.status == EntryStatus.SELECTED }.deviceId

            waitForNotificationTo(winner, "You won the Pine Test lottery")
            val sent = await(notificationRef.whereEqualTo("entrantId", winner).get()).documents
                .single { "Pine Test" in (it.getString("content") ?: "") }
            assertEquals(deviceId, sent.getString("ownerId"))
            assertEquals(drawLotteryId(), sent.getString("lotteryId"))
        } finally {
            deleteDrawLottery()
        }
    }

    // US 01.03.02
    // everyone who didnt win is told, and only once
    @Test
    fun us_01_03_02_others_get_lose_notification() {
        try {
            seedDrawLottery(registrationEndDaysFromNow = -1)
            val drawn = runAutomaticDrawFrom(seededEntrants[0].deviceId)
            val loser = drawn.waitlist.single { it.status == EntryStatus.NOT_SELECTED }.deviceId

            waitForNotificationTo(loser, "You were not selected in the Pine Test lottery")
            assertTrue(myNotifications(loser).none { "You won" in it })
            assertEquals(1, myNotifications(loser).count { "Pine Test" in it })
        } finally {
            deleteDrawLottery()
        }
    }

    /* The following functions are from Anthropic, Claude Opus 5.5, "ok" (US 02.10.01 notify entrants who join the waitlist), 2026-11-29
    */
    private fun joinOwnerId() = "us-02-10-01-owner-$deviceId"
    private fun joinLotteryId() = "us-02-10-01-lottery-$deviceId"

    // another owners lottery this device can join, registration open unless told otherwise
    private fun seedJoinLottery(registrationEndDaysFromNow: Long = 5): Lottery {
        val today = LocalDate.now()
        val lottery = Lottery(
            name = "Pine Join",
            id = joinLotteryId(),
            ownerId = listOf(joinOwnerId()),
            registrationStart = today.minusDays(1).toString(),
            registrationEnd = today.plusDays(registrationEndDaysFromNow).toString(),
            bookingStart = today.plusDays(30).toString(),
            bookingEnd = today.plusDays(35).toString(),
            numWinners = 1,
        )
        await(lotteryRef.document(lottery.id).set(lottery))
        return lottery
    }

    // joins through the model like the join button does and waits for the answer
    private fun joinAndWait(lottery: Lottery): Boolean {
        var joined: Boolean? = null
        val done = CountDownLatch(1)
        Model().apply { setDeviceInformation(deviceId) }.joinWaitlist(lottery) {
            joined = it
            done.countDown()
        }
        assertTrue("join never answered", done.await(10, TimeUnit.SECONDS))
        return joined!!
    }

    // US 02.10.01
    // as a campsite owner i want entrants who join my lottery waitlist to get a notification
    @Test
    fun us_02_10_01_entrant_notified_when_joining_waitlist() {
        try {
            val lottery = seedJoinLottery()
            assertTrue(joinAndWait(lottery))

            waitForNotification("You joined the waitlist for the Pine Join lottery")
            val saved = await(notificationRef.whereEqualTo("entrantId", deviceId).get()).documents
                .single { (it.getString("content") ?: "").contains("Pine Join") }
            // its from the lotterys owner so it shows in their sent notifications
            assertEquals(joinOwnerId(), saved.getString("ownerId"))
            assertEquals(lottery.id, saved.getString("lotteryId"))

            // joining again doesnt work so theres no second notification
            assertFalse(joinAndWait(lottery))
            Thread.sleep(2_000)
            assertEquals(1, myNotifications().count { "Pine Join" in it })
        } finally {
            await(lotteryRef.document(joinLotteryId()).delete())
        }
    }

    // US 02.10.01
    // nobody is told they joined when the join didnt happen
    @Test
    fun us_02_10_01_no_notification_when_join_fails() {
        try {
            // registration ends today so its closed
            val lottery = seedJoinLottery(registrationEndDaysFromNow = 0)
            assertFalse(joinAndWait(lottery))
            Thread.sleep(2_000)
            assertTrue(myNotifications().none { "Pine Join" in it })
        } finally {
            await(lotteryRef.document(joinLotteryId()).delete())
        }
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "just do it and let him huiyan know" (US 01.08.02), 2026-11-29
    */
    // US 01.08.02
    // as an entrant i want to add, update, or remove my profile image
    @Test
    fun us_01_08_02_entrant_adds_changes_and_removes_profile_picture() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        // a small made up picture, like one picked from the gallery
        fun picture(color: Int): Uri {
            val file = File(context.cacheDir, "us-01-08-02-$color.png")
            val bitmap = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            return Uri.fromFile(file)
        }
        val model = Model().apply { setDeviceInformation(deviceId) }
        fun upload(uri: Uri): Result<String> {
            var result: Result<String>? = null
            val done = CountDownLatch(1)
            model.setProfileImage(uri) {
                result = it
                done.countDown()
            }
            assertTrue("upload never answered", done.await(30, TimeUnit.SECONDS))
            return result!!
        }

        // add a picture, its link is saved on the profile
        val first = upload(picture(android.graphics.Color.RED))
        assertTrue("upload failed: ${first.exceptionOrNull()}", first.isSuccess)
        assertEquals(first.getOrThrow(), await(userDoc.get()).getString("profileImageUrl"))

        // change it, the new link replaces the old one
        val second = upload(picture(android.graphics.Color.BLUE))
        assertTrue(second.isSuccess)
        assertEquals(second.getOrThrow(), await(userDoc.get()).getString("profileImageUrl"))

        // remove it, only the picture goes and the rest of the profile stays
        var removed: Boolean? = null
        val done = CountDownLatch(1)
        model.removeProfileImage {
            removed = it
            done.countDown()
        }
        assertTrue("remove never answered", done.await(30, TimeUnit.SECONDS))
        assertTrue(removed!!)
        val after = await(userDoc.get())
        assertTrue("profile was deleted", after.exists())
        assertEquals("US Test ENTRANT", after.getString("name"))
        assertEquals(null, after.getString("profileImageUrl"))
    }

    /* The following functions are from Anthropic, Claude Opus 5.5, "in the mean time lets get started on #2" (US 03.12.01), 2026-11-29
    */
    private val messageLogRef by lazy { Firebase.firestore.collection("messages") }

    // a message on the seeded active reservation, this device owns its campsite
    private fun seedMessage(key: String, fromOwner: Boolean, contents: String, reservationId: String = activeReservation.id): Message {
        val message = Message(
            id = "us-03-12-01-$key-$deviceId",
            senderId = if (fromOwner) deviceId else testEntrant.deviceId,
            recipientId = if (fromOwner) testEntrant.deviceId else deviceId,
            reservationId = reservationId,
            contents = contents,
            timestamp = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
        )
        await(messageLogRef.document(message.id).set(message))
        return message
    }

    private fun deleteSeededMessages(vararg messages: Message) {
        messages.forEach { await(messageLogRef.document(it.id).delete()) }
    }

    // US 03.12.01
    // as an admin i want to review logs of all messages from campsite owners to entrants who reserved their campsite
    @Test
    fun us_03_12_01_admin_reviews_message_logs() {
        val tag = "msglog$deviceId".take(20)
        val fromOwner = seedMessage("owner", fromOwner = true, contents = "$tag check in is from noon")
        val reply = seedMessage("reply", fromOwner = false, contents = "$tag thanks see you then")
        try {
            composeTestRule.waitUntil(10_000) {
                composeTestRule.onAllNodesWithTag("Message Logs").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule
                .onNodeWithTag("Message Logs")
                .performClick()
            composeTestRule
                .onNodeWithTag("Header: Message Logs")
                .assertExists()
            composeTestRule
                .onNodeWithTag("messageLogSearch")
                .performTextInput(tag)
            composeTestRule.waitUntil(10_000) {
                composeTestRule.onAllNodesWithTag("messageLogRow-${fromOwner.id}").fetchSemanticsNodes().isNotEmpty()
            }

            // the owners message shows who sent it to who and which campsite
            composeTestRule.onNodeWithText(fromOwner.contents).assertIsDisplayed()
            composeTestRule.onNodeWithText("To: ${testEntrant.name} (camper)").assertIsDisplayed()
            composeTestRule.onNodeWithText("Campsite: ${testCampsite.name}").assertIsDisplayed()
            // the entrants reply isnt from an owner so its not in this log
            composeTestRule.onNodeWithTag("messageLogRow-${reply.id}").assertDoesNotExist()
        } finally {
            deleteSeededMessages(fromOwner, reply)
        }
    }

    // US 03.12.01
    // only owner to entrant messages are logged, with everyones names filled in
    @Test
    fun us_03_12_01_message_log_only_has_owner_messages() {
        val fromOwner = seedMessage("owner2", fromOwner = true, contents = "US 03.12.01 owner message")
        val reply = seedMessage("reply2", fromOwner = false, contents = "US 03.12.01 entrant reply")
        // its reservation is gone so theres no owner to check
        val orphan = seedMessage("orphan", fromOwner = true, contents = "US 03.12.01 orphan", reservationId = "us-03-12-01-gone-$deviceId")
        try {
            var logs: List<MessageLog> = emptyList()
            val done = CountDownLatch(1)
            Model().apply { setDeviceInformation(deviceId) }.getMessageLogs {
                logs = it
                done.countDown()
            }
            assertTrue("message logs never loaded", done.await(20, TimeUnit.SECONDS))

            val mine = logs.filter { it.message.id.startsWith("us-03-12-01-") && it.message.id.endsWith(deviceId) }
            assertEquals(listOf(fromOwner.id), mine.map { it.message.id })
            val row = mine.single()
            assertEquals("US Test ADMIN", row.ownerName)
            assertEquals(testEntrant.name, row.entrantName)
            assertEquals(testCampsite.name, row.campsiteName)
        } finally {
            deleteSeededMessages(fromOwner, reply, orphan)
        }
    }

    // see [29.a] in Citation.md
    // a camper and an owner with a campsite for the admin profile tests, only made by those tests
    private val profileCamper = User(
        deviceId = "us-03-05-camper-$deviceId",
        name = "US 03.05.01 Camper",
        email = "us-03-05-camper@example.com",
        phone = "7805550101",
        role = Role.ENTRANT,
        // the link goes nowhere so removing it skips storage, see [31.a] in Citation.md
        profileImageUrl = "https://example.com/us-03-05-camper.png",
    )
    private val profileOwner = User(
        deviceId = "us-03-07-owner-$deviceId",
        name = "US 03.07.01 Owner",
        email = "us-03-07-owner@example.com",
        phone = "7805550102",
        role = Role.OWNER,
    )
    private val profileOwnerCampsite = Campsite(
        id = "us-03-07-site-$deviceId",
        ownerId = profileOwner.deviceId,
        name = "US 03.07.01 Owner Site",
        location = "Test Park",
    )

    // seeds the camper, the owner and their campsite, runs the test, then deletes whatever the test left
    // the screen loads profiles when it opens so seeding after the app starts is fine
    private fun withProfiles(test: () -> Unit) {
        await(usersRef.document(profileCamper.deviceId).set(profileCamper))
        await(usersRef.document(profileOwner.deviceId).set(profileOwner))
        await(campsiteRef.document(profileOwnerCampsite.id).set(profileOwnerCampsite))
        try {
            test()
        } finally {
            await(usersRef.document(profileCamper.deviceId).delete())
            await(usersRef.document(profileOwner.deviceId).delete())
            await(campsiteRef.document(profileOwnerCampsite.id).delete())
        }
    }

    private fun profileCardTag(user: User) = "ProfileCard-${user.deviceId}"

    // a button on one persons card since every card has the same buttons
    private fun profileCardButton(user: User, tag: String) =
        composeTestRule.onNode(hasTestTag(tag) and hasAnyAncestor(hasTestTag(profileCardTag(user))))

    // goes from the admin home to the profiles screen
    private fun openProfiles() {
        waitForTag("Browse Profiles")
        composeTestRule
            .onNodeWithTag("Browse Profiles")
            .performClick()
        waitForTag("Header: Profiles")
    }

    // the list has every real profile too sorted by name so it scrolls down to the card once its loaded
    private fun scrollToProfile(user: User) {
        composeTestRule.waitUntil(10_000) {
            runCatching {
                composeTestRule
                    .onNodeWithTag("profileList")
                    .performScrollToNode(hasTestTag(profileCardTag(user)))
            }.isSuccess
        }
    }

    // opens someones details from their card
    private fun openProfileDetails(user: User) {
        scrollToProfile(user)
        profileCardButton(user, "DetailsButton").performClick()
        waitForTag("Header: Profile")
        waitForText(user.name)
    }

    // deletes the open profile with the button at the bottom of its details and its are you sure
    private fun deleteOpenProfile() {
        composeTestRule
            .onNodeWithTag("DeleteUserButton")
            .performClick()
        composeTestRule
            .onNodeWithTag("DeleteUserButton confirmation")
            .performClick()
    }

    // waits for a profile to be gone from firestore since deleting runs a few steps
    private fun waitForProfileDeleted(user: User) {
        composeTestRule.waitUntil(15_000) {
            !await(usersRef.document(user.deviceId).get()).exists()
        }
    }

    // US 03.05.01
    // as an administrator i want to be able to browse profiles
    // campers and owners each have their own tab
    @Test
    fun us_03_05_01_admin_browses_profiles() = withProfiles {
        openProfiles()

        // campers is the first tab
        scrollToProfile(profileCamper)
        composeTestRule
            .onNodeWithTag(profileCardTag(profileCamper))
            .assertIsDisplayed()
        profileCardButton(profileCamper, "PhoneNumberBox")
            .assertTextEquals("phoneNumber : ${profileCamper.phone}")
        assertTrue(composeTestRule.onAllNodesWithTag(profileCardTag(profileOwner)).fetchSemanticsNodes().isEmpty())

        composeTestRule
            .onNodeWithText("Owners")
            .performClick()
        scrollToProfile(profileOwner)
        composeTestRule
            .onNodeWithTag(profileCardTag(profileOwner))
            .assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithTag(profileCardTag(profileCamper)).fetchSemanticsNodes().isEmpty())
    }

    // US 03.05.01
    // details shows who someone is and back goes to the list
    @Test
    fun us_03_05_01_admin_views_profile_details() = withProfiles {
        openProfiles()
        openProfileDetails(profileCamper)

        composeTestRule.onNodeWithText(profileCamper.email!!).assertIsDisplayed()
        composeTestRule.onNodeWithText(profileCamper.phone!!).assertIsDisplayed()
        composeTestRule.onNodeWithText("Entrant").assertIsDisplayed()

        composeTestRule
            .onNodeWithTag("BackToProfileListsButton")
            .performClick()
        waitForTag("Header: Profiles")
        scrollToProfile(profileCamper)
    }

    // US 03.05.01
    // an owners details lists the campsites they own
    @Test
    fun us_03_05_01_admin_sees_owners_campsites() = withProfiles {
        openProfiles()
        composeTestRule
            .onNodeWithText("Owners")
            .performClick()
        openProfileDetails(profileOwner)

        composeTestRule.onNodeWithText("Owner").assertIsDisplayed()
        composeTestRule.onNodeWithText("CAMPSITES OWNED").assertIsDisplayed()
        waitForText(profileOwnerCampsite.name)
    }

    @Test // [20.n]
    fun us_02_01_05_owner_views_campsite_availability_calendar() { // [20.n]
        waitForTag("My Campsites") // [20.n]
        composeTestRule.onNodeWithTag("My Campsites").performClick() // [20.n]
        val calendarButton = "availabilityCalendarButton-${testCampsite.id}" // [20.n]
        composeTestRule.waitUntil(10_000) { // [20.n]
            runCatching { // [20.n]
                composeTestRule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag(calendarButton)) // [20.n]
            }.isSuccess // [20.n]
        } // [20.n]
        composeTestRule.onNodeWithTag(calendarButton).performClick() // [20.n]
        val panel = "ownerAvailabilityPanel-${testCampsite.id}" // [20.n]
        composeTestRule.waitUntil(10_000) { // [20.n]
            composeTestRule.onAllNodesWithTag(panel).fetchSemanticsNodes().isNotEmpty() // [20.n]
        } // [20.n]
        composeTestRule.waitUntil(10_000) { // [20.n]
            runCatching { // [20.n]
                composeTestRule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag("noOwnerBookingPeriod")) // [20.n]
            }.isSuccess // [20.n]
        } // [20.n]
        composeTestRule.onNodeWithTag("noOwnerBookingPeriod").assertIsDisplayed() // [20.n]
        composeTestRule.waitUntil(10_000) { // [20.n]
            runCatching { // [20.n]
                composeTestRule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag("ownerAvailabilityCalendar-${testCampsite.id}")) // [20.n]
            }.isSuccess // [20.n]
        } // [20.n]
        composeTestRule.onNodeWithTag("ownerAvailabilityCalendar-${testCampsite.id}").assertIsDisplayed() // [20.n]
    } // [20.n]

    // see [40.a] in Citation.md
    // US 02.06.01
    // a campsite thats only linked through a lotterys campsiteIds (no lotteryId on the campsite) still shows
    // that lotterys booking period on the owners calendar, minus whats already reserved
    @Test
    fun us_02_06_01_owner_calendar_finds_campsites_lottery() {
        val start = LocalDate.now().plusDays(10)
        val site = Campsite(
            id = "us-02-06-in-lottery-$deviceId",
            ownerId = deviceId,
            name = "AAA US 02.06.01 In Lottery",
            location = "Test Park",
        )
        val lottery = Lottery(
            id = "us-02-06-lottery-$deviceId",
            name = "US 02.06.01 Lottery",
            ownerId = listOf(deviceId),
            campsiteIds = listOf(site.id),
            bookingStart = start.toString(),
            bookingEnd = start.plusDays(10).toString(),
        )
        // someone has nights 3 to 5 so the booking period splits into two free stretches
        val stay = Reservation(
            id = "us-02-06-in-lottery-stay-$deviceId",
            campsiteId = site.id,
            entrantId = testEntrant.deviceId,
            checkIn = start.plusDays(3).toString(),
            checkOut = start.plusDays(5).toString(),
            numGuests = 2,
            status = ReservationStatus.ACTIVE,
        )
        await(campsiteRef.document(site.id).set(site))
        await(lotteryRef.document(lottery.id).set(lottery))
        await(reservationRef.document(stay.id).set(stay))
        try {
            waitForTag("My Campsites")
            composeTestRule.onNodeWithTag("My Campsites").performClick()
            val calendarButton = "availabilityCalendarButton-${site.id}"
            composeTestRule.waitUntil(10_000) {
                runCatching {
                    composeTestRule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag(calendarButton))
                }.isSuccess
            }
            composeTestRule.onNodeWithTag(calendarButton).performClick()
            composeTestRule.waitUntil(10_000) {
                composeTestRule.onAllNodesWithTag("availableDate").fetchSemanticsNodes().size == 2
            }
            composeTestRule.onNodeWithTag("noOwnerBookingPeriod").assertDoesNotExist()
        } finally {
            await(reservationRef.document(stay.id).delete())
            await(lotteryRef.document(lottery.id).delete())
            await(campsiteRef.document(site.id).delete())
        }
    }

    // see [32.a] in Citation.md
    // US 02.01.02 02.01.04
    // the owner sees their campsites photo on its card in My Campsites and at the top of its details
    // a campsite without a photo just doesnt have one
    @Test
    fun us_02_01_04_owner_sees_campsite_photo() {
        val campsite = photoCampsite
        waitForTag("My Campsites")
        composeTestRule
            .onNodeWithTag("My Campsites")
            .performClick()
        val photo = "campsitePhoto-${campsite.name}"
        composeTestRule.waitUntil(10_000) {
            runCatching {
                composeTestRule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag(photo))
            }.isSuccess
        }
        composeTestRule.onNodeWithTag(photo).assertIsDisplayed()
        // the campsite with no photo has no photo on its card
        assertTrue(composeTestRule.onAllNodesWithTag("campsitePhoto-${testCampsite.name}").fetchSemanticsNodes().isEmpty())

        composeTestRule
            .onNode(hasTestTag("DetailButton") and hasAnyAncestor(hasTestTag("Card") and hasAnyDescendant(hasTestTag(photo))))
            .performClick()
        waitForTag("campsiteDetailsPhoto")
        composeTestRule.onNodeWithTag("campsiteDetailsPhoto").assertIsDisplayed()
        // the details say whose campsite it is, this device owns it
        waitForText("US Test OWNER")
    }

    // see [33.a] in Citation.md
    // a campsite someone else owns with a pin in jasper, for the camper map tests
    private fun seedPinnedCampsite(): Campsite {
        val campsite = Campsite(
            id = "us-01-01-05-pinned-site-$deviceId",
            ownerId = "us-01-01-05-owner-$deviceId",
            name = "US 01.01.05 Map Site",
            location = "Jasper National Park",
            maxOccupancy = 4,
            latitude = 52.87,
            longitude = -118.08,
        )
        await(campsiteRef.document(campsite.id).set(campsite))
        return campsite
    }

    // see [34.a] in Citation.md
    // the emulators location comes from test providers so the map knows where the camper is without real gps
    private val locationManager by lazy {
        InstrumentationRegistry.getInstrumentation().targetContext.getSystemService(LocationManager::class.java)
    }
    private val testProviders = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
    private var testLocation: Pair<Double, Double>? = null

    // lets the app see where the camper is and puts them at a made up spot
    @Suppress("DEPRECATION")
    private fun useTestLocation(latitude: Double, longitude: Double) {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val app = InstrumentationRegistry.getInstrumentation().targetContext.packageName
        automation.grantRuntimePermission(app, Manifest.permission.ACCESS_FINE_LOCATION)
        automation.grantRuntimePermission(app, Manifest.permission.ACCESS_COARSE_LOCATION)
        automation.executeShellCommand("appops set $app android:mock_location allow").close()
        Thread.sleep(500)
        testProviders.forEach { provider ->
            runCatching { locationManager.removeTestProvider(provider) }
            locationManager.addTestProvider(provider, false, false, false, false, true, true, true,
                Criteria.POWER_LOW, Criteria.ACCURACY_FINE)
            locationManager.setTestProviderEnabled(provider, true)
        }
        testLocation = latitude to longitude
        pushTestLocation()
    }

    // sends the made up spot again, the app asks for a fresh location when the map opens
    private fun pushTestLocation() {
        val (latitude, longitude) = testLocation ?: return
        testProviders.forEach { provider ->
            runCatching {
                locationManager.setTestProviderLocation(provider, android.location.Location(provider).apply {
                    this.latitude = latitude
                    this.longitude = longitude
                    accuracy = 5f
                    time = System.currentTimeMillis()
                    elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
                })
            }
        }
    }

    private fun stopTestLocation() {
        testLocation = null
        testProviders.forEach { runCatching { locationManager.removeTestProvider(it) } }
    }

    // goes from the camper home to the map and waits for a campsites card under it
    // the camper stands at the campsite unless the test put them somewhere already
    private fun openMapTo(campsite: Campsite) {
        if (testLocation == null) useTestLocation(campsite.latitude!!, campsite.longitude!!)
        waitForTag("Campsite Map")
        composeTestRule.onNodeWithTag("Campsite Map").performClick()
        waitForTag("Header: Campsite Map")
        composeTestRule.waitUntil(15_000) {
            pushTestLocation()
            runCatching {
                composeTestRule.onNodeWithTag("mapCampsiteList").performScrollToNode(hasTestTag("mapCard-${campsite.id}"))
            }.isSuccess
        }
    }

    // see [33.a] in Citation.md
    // US 01.01.05
    // campers see campsites with a pin on the map and a card for each opens its details, which show the pin too
    @Test
    fun us_01_01_05_camper_finds_campsite_on_map() {
        val campsite = seedPinnedCampsite()
        try {
            openMapTo(campsite)
            composeTestRule.onNodeWithTag("campsiteMap").assertIsDisplayed()
            composeTestRule.onNodeWithTag("mapCount").assertTextContains("within 50 km", substring = true)

            composeTestRule.onNodeWithTag("mapCard-${campsite.id}").performClick()
            composeTestRule.onNodeWithTag("mapDetails-${campsite.id}").performClick()
            waitForTag("campsiteMiniMap")
            composeTestRule.onNodeWithText(campsite.name).assertExists()
            composeTestRule.onNodeWithTag("viewOnMap").assertIsDisplayed()
        } finally {
            stopTestLocation()
            await(campsiteRef.document(campsite.id).delete())
        }
    }

    // see [33.a] in Citation.md
    // US 01.01.05
    // View on map on the details page opens the map on that campsite
    @Test
    fun us_01_01_05_view_on_map_opens_that_campsite() {
        val campsite = seedPinnedCampsite()
        try {
            openMapTo(campsite)
            composeTestRule.onNodeWithTag("mapDetails-${campsite.id}").performClick()
            waitForTag("viewOnMap")
            composeTestRule.onNodeWithTag("viewOnMap").performClick()

            waitForTag("Header: Campsite Map")
            waitForTag("mapCard-${campsite.id}")
            composeTestRule.onNodeWithTag("mapCard-${campsite.id}").assertIsDisplayed()
        } finally {
            stopTestLocation()
            await(campsiteRef.document(campsite.id).delete())
        }
    }

    // see [34.a] in Citation.md
    // three campsites around a made up spot in the northern bc wilderness so real campsites never count
    // about 13 km north, 45 km east and 143 km south of it
    private val wildSpot = 58.0 to -122.0
    private fun seedRadiusCampsites(): List<Campsite> {
        fun site(key: String, name: String, lat: Double, lng: Double) = Campsite(
            id = "us-01-01-05-$key-$deviceId", ownerId = "us-01-01-05-owner-$deviceId", name = name,
            location = "Northern Rockies", maxOccupancy = 4, latitude = lat, longitude = lng,
        )
        val sites = listOf(
            site("near", "US 01.01.05 Near Site", 58.115, -122.0),
            site("edge", "US 01.01.05 Edge Site", 58.0, -121.2364),
            site("far", "US 01.01.05 Far Site", 56.71, -122.0),
        )
        sites.forEach { await(campsiteRef.document(it.id).set(it)) }
        return sites
    }

    private fun mapCardShown(campsite: Campsite) =
        composeTestRule.onAllNodesWithTag("mapCard-${campsite.id}").fetchSemanticsNodes().isNotEmpty()

    // see [34.a] in Citation.md
    // US 01.01.05 (map view wow factor)
    // campers see the campsites within the distance they pick from where they are, nearest first with how far away
    @Test
    fun us_01_01_05_camper_sees_campsites_near_them() {
        val (near, edge, far) = seedRadiusCampsites()
        try {
            useTestLocation(wildSpot.first, wildSpot.second)
            openMapTo(near)
            waitForTag("radiusPicker")

            // 50 km to start with, the far one is too far
            composeTestRule.onNodeWithTag("mapCount").assertTextEquals("2 campsites within 50 km")
            composeTestRule.onNodeWithTag("mapDistance-${near.id}", useUnmergedTree = true).assertTextEquals("13 km away")
            composeTestRule.onNodeWithTag("mapDistance-${edge.id}", useUnmergedTree = true).assertTextEquals("45 km away")
            assertFalse(mapCardShown(far))
            // nearest first
            val nearLeft = composeTestRule.onNodeWithTag("mapCard-${near.id}").fetchSemanticsNode().boundsInRoot.left
            val edgeLeft = composeTestRule.onNodeWithTag("mapCard-${edge.id}").fetchSemanticsNode().boundsInRoot.left
            assertTrue(nearLeft < edgeLeft)

            // looking further finds the far one
            composeTestRule.onNodeWithTag("radius-250").performClick()
            composeTestRule.waitUntil(10_000) { mapCardShown(far) || runCatching {
                composeTestRule.onNodeWithTag("mapCampsiteList").performScrollToNode(hasTestTag("mapCard-${far.id}"))
            }.isSuccess }
            composeTestRule.onNodeWithTag("mapCount").assertTextEquals("3 campsites within 250 km")
            composeTestRule.onNodeWithTag("mapDistance-${far.id}", useUnmergedTree = true).assertTextEquals("143 km away")

            // looking closer leaves nothing
            composeTestRule.onNodeWithTag("radius-10").performClick()
            composeTestRule.onNodeWithTag("mapCount").assertTextEquals("No campsites within 10 km, try a bigger distance")
            assertFalse(mapCardShown(near))
        } finally {
            stopTestLocation()
            listOf(near, edge, far).forEach { await(campsiteRef.document(it.id).delete()) }
        }
    }

    // see [33.a] in Citation.md
    // US 02.01.04
    // a campsite whose owner hasnt dropped a pin says so on its details instead of a map
    @Test
    fun us_02_01_04_campsite_without_pin_has_no_map() {
        waitForTag("My Campsites")
        composeTestRule.onNodeWithTag("My Campsites").performClick()
        val details = hasTestTag("DetailButton") and hasAnyAncestor(hasTestTag("Card") and hasAnyDescendant(hasText(testCampsite.name)))
        composeTestRule.waitUntil(15_000) {
            runCatching { composeTestRule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(details) }.isSuccess
        }
        composeTestRule.onNode(details).performClick()
        waitForTag("noMiniMap")
        assertTrue(composeTestRule.onAllNodesWithTag("campsiteMiniMap").fetchSemanticsNodes().isEmpty())
    }

    // see [35.a] in Citation.md
    // scrolls the cards under the reservation map to one campsites card
    private fun scrollToStayCard(campsiteId: String) {
        composeTestRule.waitUntil(15_000) {
            runCatching {
                composeTestRule.onNodeWithTag("reservationMapList").performScrollToNode(hasTestTag("stayCard-$campsiteId"))
            }.isSuccess
        }
    }

    // see [35.a] in Citation.md
    // US 01.06.01 01.06.02 (reservation map wow factor)
    // the Map tab on My Reservations puts the campers upcoming and past stays on a map
    // a campsite without a pin is still listed so no stay goes missing, and details opens from a card
    @Test
    fun us_01_06_01_camper_sees_reservations_on_map() {
        val today = LocalDate.now()
        fun site(key: String, name: String, lat: Double? = null, lng: Double? = null) = Campsite(
            id = "us-01-06-map-$key-$deviceId", ownerId = "us-01-06-map-owner-$deviceId", name = name,
            location = "Test Park", maxOccupancy = 4, latitude = lat, longitude = lng,
        )
        val upcomingSite = site("upcoming", "US 01.06.01 Map Lake", 52.3, -114.1)
        val pastSite = site("past", "US 01.06.02 Map Pine", 52.87, -118.08)
        val noPinSite = site("nopin", "US 01.06.01 No Pin Site")
        fun stay(key: String, campsite: Campsite, from: Long, to: Long) = Reservation(
            id = "us-01-06-map-$key-$deviceId", campsiteId = campsite.id, entrantId = deviceId,
            checkIn = today.plusDays(from).toString(), checkOut = today.plusDays(to).toString(),
            numGuests = 2, status = ReservationStatus.ACTIVE,
        )
        val stays = listOf(stay("r1", upcomingSite, 20, 23), stay("r2", pastSite, -30, -27), stay("r3", noPinSite, 40, 42))
        try {
            listOf(upcomingSite, pastSite, noPinSite).forEach { await(campsiteRef.document(it.id).set(it)) }
            stays.forEach { await(reservationRef.document(it.id).set(it)) }

            waitForTag("My Reservations")
            composeTestRule.onNodeWithTag("My Reservations").performClick()
            composeTestRule.onNodeWithText("Map").performClick()
            waitForTag("reservationMap")
            composeTestRule.onNodeWithTag("reservationMapLegend").assertIsDisplayed()
            waitForText("2 campsites on the map")

            scrollToStayCard(upcomingSite.id)
            composeTestRule.onNode(hasText("Upcoming", substring = true) and hasAnyAncestor(hasTestTag("stayCard-${upcomingSite.id}")),
                useUnmergedTree = true).assertExists()
            scrollToStayCard(pastSite.id)
            composeTestRule.onNode(hasText("Past", substring = true) and hasAnyAncestor(hasTestTag("stayCard-${pastSite.id}")),
                useUnmergedTree = true).assertExists()
            scrollToStayCard(noPinSite.id)
            composeTestRule.onNodeWithTag("notOnMap-${noPinSite.id}", useUnmergedTree = true).assertExists()

            // a card opens the campsites details
            scrollToStayCard(upcomingSite.id)
            composeTestRule.onNodeWithTag("stayDetails-${upcomingSite.id}").performClick()
            waitForTag("campsiteMiniMap")
            composeTestRule.onNodeWithText(upcomingSite.name).assertExists()
        } finally {
            stays.forEach { await(reservationRef.document(it.id).delete()) }
            listOf(upcomingSite, pastSite, noPinSite).forEach { await(campsiteRef.document(it.id).delete()) }
        }
    }

    // see [31.a] in Citation.md
    // US 01.07.03
    // the users own profile settings show their picture above their info
    @Test
    fun us_01_07_03_profile_settings_shows_picture() {
        waitForTag("Profile")
        composeTestRule
            .onNodeWithTag("Profile")
            .performClick()
        waitForTag("Header: Profile Settings")
        composeTestRule.onNodeWithTag("profilePicture").assertIsDisplayed()
        composeTestRule.onNodeWithText("Change Picture").assertIsDisplayed()
        composeTestRule.onNodeWithText("Remove Picture").assertIsDisplayed()
    }

    // see [31.a] in Citation.md
    // US 01.07.03
    // someone without a picture gets an empty circle and can add one
    @Test
    fun us_01_07_03_profile_settings_without_picture() {
        waitForTag("Profile")
        composeTestRule
            .onNodeWithTag("Profile")
            .performClick()
        waitForTag("Header: Profile Settings")
        composeTestRule.onNodeWithTag("noProfilePicture").assertIsDisplayed()
        composeTestRule.onNodeWithText("Add Picture").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithText("Remove Picture").fetchSemanticsNodes().isEmpty())
    }

    // see [31.a] in Citation.md
    // US 03.05.01
    // profile pictures show on the cards and details, someone without one gets the first letter of their name
    @Test
    fun us_03_05_01_admin_sees_profile_pictures() = withProfiles {
        openProfiles()
        scrollToProfile(profileCamper)
        profileCardButton(profileCamper, "profilePicture-${profileCamper.deviceId}").assertExists()

        composeTestRule
            .onNodeWithText("Owners")
            .performClick()
        scrollToProfile(profileOwner)
        profileCardButton(profileOwner, "noProfilePicture-${profileOwner.deviceId}").assertExists()

        // the owner has no picture so there is nothing to remove
        openProfileDetails(profileOwner)
        composeTestRule.onNodeWithTag("noProfilePicture-${profileOwner.deviceId}").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithTag("RemoveProfilePictureButton").fetchSemanticsNodes().isEmpty())
    }

    // see [31.a] in Citation.md
    // US 03.05.01 03.03.01
    // removing someones picture from their details takes it off the screen and their profile but keeps the rest
    @Test
    fun us_03_05_01_admin_removes_picture_from_details() = withProfiles {
        openProfiles()
        openProfileDetails(profileCamper)
        composeTestRule.onNodeWithTag("profilePicture-${profileCamper.deviceId}").assertIsDisplayed()

        composeTestRule
            .onNodeWithTag("RemoveProfilePictureButton")
            .performClick()

        waitForText("Picture removed")
        waitForTag("noProfilePicture-${profileCamper.deviceId}")
        waitForTagGone("profilePicture-${profileCamper.deviceId}")
        val saved = await(usersRef.document(profileCamper.deviceId).get())
        assertTrue(saved.exists())
        assertEquals(null, saved.getString("profileImageUrl"))
        assertEquals(profileCamper.name, saved.getString("name"))
    }

    // US 03.02.01
    // as an administrator i want to be able to remove profiles
    // removing from the list asks first, then the card goes away and so does their profile
    @Test
    fun us_03_02_01_admin_removes_profile() = withProfiles {
        openProfiles()
        scrollToProfile(profileCamper)

        profileCardButton(profileCamper, "RemoveButton").performClick()
        // nothing is deleted until they say theyre sure
        assertTrue(await(usersRef.document(profileCamper.deviceId).get()).exists())
        profileCardButton(profileCamper, "RemoveButton confirmation").performClick()

        waitForText("${profileCamper.name}'s profile was deleted")
        waitForProfileDeleted(profileCamper)
        waitForTagGone(profileCardTag(profileCamper))
        // nobody else was touched
        assertTrue(await(usersRef.document(profileOwner.deviceId).get()).exists())
    }

    // US 03.02.01
    // a profile can also be removed from its details, which goes back to the list
    @Test
    fun us_03_02_01_admin_removes_profile_from_details() = withProfiles {
        openProfiles()
        openProfileDetails(profileCamper)

        deleteOpenProfile()

        waitForTag("Header: Profiles")
        waitForText("${profileCamper.name}'s profile was deleted")
        waitForProfileDeleted(profileCamper)
        waitForTagGone(profileCardTag(profileCamper))
    }

    // US 03.07.01
    // as an administrator i want to be able to remove campsite owners that violate app policy
    // removing an owner also takes down the campsites they own
    @Test
    fun us_03_07_01_admin_removes_owner() = withProfiles {
        openProfiles()
        composeTestRule
            .onNodeWithText("Owners")
            .performClick()
        openProfileDetails(profileOwner)
        waitForText(profileOwnerCampsite.name)

        deleteOpenProfile()

        waitForTag("Header: Profiles")
        waitForText("${profileOwner.name}'s profile was deleted")
        waitForProfileDeleted(profileOwner)
        composeTestRule.waitUntil(15_000) {
            !await(campsiteRef.document(profileOwnerCampsite.id).get()).exists()
        }
        waitForTagGone(profileCardTag(profileOwner))
    }
}

// see [14.a] in Citation.md
/**
 * user story tests for a lottery winner reserving or declining (US 01.04.01 01.04.02 01.04.03)
 *
 * seeds a lottery with two campsites that this device already won so the draw doesnt have to run
 * shows the lotteries screen and the reserve screen it opens like the app does
 * puts the devices real profile back and deletes what the test made when its done
 */
@RunWith(AndroidJUnit4::class)
class LotteryWinUserStoryTests {
    @SuppressLint("HardwareIds")
    private val deviceId: String = Settings.Secure.getString(
        InstrumentationRegistry.getInstrumentation().targetContext.contentResolver,
        Settings.Secure.ANDROID_ID,
    )

    private val usersRef by lazy { Firebase.firestore.collection("users") }
    private val campsiteRef by lazy { Firebase.firestore.collection("campsites") }
    private val lotteryRef by lazy { Firebase.firestore.collection("lotteries") }
    private val reservationRef by lazy { Firebase.firestore.collection("reservations") }
    private val notificationRef by lazy { Firebase.firestore.collection("notifications") }
    private val userDoc by lazy { usersRef.document(deviceId) }

    private val today = LocalDate.now()
    // both campsites are open for 10 nights a month from now
    private val openStart = today.plusDays(30)
    private val openEnd = today.plusDays(40)
    // someone else already has 2 nights in the middle of the first campsite
    private val bookedStart = today.plusDays(33)
    private val bookedEnd = today.plusDays(35)

    private val lotteryId = "us-01-04-lottery-$deviceId"
    private val ownerId = "us-01-04-owner-$deviceId"

    private fun testCampsite(id: String, name: String) = Campsite(
        id = id,
        ownerId = ownerId,
        name = name,
        location = "Test Park",
        lotteryId = lotteryId,
        maxOccupancy = 4,
    )

    private val firstCampsite = testCampsite("us-01-04-site-a-$deviceId", "US 01.04 Lakeside")
    private val secondCampsite = testCampsite("us-01-04-site-b-$deviceId", "US 01.04 Hilltop")

    // the other entrants stay that takes nights out of the first campsite
    private val otherStay = Reservation(
        id = "us-01-04-other-stay-$deviceId",
        campsiteId = firstCampsite.id,
        entrantId = "us-01-04-someone-else-$deviceId",
        checkIn = bookedStart.toString(),
        checkOut = bookedEnd.toString(),
        numGuests = 2,
        lotteryId = lotteryId,
    )

    // registration is over so this device can reserve right now
    // the booking period is the nights they can stay, see [37.a] in Citation.md
    private val lottery = Lottery(
        name = "US 01.04 Lottery",
        id = lotteryId,
        ownerId = listOf(ownerId),
        campsiteIds = listOf(firstCampsite.id, secondCampsite.id),
        registrationStart = today.minusDays(10).toString(),
        registrationEnd = today.minusDays(1).toString(),
        bookingStart = openStart.toString(),
        bookingEnd = openEnd.toString(),
        numWinners = 1,
        waitlist = listOf(WaitlistEntry(deviceId = deviceId, lotteryId = lotteryId, status = EntryStatus.SELECTED)),
    )

    private lateinit var model: Model
    private var savedUser: Map<String, Any>? = null
    private var reservationsBefore = emptySet<String>()
    private var notificationsBefore = emptySet<String>()

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun <T> await(task: Task<T>): T = Tasks.await(task, 10, TimeUnit.SECONDS)

    private fun myDocIds(ref: CollectionReference): Set<String> =
        await(ref.whereEqualTo("entrantId", deviceId).get()).documents.map { it.id }.toSet()

    // the reservations this test made
    private fun newReservations(): List<Reservation> =
        await(reservationRef.whereEqualTo("entrantId", deviceId).get()).documents
            .filter { it.id !in reservationsBefore }
            .mapNotNull { it.toObject(Reservation::class.java) }

    // where this device is in the saved lottery
    private fun myEntryStatus(): EntryStatus? =
        await(lotteryRef.document(lotteryId).get()).toObject(Lottery::class.java)?.entryFor(deviceId)?.status

    private fun waitForEntryStatus(status: EntryStatus) {
        val giveUpAt = System.currentTimeMillis() + 10_000
        while (myEntryStatus() != status) {
            check(System.currentTimeMillis() < giveUpAt) { "Lottery entry never became $status" }
            Thread.sleep(250)
        }
    }

    @Before
    fun seed() {
        savedUser = await(userDoc.get()).data
        reservationsBefore = myDocIds(reservationRef)
        notificationsBefore = myDocIds(notificationRef)
        await(userDoc.set(User(deviceId = deviceId, name = "US Test ENTRANT", role = Role.ENTRANT)))
        await(campsiteRef.document(firstCampsite.id).set(firstCampsite))
        await(campsiteRef.document(secondCampsite.id).set(secondCampsite))
        await(reservationRef.document(otherStay.id).set(otherStay))
        await(lotteryRef.document(lotteryId).set(lottery))
        // joinWaitlist keeps this list so the lotteries screen can find the ones the user is in
        await(lotteryRef.document(lotteryId).update("entrantIds", listOf(deviceId)))

        model = Model().apply { setDeviceInformation(deviceId) }
        val lotteriesView = LotteriesView(model)
        val reserveView = ReserveCampsite(model)
        // registered like in the app so picking a campsite redraws the reserve screen
        model.addView(lotteriesView)
        model.addView(reserveView)
        lotteriesView.update(model)

        composeTestRule.setContent {
            val navController = rememberNavController()
            NavHost(navController = navController, startDestination = Routes.LOTTERIES) {
                composable(Routes.LOTTERIES) { lotteriesView.ShowScreen(navController) }
                composable(Routes.RESERVE_CAMPSITE) { reserveView.ShowScreen(navController) }
                // stand ins so the tests can see where the buttons go
                composable(Routes.RESERVATIONS) { Text("Reservations screen") }
                composable(Routes.CAMPSITE_DETAILS) { Text("Details screen") }
            }
        }
    }

    @After
    fun cleanUp() {
        listOf(reservationRef to reservationsBefore, notificationRef to notificationsBefore).forEach { (ref, before) ->
            await(ref.whereEqualTo("entrantId", deviceId).get()).documents
                .filter { it.id !in before }
                .forEach { await(it.reference.delete()) }
        }
        await(reservationRef.document(otherStay.id).delete())
        await(lotteryRef.document(lotteryId).delete())
        await(campsiteRef.document(firstCampsite.id).delete())
        await(campsiteRef.document(secondCampsite.id).delete())
        savedUser?.let { await(userDoc.set(it)) } ?: await(userDoc.delete())
    }

    private fun waitForTag(tag: String) {
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForText(text: String) {
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    // taps reserve on one campsites row of the won lottery
    private fun openReserveFor(campsite: Campsite) {
        val tag = "reserveLotteryButton-${campsite.id}"
        waitForTag(tag)
        composeTestRule.onNodeWithTag(tag).performClick()
        composeTestRule.onNodeWithTag("campsiteNameBox").assertIsDisplayed()
    }

    // the calendar names each day like Sunday, December 27, 2026
    private val dayLabel = DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.US)

    // a day on the availability calendar
    // material3 puts the date in the days text in newer versions and its content description in older ones
    // see [15.a] in Citation.md
    private fun day(date: LocalDate): SemanticsMatcher {
        val label = date.format(dayLabel)
        return (hasText(label, substring = true) or hasContentDescription(label, substring = true)) and
            hasClickAction() and hasAnyAncestor(hasTestTag("availabilityCalendar"))
    }

    // scrolls the calendar to a days month so it can be checked or tapped
    // see [15.a] in Citation.md
    private fun showDay(date: LocalDate) = composeTestRule.run {
        onNodeWithTag("availabilityCalendar").performScrollTo()
        onNode(hasScrollAction() and hasAnyAncestor(hasTestTag("availabilityCalendar")))
            .performScrollToNode(day(date))
        onNode(day(date))
    }

    // picks the stay on the calendar like an entrant would then presses the button
    private fun fillAndReserve(arrival: LocalDate, departure: LocalDate, guests: String) {
        showDay(arrival).performClick()
        showDay(departure).performClick()
        composeTestRule.onNodeWithTag("numberOfGuestsInputField").performScrollTo().performTextInput(guests)
        composeTestRule.onNodeWithTag("reserveCampsiteButton").performScrollTo().performClick()
    }

    // how the reserve screen shows dates like 05/01/27
    private fun shown(date: LocalDate): String = date.format(DateTimeFormatter.ofPattern("MM/dd/yy"))

    /* The following function is from Anthropic, Claude Opus 5.5, "i am trying to implement user stories 01.04.03, 01.04.01, 01.04.02" (US 01.04.01), 2026-11-27
    see [14.a] in Citation.md
    */
    // US 01.04.01
    // as an entrant if i win i want to see the available dates i can reserve the campsite for
    @Test
    fun us_01_04_01_winner_sees_available_dates() {
        waitForText("You won!")
        openReserveFor(firstCampsite)

        // the calendar shows up with the free days pickable
        waitForTag("availabilityCalendar")
        composeTestRule.onNodeWithTag("availabilityCalendar").assertIsDisplayed()
        showDay(openStart).assertIsEnabled()
        // checking out the day the other stay checks in and checking in the day it leaves are both fine
        showDay(bookedStart).assertIsEnabled()
        showDay(bookedEnd).assertIsEnabled()
        showDay(openEnd).assertIsEnabled()

        // the other entrants night the day before the window opens and the day after it closes are greyed out
        showDay(bookedStart.plusDays(1)).assertIsNotEnabled()
        showDay(openStart.minusDays(1)).assertIsNotEnabled()
        showDay(openEnd.plusDays(1)).assertIsNotEnabled()

        // and the free stretches are written under it
        composeTestRule.onNodeWithText("${shown(openStart)} to ${shown(bookedStart)}").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("${shown(bookedEnd)} to ${shown(openEnd)}").performScrollTo().assertIsDisplayed()
        assertEquals(2, composeTestRule.onAllNodesWithTag("availableDate").fetchSemanticsNodes().size)
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "i thought we were supposed to do something with the calender for this" (US 01.04.01), 2026-11-27
    see [15.a] in Citation.md
    */
    // US 01.04.01
    // the winner has to pick both days on the calendar before reserving
    @Test
    fun us_01_04_01_must_pick_dates_on_calendar() {
        openReserveFor(firstCampsite)
        waitForTag("availabilityCalendar")

        composeTestRule.onNodeWithTag("numberOfGuestsInputField").performScrollTo().performTextInput("2")
        composeTestRule.onNodeWithTag("reserveCampsiteButton").performScrollTo().performClick()
        waitForText("Pick your check in day on the calendar")

        showDay(openStart).performClick()
        composeTestRule.onNodeWithTag("reserveCampsiteButton").performScrollTo().performClick()
        waitForText("Pick your check out day on the calendar")
        assertTrue(newReservations().isEmpty())
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "i am trying to implement user stories 01.04.03, 01.04.01, 01.04.02" (US 01.04.01), 2026-11-27
    see [14.a] in Citation.md
    */
    // US 01.04.01
    // dates that arent available cant be reserved and the win isnt used up
    @Test
    fun us_01_04_01_cannot_reserve_unavailable_dates() {
        openReserveFor(firstCampsite)
        waitForTag("availabilityCalendar")

        // both days can be tapped but the stay runs over the other entrants nights
        fillAndReserve(bookedStart.minusDays(1), bookedEnd.plusDays(1), "2")

        waitForText("Those dates aren't available")
        composeTestRule.onNodeWithText("Reservation confirmed").assertDoesNotExist()
        assertTrue(newReservations().isEmpty())
        assertEquals(EntryStatus.SELECTED, myEntryStatus())
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "i am trying to implement user stories 01.04.03, 01.04.01, 01.04.02" (US 01.04.02), 2026-11-27
    see [14.a] in Citation.md
    */
    // US 01.04.02
    // as an entrant if i win a multiple campsite lottery i want to choose which campsite and which dates to reserve
    @Test
    fun us_01_04_02_winner_picks_campsite_and_dates() {
        // every campsite in the lottery gets a row to pick from
        waitForTag("reserveLotteryButton-${firstCampsite.id}")
        waitForTag("reserveLotteryButton-${secondCampsite.id}")
        composeTestRule.onNodeWithText(firstCampsite.name).assertIsDisplayed()
        composeTestRule.onNodeWithText(secondCampsite.name).assertIsDisplayed()

        // picks the second campsite and 3 nights of its dates
        openReserveFor(secondCampsite)
        composeTestRule.onNodeWithText(secondCampsite.name).assertIsDisplayed()
        waitForTag("availabilityCalendar")
        val checkIn = openStart.plusDays(2)
        val checkOut = checkIn.plusDays(3)
        fillAndReserve(checkIn, checkOut, "3")

        waitForTag("reservationConfirmation")
        val saved = newReservations().single()
        assertEquals(secondCampsite.id, saved.campsiteId)
        assertEquals(lotteryId, saved.lotteryId)
        assertEquals(checkIn.toString(), saved.checkIn)
        assertEquals(checkOut.toString(), saved.checkOut)
        assertEquals(3, saved.numGuests)
        assertEquals(ReservationStatus.ACTIVE, saved.status)

        // the win is used up so they cant reserve a second campsite from it
        assertEquals(EntryStatus.RESERVED, myEntryStatus())
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "i am trying to implement user stories 01.04.03, 01.04.01, 01.04.02" (US 01.04.02), 2026-11-27
    see [14.a] in Citation.md
    */
    // US 01.04.02
    // a winner can only reserve one stay from a lottery
    @Test
    fun us_01_04_02_cannot_reserve_twice_from_one_win() {
        openReserveFor(firstCampsite)
        waitForTag("availabilityCalendar")
        fillAndReserve(openStart, openStart.plusDays(1), "2")
        waitForTag("reservationConfirmation")
        waitForEntryStatus(EntryStatus.RESERVED)

        // asking the model directly like a second tap would
        var error: String? = null
        model.reserveLotteryWin(
            lottery = lottery,
            campsite = secondCampsite,
            checkIn = openStart.toString(),
            checkOut = openStart.plusDays(1).toString(),
            guests = 2,
        ) { result -> error = result.exceptionOrNull()?.message }
        composeTestRule.waitUntil(10_000) { error != null }
        assertEquals("You already reserved a campsite from this lottery", error)
        assertEquals(1, newReservations().size)
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "i am trying to implement user stories 01.04.03, 01.04.01, 01.04.02" (US 01.04.03), 2026-11-27
    see [14.a] in Citation.md
    */
    // US 01.04.03
    // as an entrant if i win i want to decline if i changed my mind
    @Test
    fun us_01_04_03_winner_declines_from_lotteries_screen() {
        waitForTag("declineLotteryButton")
        // theres a row per campsite and declining any of them declines the whole win
        composeTestRule.onAllNodesWithTag("declineLotteryButton")[0].performClick()

        // it asks first and keeping it does nothing
        composeTestRule.onNodeWithTag("declineLotteryDialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Keep it").performClick()
        composeTestRule.onNodeWithTag("declineLotteryDialog").assertDoesNotExist()
        assertEquals(EntryStatus.SELECTED, myEntryStatus())

        composeTestRule.onAllNodesWithTag("declineLotteryButton")[0].performClick()
        composeTestRule.onNodeWithTag("confirmDeclineLottery").performClick()
        waitForEntryStatus(EntryStatus.DECLINED)
        assertTrue(newReservations().isEmpty())

        // the won lottery leaves the current list
        composeTestRule.waitUntil(10_000) {
            composeTestRule.onAllNodesWithText(firstCampsite.name).fetchSemanticsNodes().isEmpty()
        }
        composeTestRule.onNodeWithText(secondCampsite.name).assertDoesNotExist()
    }

    // see [39.a] in Citation.md
    // US 01.04.01 01.04.03
    // the lotteries screen shows the win with the nights they can stay, and once declined its under Previous
    @Test
    fun us_01_04_01_lotteries_screen_shows_win_then_previous() {
        waitForText("You won!")
        composeTestRule.onAllNodesWithText(lottery.name).onFirst().assertIsDisplayed()
        // the booking period is the nights they can stay
        val shownDate = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())
        composeTestRule.onAllNodesWithText(openStart.format(shownDate)).onFirst().assertIsDisplayed()
        composeTestRule.onNodeWithTag("reserveLotteryButton-${firstCampsite.id}").assertIsDisplayed()

        // nothing is over yet
        composeTestRule.onNodeWithText("Previous").performClick()
        waitForTag("noLotteries")
        composeTestRule.onNodeWithText("Current").performClick()

        composeTestRule.onAllNodesWithTag("declineLotteryButton")[0].performClick()
        composeTestRule.onNodeWithTag("confirmDeclineLottery").performClick()
        waitForEntryStatus(EntryStatus.DECLINED)

        // it moves to Previous saying they declined
        composeTestRule.onNodeWithText("Previous").performClick()
        waitForText("Declined")
        composeTestRule.onNodeWithText(firstCampsite.name).assertIsDisplayed()
        composeTestRule.onAllNodesWithTag("reserveLotteryButton-${firstCampsite.id}").fetchSemanticsNodes()
            .let { assertTrue(it.isEmpty()) }
    }

    /* The following function is from Anthropic, Claude Opus 5.5, "i am trying to implement user stories 01.04.03, 01.04.01, 01.04.02" (US 01.04.03), 2026-11-27
    see [14.a] in Citation.md
    */
    // US 01.04.03
    // as an entrant if i win i want to decline when none of the remaining dates work
    @Test
    fun us_01_04_03_winner_declines_from_reserve_screen() {
        openReserveFor(firstCampsite)
        waitForTag("availabilityCalendar")

        composeTestRule.onNodeWithTag("declineLotteryButton").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("confirmDeclineLottery").performClick()
        waitForEntryStatus(EntryStatus.DECLINED)
        assertTrue(newReservations().isEmpty())

        // back to the lotteries screen and a declined win cant be reserved anymore
        waitForText("Lotteries")
        var error: String? = null
        model.reserveLotteryWin(
            lottery = lottery,
            campsite = firstCampsite,
            checkIn = openStart.toString(),
            checkOut = openStart.plusDays(1).toString(),
            guests = 2,
        ) { result -> error = result.exceptionOrNull()?.message }
        composeTestRule.waitUntil(10_000) { error != null }
        assertEquals("You already declined this lottery", error)
    }
}
