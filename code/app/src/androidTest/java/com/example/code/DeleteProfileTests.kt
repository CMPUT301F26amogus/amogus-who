package com.example.code

import Model
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.code.model.Campsite
import com.example.code.model.EntryStatus
import com.example.code.model.Lottery
import com.example.code.model.Message
import com.example.code.model.Notification
import com.example.code.model.NotificationType
import com.example.code.model.Reservation
import com.example.code.model.ReservationStatus
import com.example.code.model.Role
import com.example.code.model.User
import com.example.code.model.WaitlistEntry
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.firestore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * tests that deleting a profile removes everything that belongs to it, for an owner and an entrant
 *
 * every user here is made up with its own id so the devices real profile is never touched,
 * the model is told it is that user with setDeviceInformation
 * whatever a test made is deleted afterwards even if it fails partway
 */
@RunWith(AndroidJUnit4::class)
// made with LLM [4.h], modified in [5.h] and [6.h]
class DeleteProfileTests {
    private val db = Firebase.firestore
    private val usersRef = db.collection("users")
    private val campsiteRef = db.collection("campsites")
    private val lotteryRef = db.collection("lotteries")
    private val reservationRef = db.collection("reservations")
    private val notificationRef = db.collection("notifications")
    private val messageRef = db.collection("messages")

    // ids are unique per run so two runs or two devices never share data
    private val run = UUID.randomUUID().toString().take(8)
    private val ownerId = "delete-test-owner-$run"
    private val coOwnerId = "delete-test-coowner-$run"
    private val entrantId = "delete-test-entrant-$run"
    private val otherEntrantId = "delete-test-other-entrant-$run"
    private val adminId = "delete-test-admin-$run"
    private val userIds = listOf(ownerId, coOwnerId, entrantId, otherEntrantId, adminId)

    // everything a test saves, so cleanup knows what to delete
    private val made = mutableListOf<DocumentReference>()

    private fun <T> await(task: Task<T>): T = Tasks.await(task, 15, TimeUnit.SECONDS)

    private fun save(ref: DocumentReference, data: Any): DocumentReference {
        made += ref
        await(ref.set(data))
        return ref
    }

    private fun exists(ref: DocumentReference) = await(ref.get()).exists()

    private fun seedUser(id: String, role: Role) =
        save(usersRef.document(id), User(deviceId = id, name = "Delete Test $id", role = role))

    private fun seedCampsite(id: String, owner: String, lotteryId: String = "") = save(
        campsiteRef.document(id),
        Campsite(id = id, ownerId = owner, name = "Delete Test Site $id", location = "Test Park", lotteryId = lotteryId),
    )

    private fun seedRating(campsiteId: String, byUser: String) = save(
        campsiteRef.document(campsiteId).collection("ratings").document(byUser),
        mapOf("userId" to byUser, "campsiteId" to campsiteId, "title" to "Nice", "review" to "Good stay", "score" to 4),
    )

    private fun seedReservation(id: String, campsiteId: String, by: String) = save(
        reservationRef.document(id),
        Reservation(id = id, campsiteId = campsiteId, entrantId = by, checkIn = "2099-05-01", checkOut = "2099-05-03"),
    )

    private fun seedNotification(id: String, to: String) = save(
        notificationRef.document(id),
        Notification(id = id, entrantId = to, content = "Delete test notification", type = NotificationType.INFO),
    )

    // a notification an owner sent to someone else, it shows in the owners Sent Notifications
    private fun seedSentNotification(id: String, from: String, to: String) = save(
        notificationRef.document(id),
        Notification(id = id, entrantId = to, ownerId = from, content = "Delete test sent notification", type = NotificationType.INFO),
    )

    private fun seedMessage(id: String, from: String, to: String, reservationId: String) = save(
        messageRef.document(id),
        Message(id = id, senderId = from, recipientId = to, reservationId = reservationId, contents = "Hi"),
    )

    // runs deleteProfile as that user and waits for the answer
    private fun deleteProfileAs(userId: String): Boolean {
        val model = Model().apply { setDeviceInformation(userId) }
        var deleted = false
        val done = CountDownLatch(1)
        model.deleteProfile {
            deleted = it
            done.countDown()
        }
        assertTrue("deleteProfile never answered", done.await(30, TimeUnit.SECONDS))
        return deleted
    }

    // signed in as one user, deletes another users profile the way an admin does
    private fun deleteProfileOf(targetId: String, signedInAs: String): Boolean {
        val model = Model().apply { setDeviceInformation(signedInAs) }
        var deleted = false
        val done = CountDownLatch(1)
        model.deleteProfile(targetId) {
            deleted = it
            done.countDown()
        }
        assertTrue("deleteProfile never answered", done.await(30, TimeUnit.SECONDS))
        return deleted
    }

    private fun cancellationsFor(userId: String) =
        await(notificationRef.whereEqualTo("entrantId", userId).get()).documents
            .mapNotNull { it.toObject(Notification::class.java) }
            .filter { it.type == NotificationType.CANCELLATION }

    // notifyUser saves in the background so keep looking for a while
    private fun waitForCancellation(userId: String): Notification {
        val giveUpAt = System.currentTimeMillis() + 10_000
        while (true) {
            cancellationsFor(userId).firstOrNull()?.let { return it }
            check(System.currentTimeMillis() < giveUpAt) { "$userId was never sent a cancellation" }
            Thread.sleep(250)
        }
    }

    @After
    fun cleanUp() {
        // notifications the app sent to the test users, eg the cancellation, arent in made
        userIds.forEach { id ->
            await(notificationRef.whereEqualTo("entrantId", id).get()).documents.forEach { await(it.reference.delete()) }
        }
        made.reversed().forEach { await(it.delete()) }
    }

    // an owner's solo lottery and campsites go, a lottery shared with another owner stays for them,
    // people who booked the owner's campsite get their stay rejected and are told
    @Test
    fun deletingAnOwnerRemovesTheirCampsitesLotteriesAndData() {
        seedUser(ownerId, Role.OWNER)
        seedUser(coOwnerId, Role.OWNER)
        seedUser(entrantId, Role.ENTRANT)

        val soloSite = seedCampsite("delete-test-solo-site-$run", ownerId, lotteryId = "delete-test-solo-lottery-$run")
        val sharedSite = seedCampsite("delete-test-shared-site-$run", ownerId, lotteryId = "delete-test-shared-lottery-$run")
        val coOwnerSite = seedCampsite("delete-test-coowner-site-$run", coOwnerId, lotteryId = "delete-test-shared-lottery-$run")

        val soloLottery = save(
            lotteryRef.document("delete-test-solo-lottery-$run"),
            Lottery(id = "delete-test-solo-lottery-$run", ownerId = listOf(ownerId), campsiteIds = listOf(soloSite.id)),
        )
        val sharedLottery = save(
            lotteryRef.document("delete-test-shared-lottery-$run"),
            Lottery(
                id = "delete-test-shared-lottery-$run",
                ownerId = listOf(ownerId, coOwnerId),
                campsiteIds = listOf(sharedSite.id, coOwnerSite.id),
            ),
        )

        val availability = save(soloSite.collection("availability").document("delete-test-$run"), mapOf("start" to "2099-01-01"))
        val ratingOnMySite = seedRating(soloSite.id, entrantId)
        val myRatingElsewhere = seedRating(coOwnerSite.id, ownerId)
        val booking = seedReservation("delete-test-booking-$run", soloSite.id, entrantId)
        val myNotification = seedNotification("delete-test-owner-note-$run", ownerId)
        val sentMessage = seedMessage("delete-test-owner-msg-$run", ownerId, entrantId, booking.id)

        assertTrue("deleteProfile reported a failure", deleteProfileAs(ownerId))

        // the owner and everything only they had is gone
        assertFalse("owner profile still exists", exists(usersRef.document(ownerId)))
        assertFalse("solo campsite still exists", exists(soloSite))
        assertFalse("shared campsite still exists", exists(sharedSite))
        assertFalse("campsite availability still exists", exists(availability))
        assertFalse("rating on the owner's campsite still exists", exists(ratingOnMySite))
        assertFalse("rating the owner left still exists", exists(myRatingElsewhere))
        assertFalse("solo lottery still exists", exists(soloLottery))
        assertFalse("owner's notification still exists", exists(myNotification))
        assertFalse("owner's message still exists", exists(sentMessage))

        // the shared lottery stays for the co-owner, with only their campsite left in it
        val shared = await(sharedLottery.get()).toObject(Lottery::class.java)!!
        assertEquals(listOf(coOwnerId), shared.ownerId)
        assertEquals(listOf(coOwnerSite.id), shared.campsiteIds)

        // other people's things are left alone
        assertTrue("co-owner profile was deleted", exists(usersRef.document(coOwnerId)))
        assertTrue("co-owner campsite was deleted", exists(coOwnerSite))
        assertTrue("entrant profile was deleted", exists(usersRef.document(entrantId)))

        // the entrant's booking at the deleted campsite is rejected, not silently lost
        assertEquals(
            ReservationStatus.REJECTED.name,
            await(booking.get()).getString("status"),
        )
        // notifyUser saves the cancellation in the background so give it a moment
        val giveUpAt = System.currentTimeMillis() + 10_000
        while (true) {
            val told = await(notificationRef.whereEqualTo("entrantId", entrantId).get()).documents
                .mapNotNull { it.toObject(Notification::class.java) }
                .any { it.type == NotificationType.CANCELLATION }
            if (told) break
            check(System.currentTimeMillis() < giveUpAt) { "entrant was never told their booking was cancelled" }
            Thread.sleep(250)
        }
    }

    // an entrant's reservations, waitlist spots, ratings, messages and notifications go,
    // the owner they booked with and everyone else on the waitlist are left alone
    @Test
    fun deletingAnEntrantRemovesTheirBookingsWaitlistsAndData() {
        seedUser(ownerId, Role.OWNER)
        seedUser(entrantId, Role.ENTRANT)
        seedUser(otherEntrantId, Role.ENTRANT)

        val lotteryId = "delete-test-waitlist-lottery-$run"
        val site = seedCampsite("delete-test-entrant-site-$run", ownerId, lotteryId = lotteryId)
        val lottery = lotteryRef.document(lotteryId)
        made += lottery
        // entrantIds is what the model searches to find someones waitlists, it isnt on the Lottery class
        await(
            lottery.set(
                mapOf(
                    "id" to lotteryId,
                    "ownerId" to listOf(ownerId),
                    "campsiteIds" to listOf(site.id),
                    "waitlist" to listOf(
                        WaitlistEntry(deviceId = entrantId, lotteryId = lotteryId, status = EntryStatus.WAITING),
                        WaitlistEntry(deviceId = otherEntrantId, lotteryId = lotteryId, status = EntryStatus.WAITING),
                    ),
                    "entrantIds" to listOf(entrantId, otherEntrantId),
                )
            )
        )

        val myBooking = seedReservation("delete-test-entrant-booking-$run", site.id, entrantId)
        val otherBooking = seedReservation("delete-test-other-booking-$run", site.id, otherEntrantId)
        val myRating = seedRating(site.id, entrantId)
        val myNotification = seedNotification("delete-test-entrant-note-$run", entrantId)
        val receivedMessage = seedMessage("delete-test-entrant-msg-$run", ownerId, entrantId, myBooking.id)

        assertTrue("deleteProfile reported a failure", deleteProfileAs(entrantId))

        assertFalse("entrant profile still exists", exists(usersRef.document(entrantId)))
        assertFalse("entrant's reservation still exists", exists(myBooking))
        assertFalse("entrant's rating still exists", exists(myRating))
        assertFalse("entrant's notification still exists", exists(myNotification))
        assertFalse("message the entrant got still exists", exists(receivedMessage))

        // only the entrant left the waitlist
        val saved = await(lottery.get())
        assertEquals(listOf(otherEntrantId), saved.toObject(Lottery::class.java)!!.waitlist.map { it.deviceId })
        @Suppress("UNCHECKED_CAST")
        assertEquals(listOf(otherEntrantId), saved.get("entrantIds") as List<String>)

        // the owner, their campsite and other people's bookings are untouched
        assertTrue("owner profile was deleted", exists(usersRef.document(ownerId)))
        assertTrue("campsite was deleted", exists(site))
        assertTrue("other entrant's reservation was deleted", exists(otherBooking))
        assertTrue("other entrant's profile was deleted", exists(usersRef.document(otherEntrantId)))
    }

    // an admin deleting an owner removes the owners things, not the admins
    // the admin is given data of every kind so a step that still looks at the signed in user would show up
    @Test
    fun adminDeletingAnotherUserRemovesTheirDataNotTheAdmins() {
        seedUser(adminId, Role.ADMIN)
        seedUser(ownerId, Role.OWNER)
        seedUser(entrantId, Role.ENTRANT)

        // what the owner being deleted has
        val ownerLotteryId = "delete-test-admin-target-lottery-$run"
        val ownerSite = seedCampsite("delete-test-admin-target-site-$run", ownerId, lotteryId = ownerLotteryId)
        val ownerLottery = save(
            lotteryRef.document(ownerLotteryId),
            Lottery(id = ownerLotteryId, ownerId = listOf(ownerId), campsiteIds = listOf(ownerSite.id)),
        )
        val booking = seedReservation("delete-test-admin-target-booking-$run", ownerSite.id, entrantId)
        val ownerNotification = seedNotification("delete-test-admin-target-note-$run", ownerId)
        val ownerMessage = seedMessage("delete-test-admin-target-msg-$run", ownerId, entrantId, booking.id)
        val ownerSentNotification = seedSentNotification("delete-test-admin-target-sent-$run", from = ownerId, to = entrantId)

        // what the admin doing the deleting has
        val adminLotteryId = "delete-test-admin-own-lottery-$run"
        val adminSite = seedCampsite("delete-test-admin-own-site-$run", adminId, lotteryId = adminLotteryId)
        val adminLottery = save(
            lotteryRef.document(adminLotteryId),
            Lottery(id = adminLotteryId, ownerId = listOf(adminId), campsiteIds = listOf(adminSite.id)),
        )
        val adminRating = seedRating(adminSite.id, adminId)
        val adminBooking = seedReservation("delete-test-admin-own-booking-$run", adminSite.id, adminId)
        val adminNotification = seedNotification("delete-test-admin-own-note-$run", adminId)
        val adminMessage = seedMessage("delete-test-admin-own-msg-$run", adminId, entrantId, adminBooking.id)
        val adminSentNotification = seedSentNotification("delete-test-admin-own-sent-$run", from = adminId, to = entrantId)

        // the admin is on someone elses waitlist, their spot should still be there afterwards
        val keptLotteryId = "delete-test-admin-kept-lottery-$run"
        val keptLottery = lotteryRef.document(keptLotteryId)
        made += keptLottery
        await(
            keptLottery.set(
                mapOf(
                    "id" to keptLotteryId,
                    "ownerId" to listOf(entrantId),
                    "campsiteIds" to emptyList<String>(),
                    "waitlist" to listOf(
                        WaitlistEntry(deviceId = adminId, lotteryId = keptLotteryId, status = EntryStatus.WAITING),
                    ),
                    "entrantIds" to listOf(adminId),
                )
            )
        )

        assertTrue("deleteProfile reported a failure", deleteProfileOf(ownerId, signedInAs = adminId))

        // the owner and their things are gone
        assertFalse("owner profile still exists", exists(usersRef.document(ownerId)))
        assertFalse("owner's campsite still exists", exists(ownerSite))
        assertFalse("owner's lottery still exists", exists(ownerLottery))
        assertFalse("owner's notification still exists", exists(ownerNotification))
        assertFalse("owner's message still exists", exists(ownerMessage))
        assertEquals(ReservationStatus.REJECTED.name, await(booking.get()).getString("status"))

        // a notification the owner sent stays for the entrant who got it, but no longer points at the owner
        assertTrue("entrant lost a notification the owner sent them", exists(ownerSentNotification))
        assertEquals("", await(ownerSentNotification.get()).getString("ownerId"))

        // the admin and all their things are untouched
        assertTrue("admin profile was deleted", exists(usersRef.document(adminId)))
        assertTrue("admin's campsite was deleted", exists(adminSite))
        assertTrue("admin's lottery was deleted", exists(adminLottery))
        assertTrue("admin's rating was deleted", exists(adminRating))
        assertTrue("admin's reservation was deleted", exists(adminBooking))
        assertTrue("admin's notification was deleted", exists(adminNotification))
        assertTrue("admin's message was deleted", exists(adminMessage))
        assertEquals(adminId, await(adminSentNotification.get()).getString("ownerId"))
        @Suppress("UNCHECKED_CAST")
        assertEquals(listOf(adminId), await(keptLottery.get()).get("entrantIds") as List<String>)

        // the cancellation has no sender, the owner is gone and it must not show up as sent by them,
        // and it doesnt come from the admin either
        val giveUpAt = System.currentTimeMillis() + 10_000
        while (true) {
            val cancellation = await(notificationRef.whereEqualTo("entrantId", entrantId).get()).documents
                .mapNotNull { it.toObject(Notification::class.java) }
                .firstOrNull { it.type == NotificationType.CANCELLATION }
            if (cancellation != null) {
                assertEquals("", cancellation.ownerId)
                break
            }
            check(System.currentTimeMillis() < giveUpAt) { "entrant was never told their booking was cancelled" }
            Thread.sleep(250)
        }

        // a new account on the deleted owners device would see nothing in Sent Notifications
        assertTrue(
            "notifications still point at the deleted owner",
            await(notificationRef.whereEqualTo("ownerId", ownerId).get()).isEmpty,
        )
    }

    // only an admin can delete someone else, anyone else is refused and nothing is touched
    @Test
    fun nonAdminCannotDeleteAnotherUser() {
        seedUser(ownerId, Role.OWNER)
        seedUser(entrantId, Role.ENTRANT)
        val site = seedCampsite("delete-test-refused-site-$run", ownerId)
        val note = seedNotification("delete-test-refused-note-$run", ownerId)

        assertFalse("a non-admin was allowed to delete someone", deleteProfileOf(ownerId, signedInAs = entrantId))

        assertTrue("owner profile was deleted", exists(usersRef.document(ownerId)))
        assertTrue("owner's campsite was deleted", exists(site))
        assertTrue("owner's notification was deleted", exists(note))
    }

    // people still waiting on or picked in a lottery that goes with its owner are told,
    // people who already lost arent bothered
    @Test
    fun deletingAnOwnerTellsTheirLotteryWaitlist() {
        seedUser(ownerId, Role.OWNER)
        seedUser(entrantId, Role.ENTRANT)
        seedUser(otherEntrantId, Role.ENTRANT)
        seedUser(coOwnerId, Role.ENTRANT) // just another entrant here, one who lost the draw

        val lotteryId = "delete-test-told-lottery-$run"
        val site = seedCampsite("delete-test-told-site-$run", ownerId, lotteryId = lotteryId)
        val lottery = lotteryRef.document(lotteryId)
        made += lottery
        await(
            lottery.set(
                mapOf(
                    "id" to lotteryId,
                    "name" to "Delete Test Lottery",
                    "ownerId" to listOf(ownerId),
                    "campsiteIds" to listOf(site.id),
                    "waitlist" to listOf(
                        WaitlistEntry(deviceId = entrantId, lotteryId = lotteryId, status = EntryStatus.WAITING),
                        WaitlistEntry(deviceId = otherEntrantId, lotteryId = lotteryId, status = EntryStatus.SELECTED),
                        WaitlistEntry(deviceId = coOwnerId, lotteryId = lotteryId, status = EntryStatus.NOT_SELECTED),
                    ),
                    "entrantIds" to listOf(entrantId, otherEntrantId, coOwnerId),
                )
            )
        )

        assertTrue("deleteProfile reported a failure", deleteProfileAs(ownerId))
        assertFalse("lottery still exists", exists(lottery))

        listOf(entrantId, otherEntrantId).forEach { told ->
            val notice = waitForCancellation(told)
            assertTrue(notice.content.contains("Delete Test Lottery"))
            assertEquals("the notice should have no sender", "", notice.ownerId)
        }
        // the others were all sent together, so once theyre in this one would be too if it was sent
        assertTrue("someone who lost the draw was told", cancellationsFor(coOwnerId).isEmpty())
    }
}
