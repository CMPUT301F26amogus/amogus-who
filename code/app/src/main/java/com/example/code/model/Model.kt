import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ListenerRegistration // nat[9]
import com.google.firebase.firestore.firestore
import kotlin.String
import android.net.Uri
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.storage
import com.google.firebase.storage.StorageReference
import com.example.code.model.*
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.WriteBatch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit


interface ModelUpdater<V>{
    fun addView(v:V)
    fun removeView(v:V)
}



open class Model: ModelUpdater<View>{

    //region Properties and Firestore references

    // lazy so making a model object doesnt need firebase running eg in unit tests
    // excluded so firestore doesnt try to save the database inside every object
    @get:Exclude
    val db by lazy { Firebase.firestore }

    @get:Exclude
    var currentDeviceId: String = "" // DeviceID of current user
    var campId: String = "" // Buffer for campsite ID

    // Top collections
    private val usersRef by lazy { db.collection("users") } // admin, owner, and entrants
    private val campsiteRef by lazy { db.collection("campsites") } // campsites and their availibilities
    private val reservationRef by lazy { db.collection("reservations") } // winners have their reservations stored here
    private val lotteryRef by lazy { db.collection("lotteries") } // lotteries and their entries/waitlist
    private var lotteryStatusListener: ListenerRegistration? = null // nat[9]
    private val notificationRef by lazy { db.collection("notifications") }
    // we will need these in the future so why not
    private val reviewRef by lazy { db.collection("reviews") }
    private val messageRef by lazy { db.collection("messages") }
    private val imageRef by lazy { db.collection("images") }

    // Subcollections
    // availability lives under its campsite: campsites/{campId}/availability/{docId}
    // It could be better to make document for each date? that could be easier querying, but idk it'll bloat our database up
    /**
     * Returns the availability subcollection belonging to a campsite.
     *
     * @param campId ID of the campsite.
     */
    private fun availabilityRef(campId: String) = campsiteRef.document(campId).collection("availability")
    //endregion


    //region View registration and updates
    // views watching this model
    private val views = mutableListOf<View>()

    /**
     * registers a view so it gets updated when this model changes
     *
     * does nothing if the view is already registered
     *
     * @param v the view to add
     */
    override fun addView(v: View){
        if (v !in views) views.add(v)
    }

    /**
     * stops a view from getting updates eg when its screen is destroyed
     *
     * @param v the view to remove
     */
    override fun removeView(v: View){
        views.remove(v)
    }

    /**
     * tells every registered view this model changed so they can redraw
     *
     * only call this from functions that CHANGE data, never from get functions.
     * some views fetch data in update(), so a get function that calls this starts
     * an endless loop of queries that crashes the app (out of memory)
     */
    protected fun notifyViews(){
        views.forEach { it.update(this) }
    }

    /**
     * gives every registered view its data once, called by App right after the app starts.
     *
     * update() normally only runs when data changes, so without this screens like
     * My Campsites are empty on a fresh launch until something changes.
     * safe to call because get functions never call notifyViews (no loop)
     */
    fun loadViews() {
        notifyViews()
    }
    //endregion


    //region State held for the views
    public var campsiteList: ArrayList<Campsite> = arrayListOf()

    /**
     * Replaces the cached campsite list when a non-null list is supplied, then notifies registered views.
     *
     * @param newArray replacement campsite list, or null to keep the current list.
     */
    fun settCampsiteList(newArray: ArrayList<Campsite>?) {
        if (newArray != null) {
            campsiteList = newArray
        }
        notifyViews()
    }
    public var id: String = ""
        set(value) {
            field = value
            notifyViews()
        }

    /**
     * Register that just holds a single campsite cause why not
     */
    var tempCampsite: Campsite? = null

    /**
     * Returns the campsite currently held for a screen that needs a single selected campsite.
     */
    fun gettTempCampsite(): Campsite? {
        return tempCampsite
    }

    /**
     * Stores the selected campsite for views and notifies them so they can refresh.
     *
     * @param campsite campsite to store, or null to clear the selection.
     */
    fun settTempCampsite(campsite: Campsite?) {
        tempCampsite = campsite
        notifyViews()
    }

    // see [14.a] in Citation.md
    /**
     * the lottery the reserve screen is booking a win from (US 01.04.01)
     *
     * null means the reserve screen books [tempCampsite] without a lottery
     */
    var lotteryToReserve: Lottery? = null
        private set

    // see [14.a] in Citation.md
    /**
     * picks a campsite from a lottery the user won for the reserve screen (US 01.04.02)
     *
     * sets both at once so the views only redraw once
     *
     * @param lottery the lottery they won or null to book without one
     * @param campsite which of its campsites they picked
     */
    fun settLotteryReservation(lottery: Lottery?, campsite: Campsite?) {
        lotteryToReserve = lottery
        tempCampsite = campsite
        notifyViews()
    }

    /**
     * function that sets the device id of the user, this is needed by all models,
     * reference the currentDeviceId attribute.
     *
     * @param deviceId this is the deviceId passed in by the view
     */
    fun setDeviceInformation(deviceId: String){
        this.currentDeviceId = deviceId
    }
    //endregion


    //region Helper Functions for Model

    /**
     * Always check for null, if this is null then user doesnt exist.
     * Otherwise this returns user as an object
     */
    fun getUserObj(deviceId: String = currentDeviceId, onResult: (User?) -> Unit) {
        // firestore throws on a blank document id, eg a waitlist entry saved before the deviceId rename
        if (deviceId.isBlank()) {
            onResult(null)
            return
        }
        usersRef.document(deviceId).get()
            .addOnSuccessListener { snapshot ->
                if (snapshot.exists()) {
                    val user = snapshot.toObject(User::class.java)
                    onResult(user) // we have to use a callback because getting the data
                    // from the server is slow and so we need to wait for response
                } else {
                    onResult(null)
                }
            }
    }


    /**
     * Sets the user's object, useful after getUserObj()
     * WARNING: This will completely remake the ENTIRE document with this User object
     *
     * @param user replacement user
     */
    fun setUserObj(user:User){
        usersRef.document(currentDeviceId).set(user)
    }
    //endregion


    //region User accounts and profiles

    /**
     * Signs up entrant into the database
     * Create the entrant profile, with all their information.
     *
     * the account is saved under [currentDeviceId]
     *
     * @param name user's signUp name from view
     * @param phoneNumber user's phone number from the view
     * @param email user's email from the view
     * @param roleOf the starting role of the user
     *
     *
     *  @throws IllegalArgumentException if name is blank
     *  @throws IllegalArgumentException if it doesnt look like a phone number
     *  @throws IllegalArgumentException if it doesnt look like an email
     */
    fun signUp(
        name: String,
        phoneNumber: String,
        email: String,
        roleOf: Role = Role.ENTRANT,
        onSuccess: () -> Unit,
    ) {
        // deviceId has to be set on the user so the saved user has it, User equality is based on it
        val newUser = User(deviceId = currentDeviceId, name = name, email = email, phone = phoneNumber, role = roleOf)
        usersRef.document(currentDeviceId).set(newUser)
            .addOnSuccessListener {
                notifyViews()
                onSuccess()
            }
    }

    /**
     * searches for deviceInformation across all entrants in database
     *
     * @return returns user if user is in database, else returns null.
     * the idea is that:
     *      if returns null, then the view is the sign-up page
     *      if returns user, then view is homepage
     */
    fun signIn(onResult: (User?) -> Unit){
        getUserObj{user -> onResult(user)}
    }

    /**
     * Takes a user profile and edits the user properties
     *
     * 'This function doesnt do any filtering for invalid phone numbers or emails, or names'
     *
     * @param name optional, set new name of the user
     * @param email optional, set new email for user
     * @param phoneNumber optional, set new phone number for user
     */
    fun updateProfile( name: String="", email: String="", phoneNumber: String=""){
        if (name != "") {
            usersRef.document(currentDeviceId).update(
                "name", name
            )
        }
        if (email != ""){
            usersRef.document(currentDeviceId).update(
                "email", email
            )
        }
        if(phoneNumber != ""){
            usersRef.document(currentDeviceId).update(
                "phone", phoneNumber
            )
        }
        //notify views after change
        notifyViews()

    }


    // see [25.a] in Citation.md
    /**
     * lets the current admin also be a campsite owner or entrant on their admin profile (US 03.11.01)
     *
     * they stay an admin, this just adds the role so they show up as an owner or entrant too
     *
     * @param role OWNER or ENTRANT
     * @param onResult gets the updated user or a failure saying why it wasnt allowed
     */
    fun addRoleToAdminProfile(role: Role, onResult: (Result<User>) -> Unit = {}) {
        changeAdminRole(role, onResult, User::addRoleAsAdmin) { FieldValue.arrayUnion(role.name) }
    }

    /**
     * stops the current admin being a campsite owner or entrant, they stay an admin (US 03.11.01)
     *
     * their campsites lotteries and reservations are kept, they just stop having the role
     *
     * @param role OWNER or ENTRANT
     * @param onResult gets the updated user or a failure saying why it wasnt allowed
     */
    fun removeRoleFromAdminProfile(role: Role, onResult: (Result<User>) -> Unit = {}) {
        changeAdminRole(role, onResult, User::removeRoleAsAdmin) { FieldValue.arrayRemove(role.name) }
    }

    // checks the change on the user first so the rules live in User, then saves only the roles field
    // arrayUnion and arrayRemove change just that role so nothing else on the profile gets overwritten
    /**
     * Applies an allowed role change to the current admin profile and saves only the roles field in Firestore.
     *
     * @param role role to add or remove.
     * @param onResult receives the updated user or a failure.
     * @param change User-level operation that validates and applies the role change.
     * @param saved Firestore field operation used to add or remove the role.
     */
    private fun changeAdminRole(
        role: Role,
        onResult: (Result<User>) -> Unit,
        change: User.(Role) -> Unit,
        saved: () -> FieldValue,
    ) {
        if (currentDeviceId.isBlank()) {
            onResult(Result.failure(IllegalStateException("No device id set")))
            return
        }
        getUserObj { user ->
            if (user == null) {
                onResult(Result.failure(IllegalStateException("No profile found")))
                return@getUserObj
            }
            runCatching { user.change(role) }.onFailure {
                onResult(Result.failure(it))
                return@getUserObj
            }
            usersRef.document(currentDeviceId).update("roles", saved())
                .addOnSuccessListener {
                    onResult(Result.success(user))
                    notifyViews()
                }
                .addOnFailureListener { onResult(Result.failure(it)) }
        }
    }

    // profile pictures are files in firebase storage and the link to show one is kept on the user as profileImageUrl
    // each user has one fixed path so a new picture replaces the old file and nothing is left behind
    private val storage by lazy { Firebase.storage }
    /**
     * Returns the Firebase Storage reference for a user profile image.
     *
     * @param deviceId device ID whose profile image is referenced; defaults to the current user.
     */
    private fun profileImageFile(deviceId: String = currentDeviceId) = storage.reference.child("profileImages/$deviceId")

    /**
     * adds or changes the current users profile image
     *
     * uploads the picture and saves its link as the users profileImageUrl
     * a new picture replaces the old one
     *
     * @param imageUri the picture the user picked, eg from the photo picker
     * @param onResult gets the link to the picture or the failure
     */
    fun setProfileImage(imageUri: Uri, onResult: (Result<String>) -> Unit) {
        if (currentDeviceId.isBlank()) {
            onResult(Result.failure(IllegalStateException("No device id set")))
            return
        }
        val file = profileImageFile()
        file.putFile(imageUri)
            .onSuccessTask { file.downloadUrl }
            .onSuccessTask { url ->
                usersRef.document(currentDeviceId).update("profileImageUrl", url.toString())
                    .onSuccessTask { Tasks.forResult(url.toString()) }
            }
            .addOnSuccessListener { link ->
                onResult(Result.success(link))
                notifyViews()
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    /**
     * removes the current users profile image, does nothing if they never had one
     *
     * @param onResult true if the picture is gone, false if it failed
     */
    fun removeProfileImage(onResult: (Boolean) -> Unit = {}) {
        deleteStoredProfileImage()
            // only clear the link, deleting the document would delete their whole profile (see [24.a] in Citation.md)
            .onSuccessTask { usersRef.document(currentDeviceId).update("profileImageUrl", null) }
            .addOnSuccessListener {
                onResult(true)
                notifyViews()
            }
            .addOnFailureListener { onResult(false) }
    }

    // deletes the file, no file there counts as success since the goal is that its gone
    // takes a device id so an admin can remove someone elses picture (US 03.03.01)
    /**
     * Deletes the stored profile image for the specified user. A missing file is treated as already deleted.
     *
     * @param deviceId device ID whose profile image should be deleted; defaults to the current user.
     */
    private fun deleteStoredProfileImage(deviceId: String = currentDeviceId): Task<Void> =
        deleteStoredFile(profileImageFile(deviceId))

    // deletes a file in storage, no file there counts as success (see [23.a] in Citation.md)
    /**
     * Deletes a Firebase Storage file, treating an already-missing file as successful deletion.
     *
     * @param file Storage reference to delete.
     */
    private fun deleteStoredFile(file: StorageReference): Task<Void> =
        file.delete().continueWithTask { task ->
            val error = task.exception
            if (error == null ||
                (error is StorageException && error.errorCode == StorageException.ERROR_OBJECT_NOT_FOUND)
            ) {
                Tasks.forResult<Void>(null)
            } else {
                Tasks.forException<Void>(error)
            }
        }

    /**
     * gets every profile in the app so an admin can scroll through them
     *
     * a user with more than one role, eg an owner who is also an entrant, shows up once
     * a profile that cant be read is skipped so one broken document doesnt hide everyone else
     *
     * @param role only return users with this role, eg Role.OWNER for campsite owners, or null for everyone
     * @param onResult gets the users sorted by name, or an empty list if it failed
     */
    fun getAllUsers(role: Role? = null, onResult: (List<User>) -> Unit) {
        usersRef.get()
            .addOnSuccessListener { snapshot ->
                val users = snapshot.documents.mapNotNull { doc ->
                    runCatching { doc.toObject(User::class.java) }.getOrNull()
                        // older profiles may not have saved their id, the document id is the same thing
                        ?.apply { if (deviceId.isBlank()) deviceId = doc.id }
                }
                onResult(
                    users.filter { role == null || it.hasRole(role) }
                        .sortedBy { it.name.lowercase() }
                )
            }
            .addOnFailureListener { onResult(emptyList()) }
    }

    //region Admin images
    // see [23.a] in Citation.md

    /**
     * gets every picture in the app so an admin can browse them (US 03.06.01)
     *
     * thats every users profile picture and every campsites picture, anyone without one is left out
     * pictures in our storage get the time they were uploaded, links to somewhere else dont have one
     *
     * @param onResult gets the pictures, profile pictures first, or an empty list if it failed
     */
    fun getAllImages(onResult: (List<UploadedImage>) -> Unit) {
        val users = usersRef.get()
        val campsites = campsiteRef.get()
        Tasks.whenAllSuccess<QuerySnapshot>(users, campsites)
            .addOnSuccessListener {
                // one broken user shouldnt hide everyone elses pictures so skip the ones that cant be read
                val userList = users.result.documents.mapNotNull { doc ->
                    runCatching { doc.toObject(User::class.java) }.getOrNull()
                        ?.apply { if (deviceId.isBlank()) deviceId = doc.id }
                }
                val images = UploadedImage.from(userList, campsites.result.toCampsites())
                // see [26.a] in Citation.md
                // a picture whose time cant be read still shows, just without a date
                val times = images.map { image ->
                    storedFileAt(image.url)?.metadata ?: Tasks.forResult<StorageMetadata?>(null)
                }
                Tasks.whenAllComplete(times).addOnCompleteListener {
                    onResult(images.zip(times) { image, time ->
                        image.copy(uploadedAt = if (time.isSuccessful) time.result?.updatedTimeMillis else null)
                    })
                }
            }
            .addOnFailureListener { onResult(emptyList()) }
    }

    /**
     * removes a picture as an admin (US 03.03.01)
     *
     * a profile picture is deleted from storage and taken off the user, the rest of their profile stays
     * a campsite picture is deleted from storage if its stored there and taken off the campsite
     * only admins can do this
     *
     * @param image the picture to remove, from [getAllImages]
     * @param onResult success once its gone or a failure saying why it couldnt be
     */
    fun removeImage(image: UploadedImage, onResult: (Result<Unit>) -> Unit = {}) {
        if (image.ownerId.isBlank()) {
            onResult(Result.failure(IllegalArgumentException("That picture doesn't belong to anything")))
            return
        }
        getUserObj { me ->
            if (me == null || !me.hasRole(Role.ADMIN)) {
                onResult(Result.failure(IllegalStateException("Only admins can remove pictures")))
                return@getUserObj
            }
            val removed = when (image.kind) {
                UploadedImage.Kind.PROFILE ->
                    deleteStoredProfileImage(image.ownerId)
                        .onSuccessTask { usersRef.document(image.ownerId).update("profileImageUrl", null) }
                UploadedImage.Kind.CAMPSITE ->
                    deleteCampsiteImageFile(image.url)
                        .onSuccessTask { campsiteRef.document(image.ownerId).update("imageUrl", null) }
            }
            removed
                .addOnSuccessListener {
                    onResult(Result.success(Unit))
                    notifyViews()
                }
                .addOnFailureListener { onResult(Result.failure(it)) }
        }
    }

    // a campsite picture can be a link to somewhere else, theres only a file to delete if its in our storage
    /**
     * Deletes a campsite image if its URL points to a file in this Firebase Storage bucket; external URLs are left alone.
     *
     * @param url image URL saved on the campsite.
     */
    private fun deleteCampsiteImageFile(url: String): Task<Void> {
        val file = storedFileAt(url) ?: return Tasks.forResult(null)
        return deleteStoredFile(file)
    }

    // the file in our storage a link points to, or null if its a link to somewhere else
    /**
     * Attempts to resolve a URL to a file in this Firebase Storage bucket.
     *
     * @param url URL to resolve; returns null when it is not a Storage URL.
     */
    private fun storedFileAt(url: String): StorageReference? = try {
        storage.getReferenceFromUrl(url)
    } catch (e: IllegalArgumentException) {
        null
    }
    //endregion

    //region Campsite photos
    // see [32.a] in Citation.md
    // each campsite has one fixed path so a new photo replaces the old file and nothing is left behind
    private fun campsiteImageFile(campsiteId: String) = storage.reference.child("campsiteImages/$campsiteId")

    /**
     * an id for a campsite that hasnt been saved yet
     *
     * lets the add campsite screen know the id before saving so it can upload the photo right after (US 02.01.02)
     *
     * @return a new unused campsite id
     */
    fun newCampsiteId(): String = campsiteRef.document().id

    /**
     * adds or changes a campsites photo (US 02.01.02)
     *
     * uploads the picture and saves its link as the campsites imageUrl, a new photo replaces the old one
     * only the campsites owner can do this
     *
     * @param campsiteId the campsite getting the photo
     * @param imageUri the picture the owner picked, eg from the photo picker
     * @param onResult gets the link to the photo or a failure saying why
     */
    fun setCampsiteImage(campsiteId: String, imageUri: Uri, onResult: (Result<String>) -> Unit) {
        whenIOwnCampsite(campsiteId, onResult) {
            val file = campsiteImageFile(campsiteId)
            file.putFile(imageUri)
                .onSuccessTask { file.downloadUrl }
                .onSuccessTask { url ->
                    campsiteRef.document(campsiteId).update("imageUrl", url.toString())
                        .onSuccessTask { Tasks.forResult(url.toString()) }
                }
                .addOnSuccessListener { link ->
                    onResult(Result.success(link))
                    notifyViews()
                }
                .addOnFailureListener { onResult(Result.failure(it)) }
        }
    }

    /**
     * takes a campsites photo off (US 02.01.02)
     *
     * deletes the file when its in our storage and clears the link, the rest of the campsite stays
     * only the campsites owner can do this, admins use [removeImage]
     *
     * @param campsiteId the campsite losing its photo
     * @param onResult success once its gone or a failure saying why
     */
    fun removeCampsiteImage(campsiteId: String, onResult: (Result<Unit>) -> Unit = {}) {
        whenIOwnCampsite(campsiteId, onResult) { campsite ->
            val url = campsite.getString("imageUrl")
            val deleted = if (url.isNullOrBlank()) Tasks.forResult<Void>(null) else deleteCampsiteImageFile(url)
            deleted
                .onSuccessTask { campsiteRef.document(campsiteId).update("imageUrl", null) }
                .addOnSuccessListener {
                    onResult(Result.success(Unit))
                    notifyViews()
                }
                .addOnFailureListener { onResult(Result.failure(it)) }
        }
    }

    // loads the campsite and only runs the change if the current user owns it, otherwise says why not
    private fun <T> whenIOwnCampsite(
        campsiteId: String,
        onResult: (Result<T>) -> Unit,
        change: (DocumentSnapshot) -> Unit,
    ) {
        if (campsiteId.isBlank() || currentDeviceId.isBlank()) {
            onResult(Result.failure(IllegalArgumentException("No campsite picked")))
            return
        }
        campsiteRef.document(campsiteId).get()
            .addOnSuccessListener { campsite ->
                when {
                    !campsite.exists() -> onResult(Result.failure(IllegalStateException("That campsite doesn't exist")))
                    campsite.getString("ownerId") != currentDeviceId ->
                        onResult(Result.failure(IllegalStateException("You do not own this campsite")))
                    else -> change(campsite)
                }
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }
    //endregion

    /**
     * delete a profile (any role) and everything that belongs to it
     *
     * removes, in this order:
     *  - the lotteries the user owns, with their waitlists. a lottery shared with other owners
     *    is kept for them, the user and their campsites are just taken out of it.
     *    people still waiting on or picked in a deleted lottery get a notification
     *  - the campsites the user owns, with their availability, ratings and pictures.
     *    active reservations other people had on them get rejected and those people get a notification
     *  - the users own waitlist entries, reservations, ratings, messages and notifications.
     *    messages go for both sides of the conversation
     *  - notifications the user sent as an owner stay for the people who got them, with the sender cleared
     *  - their profile picture
     *  - the user profile itself, last
     *
     * the profile goes last on purpose, if a step fails the profile still exists
     * and this can just be run again, every step is safe to repeat
     *
     * anyone can delete their own profile, only an admin can delete someone elses
     *
     * @param deviceId the user to delete, defaults to the current user. an admin passes someone elses id
     * @param onResult true if everything was deleted, false if a step failed or the caller isnt allowed
     */
    fun deleteProfile(deviceId: String = currentDeviceId, onResult: (Boolean) -> Unit = {}) { // [4.h], then modified in [5.h]
        if (deviceId.isBlank()) {
            onResult(false)
            return
        }
        if (deviceId == currentDeviceId) {
            deleteProfileData(deviceId, onResult)
            return
        }
        // same check as removeImage
        getUserObj { me ->
            if (me == null || !me.hasRole(Role.ADMIN)) {
                Log.w("Model", "Refused to delete profile $deviceId, $currentDeviceId is not an admin")
                onResult(false)
                return@getUserObj
            }
            deleteProfileData(deviceId, onResult)
        }
    }

    // the deleting part of deleteProfile, only call it once the caller is known to be allowed
    /**
     * Performs the data-cleanup sequence for an already-authorized profile deletion, then deletes the user document last.
     *
     * @param deviceId device ID of the profile being deleted.
     * @param onResult receives true when all cleanup and deletion steps succeed, otherwise false.
     */
    private fun deleteProfileData(deviceId: String, onResult: (Boolean) -> Unit) {
        val userDoc = usersRef.document(deviceId)
        // checked now in case currentDeviceId changes while the deletes run
        val deletingSelf = deviceId == currentDeviceId

        // lotteries go before campsites so shared lotteries still know which campsites to drop
        leaveOrDeleteOwnedLotteries(deviceId)
            .onSuccessTask { deleteOwnedCampsites(deviceId) }
            .onSuccessTask { deleteMyWaitlistEntries(deviceId) }
            .onSuccessTask { deleteMyReservations(deviceId) }
            .onSuccessTask { deleteMyRatings(deviceId) }
            .onSuccessTask { deleteMyMessages(deviceId) }
            .onSuccessTask { deleteMyNotifications(deviceId) }
            .onSuccessTask { clearSentNotifications(deviceId) }
            .onSuccessTask { deleteStoredProfileImage(deviceId) }
            .onSuccessTask { userDoc.delete() }
            .addOnSuccessListener {
                // nothing belongs to this device anymore so forget what the screens were showing
                // an admin deleting someone else keeps their own screens as they were
                if (deletingSelf) {
                    tempCampsite = null
                    theLottery = null
                    lotteryToReserve = null
                    messageReservationId = ""
                    messageTitle = ""
                }
                onResult(true)
                notifyViews()
            }
            .addOnFailureListener { error ->
                Log.e("Model", "Deleting profile $deviceId failed, it can be run again", error)
                onResult(false)
            }
    }
    //endregion


    //region Campsites
    /**
     * Creates and saves a campsite owned by the current device, generating its Firestore document ID.
     *
     * @param campName display name of the campsite.
     * @param location campsite location.
     * @param desc campsite description.
     * @param maxOcc maximum number of guests.
     * @param price price per night.
     * @param availability availability schedule for the campsite.
     * @param rules optional rules and policies.
     * @param onResult receives true if the campsite is saved successfully.
     */
    fun createCampsite(
        campName: String,
        location: String,
        desc: String,
        maxOcc: Int,
        price: Double,
        availability: AvailabilitySchedule,
        rules: String = "",
        campsiteId: String = newCampsiteId(), // see [32.a] in Citation.md
        tags: List<String> = emptyList(), // [12.h]
        latitude: Double? = null, // see [33.a] in Citation.md
        longitude: Double? = null,
        onResult: (Boolean) -> Unit
    ) {
        if (currentDeviceId.isBlank()) {
            onResult(false)
            return
        }
        val campsite = try {
            Campsite(
                id = campsiteId,
                ownerId = currentDeviceId,
                name = campName,
                location = location,
                description = desc,
                maxOccupancy = maxOcc,
                pricePerNight = price,
                rulesAndPolicy = rules.trim(),
                availability = availability,
                tags = tags, // [12.h]
                latitude = latitude, // see [33.a] in Citation.md
                longitude = longitude,
            )
        } catch (e: IllegalArgumentException) {
            Log.e("Model", "Invalid campsite: ${e.message}")
            onResult(false)
            return
        }
        try {
            campsiteRef.document(campsiteId).set(campsite)
                .addOnSuccessListener { onResult(true) }
                .addOnFailureListener { onResult(false) }
        } catch (e: RuntimeException) {
            Log.e("Model", "Could not save campsite", e)
            onResult(false)
        }
    }

    /**
     * Checks that a campsite update map contains only supported fields and valid values.
     *
     * @param updates map of Firestore field names to proposed values. @return null when valid, otherwise an explanatory validation error.
     */
    private fun validateCampsiteUpdate(updates: Map<String, Any>): String? {
        if (updates.isEmpty()) {
            return "No changes were provided"
        }

        // availability.openNights only changes the booking period and leaves the rest of availability alone
        val allowedValues = setOf(
            "name", "location", "description", "rulesAndPolicy",
            "maxOccupancy", "pricePerNight", "imageUrl", "amenities", "tags",
            "availability.openNights", // see [28.a] in Citation.md
            "latitude", "longitude", // see [33.a] in Citation.md
        )

        for (value in updates.keys) {
            if (value !in allowedValues) {
                return "You cannot update the field: $value"
            }
        }

        //Validate name
        if (updates.containsKey("name")) {
            val name = updates["name"] as? String

            if (name.isNullOrBlank()) {
                return "Campsite name cannot be blank"
            }
        }

        //Validate description type
        if (updates.containsKey("description") && updates["description"] !is String) {
            return "Description must be text"
        }

        //Validate location type
        if (updates.containsKey("location") && updates["location"] !is String) {
            return "Location must be text"
        }

        //Validate rules and policy type
        if (updates.containsKey("rulesAndPolicy") && updates["rulesAndPolicy"] !is String) {
            return "Rules and Policy must be text"
        }

        //Validate max Occupancy
        if (updates.containsKey("maxOccupancy")) {
            val occupancy = updates["maxOccupancy"] as? Int

            if (occupancy == null || occupancy <= 0) {
                return "Max Occupancy must be greater than 0"
            }
        }

        //Validate price
        if (updates.containsKey("pricePerNight")) {
            val price = updates["pricePerNight"] as? Number

            if (price == null || !price.toDouble().isFinite() || price.toDouble() < 0) {
                return "Price must be a finite number greater than or equal to 0"
            }
        }

        //Validate image URL
        if (updates.containsKey("imageUrl")) {
            val imageUrl = updates["imageUrl"]

            if (imageUrl != null && imageUrl !is String) {
                return "Image URL must be a text or null"
            }
        }

        //Validate amenities
        if (updates.containsKey("amenities")) {
            val amenities = updates["amenities"] as? List<*>

            if (amenities == null || amenities.any { it !is String }) {
                return "Amenities must be a list of strings"
            }
        }

        // Validates tags
        if (updates.containsKey("tags")) {
            val tags = updates["tags"] as? Collection<*>

            if (tags == null || tags.any { it !is String }) {
                return "Tags must be a collection of strings"
            }
        }

        // see [28.a] in Citation.md
        // the booking period has to be two real dates with the last check out day after the first night
        if (updates.containsKey("availability.openNights")) {
            val period = (updates["availability.openNights"] as? List<*>)?.map { it as? String }
            val open = period?.getOrNull(0)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val close = period?.getOrNull(1)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            if (period?.size != 2 || open == null || close == null || !close.isAfter(open)) {
                return "Booking period must be two dates with the end after the start"
            }
        }

        // see [33.a] in Citation.md
        // the map pin is moved as a pair and both have to be in range
        if (updates.containsKey("latitude") || updates.containsKey("longitude")) {
            val lat = (updates["latitude"] as? Number)?.toDouble()
            val lng = (updates["longitude"] as? Number)?.toDouble()
            if (lat == null || lng == null) {
                return "A map location needs both a latitude and a longitude"
            }
            if (lat !in -90.0..90.0 || lng !in -180.0..180.0) {
                return "That map location is off the map"
            }
        }

        return null
    }

    /**
     * Validates and applies selected campsite field changes after confirming that the supplied device owns the campsite.
     *
     * @param campsiteId ID of the campsite to update.
     * @param deviceId device ID expected to own the campsite.
     * @param updates map containing only the fields to change.
     * @param onResult receives success status and an optional error message.
     */
    fun updateCampsite(
        campsiteId: String,
        deviceId: String,
        updates: Map<String, Any>,
        onResult: (Boolean, String?) -> Unit
    ) {
        // Check that the campsite ID is valid
        if (campsiteId.isBlank()) {
            onResult(false, "Invalid campsite ID.")
            return
        }

        // Check that the device ID is valid
        if (deviceId.isBlank()) {
            onResult(false, "Invalid device ID.")
            return
        }

        // Validate the fields being updated
        val validationError = validateCampsiteUpdate(updates)

        if (validationError != null) {
            onResult(false, validationError)
            return
        }

        // Prepare the updates for Firestore
        val firestoreUpdates = updates.toMutableMap()

        // Trim the campsite name
        if (firestoreUpdates.containsKey("name")) {
            firestoreUpdates["name"] =
                (firestoreUpdates["name"] as String).trim()
        }

        // Trim the location
        if (firestoreUpdates.containsKey("location")) {
            firestoreUpdates["location"] =
                (firestoreUpdates["location"] as String).trim()
        }

        // Clean amenities
        if (firestoreUpdates.containsKey("amenities")) {
            val amenities = firestoreUpdates["amenities"] as List<String>

            firestoreUpdates["amenities"] = amenities
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
        }

        // Clean tags and convert Set to List for Firestore
        if (firestoreUpdates.containsKey("tags")) {
            val tags = firestoreUpdates["tags"] as Collection<*>

            firestoreUpdates["tagList"] = tags
                .map { (it as String).trim().lowercase() }
                .filter { it.isNotEmpty() }
                .distinct()
        }

        // coordinates are saved as doubles even if they were typed as whole numbers, see [33.a] in Citation.md
        listOf("latitude", "longitude").forEach { key ->
            if (firestoreUpdates.containsKey(key)) firestoreUpdates[key] = (firestoreUpdates[key] as Number).toDouble()
        }

        // Convert price to Double
        if (firestoreUpdates.containsKey("pricePerNight")) {
            firestoreUpdates["pricePerNight"] =
                (firestoreUpdates["pricePerNight"] as Number).toDouble()
        }

        // Check ownership and update in a transaction
        db.runTransaction { transaction ->

            // Retrieve the existing campsite
            val document = transaction.get(campsiteRef.document(campsiteId))

            // Check that the campsite exists
            if (!document.exists()) {
                throw Exception("Campsite does not exist.")
            }

            // Check that the user owns the campsite
            val ownerId = document.getString("ownerId")

            if (ownerId != deviceId) {
                throw Exception("You do not own this campsite.")
            }

            // Apply each update
            for ((field, value) in firestoreUpdates) {
                transaction.update(campsiteRef.document(campsiteId), field, value)
            }

            null
        }.addOnSuccessListener {
            onResult(true, null)
        }.addOnFailureListener { exception ->
            onResult(false, exception.message ?: "Failed to update campsite")
        }
    }

    /**
     * Deletes a campsite and its related data after checking that the supplied device owns it.
     *
     * @param campId ID of the campsite to delete.
     * @param deviceId device ID expected to own the campsite.
     * @param onResult receives success status and an optional error message.
     */
    fun deleteCampsite(campId: String, deviceId: String, onResult: (Boolean, String?) -> Unit) {
        //Check that the campsite ID is valid
        if (campId.isBlank()) {
            onResult(false, "Invalid campsite ID.")
            return
        }

        //Check that the device ID is valid
        if (deviceId.isBlank()) {
            onResult(false, "Invalid device ID.")
            return
        }

        campsiteRef.document(campId).get()
            .onSuccessTask { document ->
                if (!document.exists()) {
                    throw Exception("Campsite does not exist.")
                }
                if (document.getString("ownerId") != deviceId) {
                    throw Exception("You do not own this campsite")
                }
                if (document.getString("id") != campId) {
                    throw Exception("Campsite ID does not match its document ID")
                }
                deleteCampsiteData(campId)
            }
            .addOnSuccessListener {
                notifyViews()
                onResult(true, null)
            }
            .addOnFailureListener { exception ->
                onResult(false, exception.message ?: "Failed to delete campsite")
            }
    }

    /**
     * gets all the details of a campsite
     *
     * @param campId id of the campsite
     * @param onResult gets the campsite or null if it wasnt found
     */
    fun getCampsite(campId: String, onResult: (Campsite?) -> Unit) {
        campsiteRef.document(campId).get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    val campsite = try {
                        document.toObject(Campsite::class.java)
                    } catch (e: RuntimeException) {
                        Log.e("Model", "Could not read campsite ${document.id}", e)
                        null
                    }
                    if (campsite == null) onResult(null) else withRatings(listOf(campsite)) {onResult(it.first())}
                } else {
                    onResult(null)
                }
            }
            .addOnFailureListener {
                onResult(null)
            }
    }

    //See [19] in nat_citation.md
    /**
     * Retrieves all readable campsites belonging to the specified owner and attaches their ratings.
     *
     * @param ownerId device ID of the campsite owner.
     * @param onResult receives the matching campsites, or an empty list if the query fails.
     */
    fun getCampsitesByOwner(ownerId: String, onResult: (List<Campsite>) -> Unit) {
        campsiteRef.whereEqualTo("ownerId", ownerId).get()
            .addOnSuccessListener { documents ->
                val campsites = documents.toCampsites()
                withRatings(campsites, onResult)
            }
            .addOnFailureListener {
                onResult(emptyList())
            }
    }

    /**
     * Retrieves all readable campsites and attaches their ratings.
     *
     * @param onResult receives the campsites, or an empty list if retrieval fails.
     */
    fun getAllCampsites(onResult: (List<Campsite>) -> Unit) {
        campsiteRef.get()
            .addOnSuccessListener { documents ->
                val campsites = documents.toCampsites()
                withRatings(campsites, onResult)
            }
            .addOnFailureListener {
                onResult(emptyList())
            }
    }

    //See [19] in nat_citation.md
    /**
     * Searches campsite names, locations, and descriptions using a case-insensitive substring match.
     *
     * @param query text to search for.
     * @param onResult receives matching campsites with ratings, or an empty list if retrieval fails.
     */
    fun searchCampsite(query: String, onResult: (List<Campsite>) -> Unit) {
        campsiteRef.get()
            .addOnSuccessListener { documents ->
                val campsite = documents.toCampsites()

                val filter = campsite.filter {
                    it.name.contains(query, ignoreCase = true) ||
                            it.location.contains(query, ignoreCase = true) ||
                            it.description.contains(query, ignoreCase = true)
                }
                withRatings(filter, onResult)
            }
            .addOnFailureListener {
                onResult(emptyList())
            }
    }

    //See [19] in nat_citation.md
    /**
     * Filters campsites by the location and minimum guest capacity specified in the filter object.
     *
     * @param filter campsite object whose location and maxOccupancy fields define the filter criteria.
     * @param onResult receives matching campsites with ratings, or an empty list if retrieval fails.
     */
    fun filterCampsite(filter: Campsite, onResult: (List<Campsite>) -> Unit) {
        campsiteRef.get()
            .addOnSuccessListener { result ->
                val campsites = result.toCampsites()

                val filtered = campsites.filter { campsite ->

                    val matchesLocation = filter.location.isBlank() ||
                            campsite.location.contains(filter.location, ignoreCase = true)

                    val matchesGuest = campsite.maxOccupancy >= filter.maxOccupancy

                    matchesLocation && matchesGuest
                }
                withRatings(filtered, onResult)
            }
            .addOnFailureListener {
                onResult(emptyList())
            }
    }

    //See [19] in nat_citation.md
    /**
     * Retrieves selected descriptive and booking fields for every readable campsite.
     *
     * @param onResult receives the campsite details and an optional error message.
     */
    fun getCampsiteDetails(onResult: (List<Campsite>, String?) -> Unit) {
        campsiteRef.get()
            .addOnSuccessListener { result ->
                val details = result.documents.mapNotNull { document ->
                    val campsite = document.toObject(Campsite::class.java)

                    campsite?.let {
                        Campsite(
                            name = it.name,
                            location = it.location,
                            maxOccupancy = it.maxOccupancy,
                            pricePerNight = it.pricePerNight,
                            description = it.description,
                            rulesAndPolicy = it.rulesAndPolicy,
                            imageUrl = it.imageUrl,
                            amenities = it.amenities,
                            availability = it.availability,
                            ratings = it.ratings
                        )
                    }
                }
                onResult(details, null)
            }
            .addOnFailureListener { exception ->
                onResult(emptyList(), exception.message?: "Failed to retrieve campsite details")
            }
    }

    /**
     * Converts the documents in a Firestore query result into campsite objects.
     * Documents that cannot be converted are logged and skipped.
     *
     * @return readable campsite objects from this query result.
     */
    private fun QuerySnapshot.toCampsites(): List<Campsite> = documents.mapNotNull { d ->
        try {
            d.toObject(Campsite::class.java)
        } catch (e: RuntimeException) {
            Log.e("Model", "Skipping unreadable campsite ${d.id}", e)
            null
        }
    }

    /**
     * Finds a user document whose deviceId field matches the supplied ID.
     *
     * @param deviceId device ID to look up.
     * @param onResult receives the matching user, or null if none is found or the query fails.
     */
    fun getUserByDevice(deviceId: String, onResult: (User?) -> Unit) {
        usersRef.whereEqualTo("deviceId", deviceId)
            .get()
            .addOnSuccessListener { documents ->
                if (!documents.isEmpty) {
                    val user = documents.documents[0].toObject(User::class.java)
                    onResult(user)
                } else {
                    onResult(null)
                }
            }
            .addOnFailureListener {
                onResult(null)
            }
    }

    /**
     * Looks up a campsite by its exact name and returns its stored ID.
     *
     * @param campName exact campsite name to search for.
     * @param onResult receives the campsite ID.
     */
    fun getCampId(campName: String, onResult: (String) -> Unit) {
        campsiteRef.whereEqualTo("name", campName).get()
            .addOnSuccessListener { documents ->
                val campsite = documents.toObjects(Campsite::class.java)
                onResult(campsite[0].id)
            }
    }
    //endregion

    //region Lotteries
    /** Register to hold a specific lottery to be displayed, for the purposes of edit lottery
     * Ideally this is a lottery ID, which getLottery() would use to query the thing on the spot */
    var theLottery: Lottery? = null  //  "the" suggests a singular specific item I also didn't want to possibly interfere with leaveWaitlist

    /** returns the specific lottery to be displayed*/
    fun gettTheLottery() : Lottery? {
        /** Ideally this would pull the lottery in question straight from the database on the spot
         * to get the most current version*/
        return theLottery
    }

    /** Sets the specific lottery to be displayed */
    fun settTheLottery(newLottery: Lottery?, afterNotify: () -> Unit = {}) { // [4]
        theLottery = newLottery
        notifyViews()
        afterNotify() // [4]
    }

    /**
     * creates a lottery for one or more campsites of the current user
     *
     * the id is made here and the current user becomes the initial owner
     * the lottery starts INACTIVE before registration opens, otherwise OPEN, and is saved on   nat[7]
     * the lottery and on each selected campsite                                            nat[7]
     *
     * dates are strings like 2027-05-01 and the end days are exclusive like DateRange
     * registration has to end before booking starts
     *
     * @param campsiteIds ids of the campsites, they need to be saved already
     * @param registrationStart first day entrants can join the waitlist
     * @param registrationEnd day registration closes
     * @param bookingStart first day winners can reserve their dates
     * @param bookingEnd day booking closes
     * @param numWinners how many entrants get drawn, more than 0
     * @param waitlistCapacity most entrants allowed on the waitlist, 0 means no limit
     * @param name optional name for the lottery
     * @param onResult gets the new lottery or the failure, eg if something wasnt valid
     */
    fun createLottery(
        campsiteIds: List<String>,
        pendingCampsiteIds: List<String> = emptyList(),  // nat[17]
        registrationStart: String,
        registrationEnd: String,
        bookingStart: String,
        bookingEnd: String,
        numWinners: Int,
        waitlistCapacity: Int = 0,
        name: String = "",
        onResult: (Result<Lottery>) -> Unit
    ) {
        val cleanCampsiteIds = campsiteIds.filter { it.isNotBlank() }.distinct()
        val cleanPendingIds = pendingCampsiteIds.filter { it.isNotBlank() }.distinct()  // nat[17]
        try {
            require(currentDeviceId.isNotBlank()) { "No device id set" }
            require(cleanCampsiteIds.isNotEmpty()) { "A lottery needs at least one official campsite" }                             // nat[17]
            require(cleanCampsiteIds.intersect(cleanPendingIds.toSet()).isEmpty()) { "A campsite cannot be official and pending" }  // nat[17]
            val regStart = LocalDate.parse(registrationStart)
            val regEnd = LocalDate.parse(registrationEnd)
            val bookStart = LocalDate.parse(bookingStart)
            val bookEnd = LocalDate.parse(bookingEnd)
            require(regStart.isBefore(regEnd)) { "Registration must end after it starts" }
            require(bookStart.isBefore(bookEnd)) { "Booking must end after it starts" }
            require(!bookStart.isBefore(regEnd)) { "Registration period must end before the booking period starts" }
            require(numWinners > 0) { "Number of winners must be more than 0, was $numWinners" }
            require(waitlistCapacity >= 0) { "Waitlist capacity must be 0 or more, was $waitlistCapacity" }
        } catch (e: Exception) { // bad values or dates that dont parse
            onResult(Result.failure(e))
            return
        }

        val doc = lotteryRef.document()
        val lottery = Lottery(
            name = name,
            id = doc.id,
            ownerId = listOf(currentDeviceId),
            campsiteIds = cleanCampsiteIds,
            registrationStart = registrationStart,
            registrationEnd = registrationEnd,
            bookingStart = bookingStart,
            bookingEnd = bookingEnd,
            numWinners = numWinners,
            waitlistCapacity = waitlistCapacity,
            pendingCampsiteIds = cleanPendingIds,  // nat[17]
        )
        lottery.status = lottery.registrationStatusOn() // nat[7]

        db.runTransaction<String?> { transaction ->                                                                                                                       // nat[17]
            val selectedIds = (cleanCampsiteIds + cleanPendingIds).distinct()                                                                                             // nat[17]
            val campsites = selectedIds.associateWith { campsiteId ->                                                                                                     // nat[17]
                transaction.get(campsiteRef.document(campsiteId)).toObject(Campsite::class.java)                                                                          // nat[17]
            }                                                                                                                                                             // nat[17]
            for (campsiteId in selectedIds) {                                                                                                                             // nat[17]
                if (campsites[campsiteId] == null) return@runTransaction "Campsite not found: $campsiteId"                                                                // nat[17]
            }                                                                                                                                                             // nat[17]
            for (campsiteId in cleanCampsiteIds) {                                                                                                                        // nat[17]
                val campsite = campsites[campsiteId]!!                                                                                                                    // nat[17]
                if (campsite.ownerId != currentDeviceId) return@runTransaction "Only your campsites can be official when creating a lottery"                              // nat[17]
                if (campsite.lotteryId.isNotBlank() || campsite.pendingLotteryId.isNotBlank()) return@runTransaction "Campsite ${campsite.name} is already in a lottery"  // nat[17]
            }                                                                                                                                                             // nat[17]
            for (campsiteId in cleanPendingIds) {                                                                                                                         // nat[17]
                val campsite = campsites[campsiteId]!!                                                                                                                    // nat[17]
                if (campsite.ownerId == currentDeviceId) return@runTransaction "Your campsite cannot be pending"                                                          // nat[17]
                if (campsite.lotteryId.isNotBlank() || campsite.pendingLotteryId.isNotBlank()) return@runTransaction "Campsite ${campsite.name} is already in a lottery"  // nat[17]
            }                                                                                                                                                             // nat[17]
            val recipientIds = cleanPendingIds.map { campsites[it]!!.ownerId }.distinct()                                                                                 // nat[17]
            val recipients = recipientIds.associateWith { ownerId ->                                                                                                      // nat[17]
                transaction.get(usersRef.document(ownerId))                                                                                                               // nat[17]
            }                                                                                                                                                             // nat[17]
            if (recipients.values.any { !it.exists() }) return@runTransaction "A campsite owner could not be found"                                                       // nat[17]
            transaction.set(doc, lottery)                                                                                                                                 // nat[17]
            for (campsiteId in cleanCampsiteIds) {                                                                                                                        // nat[17]
                transaction.update(campsiteRef.document(campsiteId), mapOf("lotteryId" to doc.id, "pendingLotteryId" to ""))                                              // nat[17]
            }                                                                                                                                                             // nat[17]
            for (campsiteId in cleanPendingIds) {                                                                                                                         // nat[17]
                transaction.update(campsiteRef.document(campsiteId), "pendingLotteryId", doc.id)                                                                          // nat[17]
                val invite = createLotteryInvite(lottery, campsites[campsiteId]!!)                                                                                        // nat[17]
                transaction.set(notificationRef.document(invite.id), invite)                                                                                              // nat[17]
                transaction.update(usersRef.document(invite.entrantId), "notifications", FieldValue.arrayUnion(invite.id))                                                // nat[17]
            }                                                                                                                                                             // nat[17]
            null                                                                                                                                                          // nat[17]
        }.addOnSuccessListener { error ->                                                                                                                                 // nat[17]
            if (error != null) {                                                                                                                                          // nat[17]
                onResult(Result.failure(IllegalStateException(error)))                                                                                                    // nat[17]
            } else {                                                                                                                                                      // nat[17]
                notifyViews()                                                                                                                                             // nat[17]
                onResult(Result.success(lottery))                                                                                                                         // nat[17]
            }                                                                                                                                                             // nat[17]
        }.addOnFailureListener { onResult(Result.failure(it)) }                                                                                                           // nat[17]
    }

    /**
     * fetches all users with the OWNER role, including admins who are also owners (US 03.11.01)
     *
     * @param includeSelf if false (default), excludes the current user so they dont invite themselves
     * @param onResult list of campsite owners, or empty list on failure
     */
    fun getAllCampsiteOwners(
        includeSelf: Boolean = false,
        onResult: (List<User>) -> Unit
    ) {
        // users save their roles as a list called roles so look inside it (see [25.a] in Citation.md)
        usersRef.whereArrayContains("roles", Role.OWNER.name).get()
            .addOnSuccessListener { documents ->
                val owners = documents.toObjects(User::class.java)
                    .filter { includeSelf || it.deviceId != currentDeviceId }
                onResult(owners)
            }
            .addOnFailureListener {
                onResult(emptyList())
            }
    }

    // Each campsite gets its own invite so one owner can receive multiple invites for a lottery.                           // nat[17]
    /**
     * Builds the deterministic notification document ID for one campsite invitation to a lottery.
     *
     * @param lotteryId ID of the lottery.
     * @param campsiteId ID of the invited campsite.
     */
    private fun lotteryInviteId(lotteryId: String, campsiteId: String) = "invite_${lotteryId}_$campsiteId"                  // nat[17]

    /**
     * Builds the invitation notification sent to a campsite owner when their campsite is invited to a lottery.
     *
     * @param lottery lottery receiving the campsite.
     * @param campsite campsite whose owner is being invited.
     */
    private fun createLotteryInvite(lottery: Lottery, campsite: Campsite): Notification {                                   // nat[17]
        val inviteRef = notificationRef.document(lotteryInviteId(lottery.id, campsite.id))                                  // nat[17]
        return Notification(                                                                                                // nat[17]
            id = inviteRef.id,                                                                                              // nat[17]
            entrantId = campsite.ownerId,                                                                                   // nat[17]
            ownerId = currentDeviceId,                                                                                      // nat[17]
            content = "You have been invited to add ${campsite.name} to ${lottery.name.ifBlank { "a lottery" }}.",          // nat[17]
            timestamp = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),  // nat[17]
            lotteryId = lottery.id,                                                                                         // nat[17]
            type = NotificationType.LOTTERY_INVITE,                                                                         // nat[17]
            delivered = true,                                                                                               // nat[17]
            campsiteName = campsite.name,                                                                                   // nat[17]
            campsiteId = campsite.id,                                                                                       // nat[17]
        )                                                                                                                   // nat[17]
    }                                                                                                                       // nat[17]

    /**
     * invites another campsite owner to add one of their campsites to a lottery
     *
     * the invite is a [Notification] of type [NotificationType.LOTTERY_INVITE] sent to the invited owner,
     * the view reads the type and shows accept and reject buttons for it
     * it is saved even if they turned notifications off, since it is something they have to answer
     * inviting the same owner again replaces their old invite instead of adding another one
     * the campsite is saved on the invite so accepting only needs the lottery and campsite ids
     *
     * @param lotteryId id of the lottery, the current user has to be one of its owners
     * @param invitedOwnerId device id of the owner being invited
     * @param campsiteId id of the invited owner's campsite to add, it has to be theirs and not in a lottery
     * @param onResult gets the invite notification or the failure
     */
    fun inviteOwnerToLottery(
        lotteryId: String,
        invitedOwnerId: String,
        campsiteId: String,
        onResult: (Result<Notification>) -> Unit = {}
    ) {
        if (currentDeviceId.isBlank()) {
            onResult(Result.failure(IllegalStateException("No device id set")))
            return
        }
        if (lotteryId.isBlank() || invitedOwnerId.isBlank() || campsiteId.isBlank()) {
            onResult(Result.failure(IllegalArgumentException("Lottery ID, owner ID, and campsite ID are required")))
            return
        }
        if (invitedOwnerId == currentDeviceId) {
            onResult(Result.failure(IllegalArgumentException("You cannot invite yourself")))
            return
        }
        val lotteryDoc = lotteryRef.document(lotteryId)                                                                                                                                               // nat[17]
        val campsiteDoc = campsiteRef.document(campsiteId)                                                                                                                                            // nat[17]
        val inviteDoc = notificationRef.document(lotteryInviteId(lotteryId, campsiteId))                                                                                                              // nat[17]
        var createdInvite: Notification? = null                                                                                                                                                       // nat[17]
        db.runTransaction<String?> { transaction ->                                                                                                                                                   // nat[17]
            val lottery = transaction.get(lotteryDoc).toObject(Lottery::class.java)                                                                                                                   // nat[17]
                ?: return@runTransaction "Lottery not found"                                                                                                                                          // nat[17]
            if (currentDeviceId !in lottery.ownerId) return@runTransaction "Only an owner of this lottery can invite other owners"                                                                    // nat[17]
            val campsite = transaction.get(campsiteDoc).toObject(Campsite::class.java)                                                                                                                // nat[17]
                ?: return@runTransaction "Campsite not found"                                                                                                                                         // nat[17]
            if (campsite.ownerId != invitedOwnerId) return@runTransaction "That campsite doesn't belong to the owner you're inviting"                                                                 // nat[17]
            if (campsiteId in lottery.campsiteIds) return@runTransaction "That campsite is already in this lottery"                                                                                   // nat[17]
            if (campsite.lotteryId.isNotBlank() || (campsite.pendingLotteryId.isNotBlank() && campsite.pendingLotteryId != lotteryId)) return@runTransaction "That campsite is already in a lottery"  // nat[17]
            val userDoc = transaction.get(usersRef.document(invitedOwnerId))                                                                                                                          // nat[17]
            if (!userDoc.exists()) return@runTransaction "Campsite owner not found"                                                                                                                   // nat[17]
            val invite = createLotteryInvite(lottery, campsite)                                                                                                                                       // nat[17]
            createdInvite = invite                                                                                                                                                                    // nat[17]
            transaction.update(lotteryDoc, "pendingCampsiteIds", FieldValue.arrayUnion(campsiteId))                                                                                                   // nat[17]
            transaction.update(campsiteDoc, "pendingLotteryId", lotteryId)                                                                                                                            // nat[17]
            transaction.set(inviteDoc, invite)                                                                                                                                                        // nat[17]
            transaction.update(userDoc.reference, "notifications", FieldValue.arrayUnion(invite.id))                                                                                                  // nat[17]
            null                                                                                                                                                                                      // nat[17]
        }.addOnSuccessListener { error ->                                                                                                                                                             // nat[17]
            if (error != null) {                                                                                                                                                                      // nat[17]
                onResult(Result.failure(IllegalStateException(error)))                                                                                                                                // nat[17]
            } else {                                                                                                                                                                                  // nat[17]
                notifyViews()                                                                                                                                                                         // nat[17]
                val invite = createdInvite                                                                                                                                                            // nat[17]
                if (invite == null) onResult(Result.failure(IllegalStateException("Created invite was not returned")))                                                                                // nat[17]
                else onResult(Result.success(invite))                                                                                                                                                 // nat[17]
            }                                                                                                                                                                                         // nat[17]
        }.addOnFailureListener { onResult(Result.failure(it)) }                                                                                                                                       // nat[17]
    }

    /**
     * gets the invite a lottery sent to an owner
     *
     * @param lotteryId id of the lottery that sent the invite
     * @param invitedOwnerId device id of the invited owner, defaults to [currentDeviceId]
     * @param onResult gets the invite notification, null if there isnt one, or the failure
     */
    fun getLotteryInvite(
        lotteryId: String,
        invitedOwnerId: String = currentDeviceId,
        campsiteId: String = "",  // nat[17]
        onResult: (Result<Notification?>) -> Unit,
    ) {
        if (lotteryId.isBlank() || invitedOwnerId.isBlank() || campsiteId.isBlank()) {                                // nat[17]
            onResult(Result.failure(IllegalArgumentException("Lottery ID, owner ID, and campsite ID are required")))  // nat[17]
            return
        }

        notificationRef.document(lotteryInviteId(lotteryId, campsiteId)).get()  // nat[17]
            .addOnSuccessListener { document ->
                if (!document.exists()) {
                    onResult(Result.success(null))
                    return@addOnSuccessListener
                }
                try {
                    onResult(Result.success(document.toObject(Notification::class.java)))
                } catch (e: RuntimeException) {
                    Log.e("Model", "Could not read invite ${document.id}", e)
                    onResult(Result.failure(e))
                }
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    /**
     * accepts a lottery invite, making the current owner a co-owner and adding their campsite
     *
     * the accept button can pass the invite notification's lotteryId and campsiteId straight in,
     * the saved invite is looked up from the lottery and the current owner and has to match them
     * runs in a transaction so it cant be accepted twice, the invite notification is deleted once accepted
     * the campsite has to belong to the current owner and cant already be in another lottery
     *
     * @param lotteryId id of the lottery the invite is for
     * @param campsiteId id of the campsite on the invite
     * @param onResult success or a failure saying why
     */
    fun acceptLotteryInvite(
        lotteryId: String,
        campsiteId: String,
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        if (currentDeviceId.isBlank()) {
            onResult(Result.failure(IllegalStateException("No device id set")))
            return
        }
        if (lotteryId.isBlank() || campsiteId.isBlank()) {
            onResult(Result.failure(IllegalArgumentException("Lottery ID and campsite ID are required")))
            return
        }

        val inviteId = lotteryInviteId(lotteryId, campsiteId)  // nat[17]
        val inviteDoc = notificationRef.document(inviteId)
        val lotteryDoc = lotteryRef.document(lotteryId)
        val campDoc = campsiteRef.document(campsiteId)

        // gives back why it couldnt accept or null if it did, like declineLotteryWin
        db.runTransaction<String?> { transaction ->
            // the invite id already includes the current owner, so it can only be one sent to them
            val invite = transaction.get(inviteDoc).toObject(Notification::class.java)
                ?: return@runTransaction "This invite was already answered"
            if (invite.type != NotificationType.LOTTERY_INVITE) {
                return@runTransaction "That notification isn't a lottery invite"
            }
            if (invite.campsiteId != campsiteId) return@runTransaction "That campsite isn't the one on the invite"
            if (invite.entrantId != currentDeviceId) return@runTransaction "That invite belongs to another owner"  // nat[17]
            val lottery = transaction.get(lotteryDoc).toObject(Lottery::class.java)
                ?: return@runTransaction "Lottery not found"
            if (campsiteId !in lottery.pendingCampsiteIds) return@runTransaction "That campsite is no longer pending"  // nat[17]
            val campsite = transaction.get(campDoc).toObject(Campsite::class.java)
                ?: return@runTransaction "Campsite not found"
            if (campsite.ownerId != currentDeviceId) return@runTransaction "You can only add your own campsite"
            if (campsite.lotteryId.isNotBlank() && campsite.lotteryId != lottery.id) {
                return@runTransaction "That campsite is already in another lottery"
            }
            if (campsite.pendingLotteryId.isNotBlank() && campsite.pendingLotteryId != lottery.id) {  // nat[17]
                return@runTransaction "That campsite is pending in another lottery"                   // nat[17]
            }                                                                                         // nat[17]

            transaction.update(
                lotteryDoc,
                "ownerId", FieldValue.arrayUnion(currentDeviceId),
                "campsiteIds", FieldValue.arrayUnion(campsiteId),
                "pendingCampsiteIds", FieldValue.arrayRemove(campsiteId),  // nat[17]
            )
            transaction.update(campDoc, mapOf("lotteryId" to lottery.id, "pendingLotteryId" to ""))  // nat[17]
            transaction.delete(inviteDoc)
            transaction.update(usersRef.document(currentDeviceId), "notifications", FieldValue.arrayRemove(inviteId))
            null
        }
            .addOnSuccessListener { error ->
                if (error != null) {
                    onResult(Result.failure(IllegalStateException(error)))
                    return@addOnSuccessListener
                }
                notifyViews()
                onResult(Result.success(Unit))
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    /**
     * rejects a lottery invite, the invite notification is deleted and nothing else changes
     *
     * the reject button can pass the invite notification's lotteryId straight in,
     * the saved invite is looked up from the lottery and the current owner like [acceptLotteryInvite]
     * runs in a transaction so it cant clash with accepting the same invite
     *
     * @param lotteryId id of the lottery the invite is for
     * @param onResult success or a failure saying why
     */
    fun rejectLotteryInvite(
        lotteryId: String,
        campsiteId: String = "",  // nat[17]
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        if (currentDeviceId.isBlank()) {
            onResult(Result.failure(IllegalStateException("No device id set")))
            return
        }
        if (lotteryId.isBlank()) {
            onResult(Result.failure(IllegalArgumentException("Lottery ID is required")))
            return
        }
        if (campsiteId.isBlank()) {                                                        // nat[17]
            onResult(Result.failure(IllegalArgumentException("Campsite ID is required")))  // nat[17]
            return                                                                         // nat[17]
        }                                                                                  // nat[17]

        val inviteId = lotteryInviteId(lotteryId, campsiteId)                              // nat[17]
        val inviteDoc = notificationRef.document(inviteId)
        val lotteryDoc = lotteryRef.document(lotteryId)                                  // nat[17]
        val campDoc = campsiteRef.document(campsiteId)                                   // nat[17]

        // gives back why it couldnt reject or null if it did, like acceptLotteryInvite  // nat[17]
        db.runTransaction<String?> { transaction ->
            // the invite id includes this campsite, and the notification verifies its recipient  // nat[17]
            val invite = transaction.get(inviteDoc).toObject(Notification::class.java)
                ?: return@runTransaction "This invite was already answered"
            if (invite.type != NotificationType.LOTTERY_INVITE) {
                return@runTransaction "That notification isn't a lottery invite"
            }
            if (invite.campsiteId != campsiteId || invite.entrantId != currentDeviceId) return@runTransaction "That invite doesn't match this campsite or owner"  // nat[17]
            val lottery = transaction.get(lotteryDoc).toObject(Lottery::class.java)                                                                               // nat[17]
                ?: return@runTransaction "Lottery not found"                                                                                                      // nat[17]
            if (campsiteId !in lottery.pendingCampsiteIds) return@runTransaction "That campsite is no longer pending"                                             // nat[17]
            val campsite = transaction.get(campDoc).toObject(Campsite::class.java)                                                                                // nat[17]
            transaction.update(lotteryDoc, "pendingCampsiteIds", FieldValue.arrayRemove(campsiteId))                                                              // nat[17]
            if (campsite?.pendingLotteryId == lotteryId) transaction.update(campDoc, "pendingLotteryId", "")                                                      // nat[17]
            transaction.delete(inviteDoc)
            transaction.update(usersRef.document(currentDeviceId), "notifications", FieldValue.arrayRemove(inviteId))
            null
        }
            .addOnSuccessListener { error ->
                if (error != null) {
                    onResult(Result.failure(IllegalStateException(error)))
                    return@addOnSuccessListener
                }
                notifyViews()
                onResult(Result.success(Unit))
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    /**
     * Deletes a lottery and performs the associated waitlist and campsite cleanup.
     *
     * @param lottery lottery to delete.
     * @param onResult receives true if deletion succeeds, otherwise false.
     */
    fun deleteLottery(lottery: Lottery, onResult: (Boolean) -> Unit = {}) {
        val lotteryDoc = lotteryRef.document(lottery.id)                                                                               // nat[17]
        db.runTransaction<String?> { transaction ->                                                                                    // nat[17]
            val current = transaction.get(lotteryDoc).toObject(Lottery::class.java)                                                    // nat[17]
                ?: return@runTransaction "Lottery not found"                                                                           // nat[17]
            if (currentDeviceId !in current.ownerId) return@runTransaction "Only a lottery owner can delete it"                        // nat[17]
            val campsiteIds = (current.campsiteIds + current.pendingCampsiteIds).distinct()                                            // nat[17]
            val campsiteById = campsiteIds.associateWith { campsiteId ->                                                               // nat[17]
                transaction.get(campsiteRef.document(campsiteId)).toObject(Campsite::class.java)                                       // nat[17]
            }                                                                                                                          // nat[17]
            val inviteByCampsiteId = current.pendingCampsiteIds.associateWith { campsiteId ->                                          // nat[17]
                transaction.get(notificationRef.document(lotteryInviteId(current.id, campsiteId))).toObject(Notification::class.java)  // nat[17]
            }                                                                                                                          // nat[17]
            val recipientIds = current.pendingCampsiteIds.mapNotNull { campsiteId ->                                                   // nat[17]
                inviteByCampsiteId[campsiteId]?.entrantId ?: campsiteById[campsiteId]?.ownerId                                         // nat[17]
            }.distinct()                                                                                                               // nat[17]
            val recipientDocs = recipientIds.associateWith { ownerId ->                                                                // nat[17]
                transaction.get(usersRef.document(ownerId))                                                                            // nat[17]
            }                                                                                                                          // nat[17]
            for (campsiteId in current.campsiteIds) {                                                                                  // nat[17]
                if (campsiteById[campsiteId]?.lotteryId == current.id) {                                                               // nat[17]
                    transaction.update(campsiteRef.document(campsiteId), "lotteryId", "")                                              // nat[17]
                }                                                                                                                      // nat[17]
            }                                                                                                                          // nat[17]
            for (campsiteId in current.pendingCampsiteIds) {                                                                           // nat[17]
                if (campsiteById[campsiteId]?.pendingLotteryId == current.id) {                                                        // nat[17]
                    transaction.update(campsiteRef.document(campsiteId), "pendingLotteryId", "")                                       // nat[17]
                }                                                                                                                      // nat[17]
                val inviteId = lotteryInviteId(current.id, campsiteId)                                                                 // nat[17]
                transaction.delete(notificationRef.document(inviteId))                                                                 // nat[17]
                val recipientId = inviteByCampsiteId[campsiteId]?.entrantId ?: campsiteById[campsiteId]?.ownerId                       // nat[17]
                if (recipientId != null && recipientDocs[recipientId]?.exists() == true) {                                             // nat[17]
                    transaction.update(usersRef.document(recipientId), "notifications", FieldValue.arrayRemove(inviteId))              // nat[17]
                }                                                                                                                      // nat[17]
            }                                                                                                                          // nat[17]
            transaction.delete(lotteryDoc)                                                                                             // nat[17]
            null                                                                                                                       // nat[17]
        }.addOnSuccessListener { error ->                                                                                              // nat[17]
            if (error != null) {                                                                                                       // nat[17]
                onResult(false)                                                                                                        // nat[17]
            } else {                                                                                                                   // nat[17]
                notifyViews()                                                                                                          // nat[17]
                onResult(true)                                                                                                         // nat[17]
            }                                                                                                                          // nat[17]
        }.addOnFailureListener { onResult(false) }                                                                                     // nat[17]
    }
    // the checks createLottery and updateLottery share, throws if something isnt valid [3.h]
    /**
     * Validates the proposed lottery settings before they are written to Firestore.
     *
     * @param name proposed lottery name.
     * @param campsiteIds official campsite IDs.
     * @param pendingCampsiteIds campsite IDs awaiting owner invitations.
     * @param registrationStart first registration date.
     * @param registrationEnd exclusive end of registration.
     * @param bookingStart first booking date.
     * @param bookingEnd exclusive end of booking.
     * @param numWinners number of winners to draw.
     * @param waitlistCapacity maximum waitlist size, with zero representing no limit. @return null when valid, otherwise an explanation of the invalid value.
     */
    private fun validateLottery(
        campsiteIds: List<String>, registrationStart: String, registrationEnd: String,
        bookingStart: String, bookingEnd: String, numWinners: Int, waitlistCapacity: Int,
    ) {
        require(campsiteIds.isNotEmpty()) { "A lottery needs at least one saved campsite" }
        val regStart = LocalDate.parse(registrationStart)
        val regEnd = LocalDate.parse(registrationEnd)
        val bookStart = LocalDate.parse(bookingStart)
        val bookEnd = LocalDate.parse(bookingEnd)
        require(regStart.isBefore(regEnd)) { "Registration must end after it starts" }
        require(bookStart.isBefore(bookEnd)) { "Booking must end after it starts" }
        require(!bookStart.isBefore(regEnd)) { "Registration period must end before the booking period starts" }
        require(numWinners > 0) { "Number of winners must be more than 0, was $numWinners" }
        require(waitlistCapacity >= 0) { "Waitlist capacity must be 0 or more, was $waitlistCapacity" }
    }

    /**
     * Validates and saves changes to a lottery, synchronizing its official and pending campsite associations and invitations.
     *
     * @param lotteryId ID of the lottery to update.
     * @param name updated lottery name.
     * @param campsiteIds official campsite IDs.
     * @param pendingCampsiteIds campsite IDs awaiting invitations.
     * @param registrationStart first registration date.
     * @param registrationEnd exclusive end of registration.
     * @param bookingStart first booking date.
     * @param bookingEnd exclusive end of booking.
     * @param numWinners number of winners.
     * @param waitlistCapacity maximum waitlist size, with zero meaning unlimited.
     * @param onResult receives the updated lottery or a failure.
     */
    fun updateLottery( // modified by AI [3.h], status handling nat[7]
        lotteryId: String,
        campsiteIds: List<String>,
        pendingCampsiteIds: List<String> = emptyList(),  // nat[17]
        registrationStart: String,
        registrationEnd: String,
        bookingStart: String,
        bookingEnd: String,
        numWinners: Int,
        waitlistCapacity: Int = 0,
        name: String = "",
        onResult: (Result<Lottery>) -> Unit  // nat[17]
    ) {
        val cleanIds = campsiteIds.filter { it.isNotBlank() }.distinct()
        val cleanPendingIds = pendingCampsiteIds.filter { it.isNotBlank() }.distinct()  // nat[17]
        val updatedStatus = try { // START nat[7]
            require(currentDeviceId.isNotBlank()) { "No device id set" }
            require(lotteryId.isNotBlank()) { "Lottery not found" }
            validateLottery(cleanIds, registrationStart, registrationEnd, bookingStart, bookingEnd, numWinners, waitlistCapacity)
            require(cleanIds.intersect(cleanPendingIds.toSet()).isEmpty()) { "A campsite cannot be official and pending" }  // nat[17]
            Lottery(
                registrationStart = registrationStart,
                registrationEnd = registrationEnd,
                bookingStart = bookingStart,
                bookingEnd = bookingEnd,
            ).registrationStatusOn()
        } catch (e: Exception) {
            onResult(Result.failure(e))
            return
        }

        val lotteryDoc = lotteryRef.document(lotteryId)
        var savedLottery: Lottery? = null                                                                                             // nat[17]
        db.runTransaction<String?> { transaction ->                                                                                   // nat[17]
            val current = transaction.get(lotteryDoc).toObject(Lottery::class.java)                                                   // nat[17]
                ?: return@runTransaction "Lottery not found"                                                                          // nat[17]
            if (currentDeviceId !in current.ownerId) return@runTransaction "Only an owner of this lottery can change it"              // nat[17]
            val referencedIds = (current.campsiteIds + current.pendingCampsiteIds + cleanIds + cleanPendingIds).distinct()            // nat[17]
            val campsiteById = referencedIds.associateWith { campsiteId ->                                                            // nat[17]
                transaction.get(campsiteRef.document(campsiteId)).toObject(Campsite::class.java)                                      // nat[17]
            }                                                                                                                         // nat[17]
            val inviteIds = (current.pendingCampsiteIds + cleanPendingIds).distinct()                                                 // nat[17]
            val inviteByCampsiteId = inviteIds.associateWith { campsiteId ->                                                          // nat[17]
                transaction.get(notificationRef.document(lotteryInviteId(lotteryId, campsiteId))).toObject(Notification::class.java)  // nat[17]
            }                                                                                                                         // nat[17]
            for (campsiteId in cleanIds) {                                                                                            // nat[17]
                val campsite = campsiteById[campsiteId] ?: return@runTransaction "Campsite not found: $campsiteId"                    // nat[17]
                if (campsite.ownerId != currentDeviceId && campsiteId !in current.campsiteIds) {                                      // nat[17]
                    return@runTransaction "A foreign campsite must be accepted before it becomes official"                            // nat[17]
                }                                                                                                                     // nat[17]
                if (campsite.lotteryId.isNotBlank() && campsite.lotteryId != lotteryId) {                                             // nat[17]
                    return@runTransaction "Campsite ${campsite.name} is already in another lottery"                                   // nat[17]
                }                                                                                                                     // nat[17]
                if (campsite.pendingLotteryId.isNotBlank() && campsite.pendingLotteryId != lotteryId) {                               // nat[17]
                    return@runTransaction "Campsite ${campsite.name} is already pending in another lottery"                           // nat[17]
                }                                                                                                                     // nat[17]
            }                                                                                                                         // nat[17]
            for (campsiteId in cleanPendingIds) {                                                                                     // nat[17]
                val campsite = campsiteById[campsiteId] ?: return@runTransaction "Campsite not found: $campsiteId"                    // nat[17]
                if (campsite.ownerId == currentDeviceId) return@runTransaction "Your campsite cannot be pending"                      // nat[17]
                if (campsiteId in current.campsiteIds) return@runTransaction "An accepted campsite cannot also be pending"            // nat[17]
                if (campsite.lotteryId.isNotBlank()) return@runTransaction "Campsite ${campsite.name} is already in a lottery"        // nat[17]
                if (campsite.pendingLotteryId.isNotBlank() && campsite.pendingLotteryId != lotteryId) {                               // nat[17]
                    return@runTransaction "Campsite ${campsite.name} is already pending in another lottery"                           // nat[17]
                }                                                                                                                     // nat[17]
                val invite = inviteByCampsiteId[campsiteId]                                                                           // nat[17]
                if (invite != null && (invite.campsiteId != campsiteId || invite.entrantId != campsite.ownerId)) {                    // nat[17]
                    return@runTransaction "The pending invite does not match its campsite owner"                                      // nat[17]
                }                                                                                                                     // nat[17]
            }                                                                                                                         // nat[17]
            val newlyInvitedIds = cleanPendingIds.filter { campsiteId ->                                                              // nat[17]
                campsiteId !in current.pendingCampsiteIds || inviteByCampsiteId[campsiteId] == null                                   // nat[17]
            }                                                                                                                         // nat[17]
            val revokedIds = current.pendingCampsiteIds.filterNot { it in cleanPendingIds }                                           // nat[17]
            val recipientIds = (newlyInvitedIds.mapNotNull { campsiteById[it]?.ownerId } +                                            // nat[17]
                    revokedIds.mapNotNull { inviteByCampsiteId[it]?.entrantId ?: campsiteById[it]?.ownerId }).distinct()                  // nat[17]
            val recipientDocs = recipientIds.associateWith { ownerId ->                                                               // nat[17]
                transaction.get(usersRef.document(ownerId))                                                                           // nat[17]
            }                                                                                                                         // nat[17]
            if (newlyInvitedIds.any { campsiteById[it]?.ownerId?.let { ownerId -> recipientDocs[ownerId]?.exists() } != true }) {     // nat[17]
                return@runTransaction "A campsite owner could not be found"                                                           // nat[17]
            }                                                                                                                         // nat[17]
            val newOwnerIds = cleanIds.map { campsiteById[it]!!.ownerId }.distinct()                                                  // nat[17]
            val newStatus = if (current.status == LotteryStatus.DRAWN) current.status else updatedStatus                              // nat[17]
            val updated = Lottery(                                                                                                    // nat[17]
                name = name,                                                                                                          // nat[17]
                id = current.id,                                                                                                      // nat[17]
                ownerId = newOwnerIds,                                                                                                // nat[17]
                campsiteIds = cleanIds,                                                                                               // nat[17]
                registrationStart = registrationStart,                                                                                // nat[17]
                registrationEnd = registrationEnd,                                                                                    // nat[17]
                bookingStart = bookingStart,                                                                                          // nat[17]
                bookingEnd = bookingEnd,                                                                                              // nat[17]
                numWinners = numWinners,                                                                                              // nat[17]
                waitlistCapacity = waitlistCapacity,                                                                                  // nat[17]
                status = newStatus,                                                                                                   // nat[17]
                waitlist = current.waitlist,                                                                                          // nat[17]
                pendingCampsiteIds = cleanPendingIds,                                                                                 // nat[17]
            )                                                                                                                         // nat[17]
            val updates = mutableMapOf<String, Any>(                                                                                  // nat[17]
                "name" to name,                                                                                                       // nat[17]
                "ownerId" to newOwnerIds,                                                                                             // nat[17]
                "campsiteIds" to cleanIds,                                                                                            // nat[17]
                "pendingCampsiteIds" to cleanPendingIds,                                                                              // nat[17]
                "registrationStart" to registrationStart,                                                                             // nat[17]
                "registrationEnd" to registrationEnd,                                                                                 // nat[17]
                "bookingStart" to bookingStart,                                                                                       // nat[17]
                "bookingEnd" to bookingEnd,                                                                                           // nat[17]
                "numWinners" to numWinners,                                                                                           // nat[17]
                "waitlistCapacity" to waitlistCapacity,                                                                               // nat[17]
            )                                                                                                                         // nat[17]
            if (current.status != LotteryStatus.DRAWN) updates["status"] = updatedStatus.name                                         // nat[17]
            transaction.update(lotteryDoc, updates)                                                                                   // nat[17]
            for (campsiteId in current.campsiteIds - cleanIds.toSet()) {                                                              // nat[17]
                if (campsiteById[campsiteId] != null) transaction.update(campsiteRef.document(campsiteId), "lotteryId", "")           // nat[17]
            }                                                                                                                         // nat[17]
            for (campsiteId in current.pendingCampsiteIds - cleanPendingIds.toSet()) {                                                // nat[17]
                if (campsiteById[campsiteId]?.pendingLotteryId == lotteryId) {                                                        // nat[17]
                    transaction.update(campsiteRef.document(campsiteId), "pendingLotteryId", "")                                      // nat[17]
                }                                                                                                                     // nat[17]
            }                                                                                                                         // nat[17]
            for (campsiteId in cleanIds) {                                                                                            // nat[17]
                transaction.update(campsiteRef.document(campsiteId), mapOf("lotteryId" to lotteryId, "pendingLotteryId" to ""))       // nat[17]
            }                                                                                                                         // nat[17]
            for (campsiteId in cleanPendingIds) {                                                                                     // nat[17]
                transaction.update(campsiteRef.document(campsiteId), "pendingLotteryId", lotteryId)                                   // nat[17]
            }                                                                                                                         // nat[17]
            for (campsiteId in newlyInvitedIds) {                                                                                     // nat[17]
                val invite = createLotteryInvite(updated, campsiteById[campsiteId]!!)                                                 // nat[17]
                transaction.set(notificationRef.document(invite.id), invite)                                                          // nat[17]
                transaction.update(usersRef.document(invite.entrantId), "notifications", FieldValue.arrayUnion(invite.id))            // nat[17]
            }                                                                                                                         // nat[17]
            for (campsiteId in revokedIds) {                                                                                          // nat[17]
                val inviteId = lotteryInviteId(lotteryId, campsiteId)                                                                 // nat[17]
                transaction.delete(notificationRef.document(inviteId))                                                                // nat[17]
                val recipientId = inviteByCampsiteId[campsiteId]?.entrantId ?: campsiteById[campsiteId]?.ownerId                      // nat[17]
                if (recipientId != null && recipientDocs[recipientId]?.exists() == true) {                                            // nat[17]
                    transaction.update(usersRef.document(recipientId), "notifications", FieldValue.arrayRemove(inviteId))             // nat[17]
                }                                                                                                                     // nat[17]
            }                                                                                                                         // nat[17]
            savedLottery = updated                                                                                                    // nat[17]
            null                                                                                                                      // nat[17]
        }.addOnSuccessListener { error ->                                                                                             // nat[17]
            if (error != null) {                                                                                                      // nat[17]
                onResult(Result.failure(IllegalStateException(error)))                                                                // nat[17]
            } else {                                                                                                                  // nat[17]
                val updated = savedLottery                                                                                            // nat[17]
                if (updated == null) {                                                                                                // nat[17]
                    onResult(Result.failure(IllegalStateException("Lottery update returned no result")))                              // nat[17]
                } else {                                                                                                              // nat[17]
                    notifyViews()                                                                                                     // nat[17]
                    onResult(Result.success(updated))                                                                                 // nat[17]
                }                                                                                                                     // nat[17]
            }                                                                                                                         // nat[17]
        }.addOnFailureListener { onResult(Result.failure(it)) }                                                                       // nat[17]
    }

    // START nat[7]
    /**
     * reconciles registration status with today's date, then draws registrations that have ended
     *
     * there is no server-side scheduler, so app startup calls this method
     */
    fun refreshLotteryStatuses(onResult: (Int) -> Unit = {}) {
        lotteryRef.whereIn(
            "status",
            listOf(LotteryStatus.INACTIVE.name, LotteryStatus.OPEN.name),
        ).get()
            .addOnSuccessListener { snapshot ->
                val updates = snapshot.documents.mapNotNull { document ->
                    val lottery = document.toObject(Lottery::class.java)
                    if (lottery == null) {
                        Log.e("Model", "Cannot read lottery ${document.id} to refresh its status")
                        return@mapNotNull null
                    }

                    val status = try {
                        lottery.registrationStatusOn()
                    } catch (exception: RuntimeException) {
                        Log.e("Model", "Cannot determine status for lottery ${document.id}", exception)
                        return@mapNotNull null
                    }

                    if (status == lottery.status) {
                        null
                    } else {
                        document.id to document.reference.update("status", status.name)
                    }
                }

                Tasks.whenAllComplete(updates.map { it.second })
                    .addOnSuccessListener { completed ->
                        completed.forEachIndexed { index, task ->
                            if (!task.isSuccessful) {
                                Log.e(
                                    "Model",
                                    "Failed to refresh status for lottery ${updates[index].first}",
                                    task.exception,
                                )
                            }
                        }
                        drawEndedLotteries(onResult)
                    }
                    .addOnFailureListener { exception ->
                        Log.e("Model", "Failed to refresh lottery statuses", exception)
                        onResult(0)
                    }
            }
            .addOnFailureListener { exception ->
                Log.e("Model", "Failed to load lotteries for status refresh", exception)
                onResult(0)
            }
    } // END nat[7]

    /**
     * Starts a Firestore snapshot listener that refreshes views and lottery registration statuses when lottery documents change. Does nothing if a listener is already active.
     */
    fun startLotteryStatusListener() {                                                  // nat[9]
        if (lotteryStatusListener != null) return                                       // nat[9]

        lotteryStatusListener = lotteryRef                                              // nat[9]
            .addSnapshotListener { snapshot, exception ->                               // nat[9]
                if (exception != null) {                                                // nat[9]
                    Log.e("Model", "Failed to listen for lottery changes", exception) // nat[9]
                    return@addSnapshotListener                                          // nat[9]
                }                                                                       // nat[9]
                if (snapshot == null) {                                                 // nat[9]
                    Log.e("Model", "Received an empty snapshot while listening for lottery changes") // nat[9]
                    return@addSnapshotListener                                          // nat[9]
                }                                                                       // nat[9]
                notifyViews()                                                           // nat[9]
                refreshLotteryStatuses()                                                // nat[9]
            }                                                                           // nat[9]
    }                                                                                   // nat[9]

    /**
     * Removes the active lottery snapshot listener and clears its registration reference.
     */
    fun stopLotteryStatusListener() {                                                   // nat[9]
        lotteryStatusListener?.remove()                                                 // nat[9]
        lotteryStatusListener = null                                                    // nat[9]
    }                                                                                   // nat[9]

    // rewritten in [14.a] in Citation.md
    /**
     * Gets a list of lotteries that the user is in
     *
     * waitlist entries live in the lottery document now so this finds the lotteries
     * whose entrantIds has the user then keeps the ones where their entry has one of the statuses
     * eg WAITING and SELECTED for the lotteries they can still do something about
     *
     * @param statuses which entry statuses count, every status if none are given
     * @param onResult gets the lotteries or an empty list if it failed
     */
    fun getLotteriesIn(vararg statuses: EntryStatus, onResult: (List<Lottery>) -> Unit) {
        lotteryRef.whereArrayContains("entrantIds", currentDeviceId).get()
            .addOnSuccessListener { documents ->
                val lotteries = documents.toObjects(Lottery::class.java).filter { lottery ->
                    val entry = lottery.entryFor(currentDeviceId) ?: return@filter false
                    statuses.isEmpty() || entry.status in statuses
                }
                onResult(lotteries)
            }
            .addOnFailureListener { onResult(emptyList()) }
    }

    /**
     * gets one lottery by its id
     *
     * @param lotteryId id of the lottery, eg a campsites lotteryId, blank means no lottery
     * @param onResult gets the lottery or null if there isnt one or it couldnt be read
     */
    fun getLotteryById(lotteryId: String, onResult: (Lottery?) -> Unit) {
        if (lotteryId.isBlank()) {
            onResult(null)
            return
        }
        lotteryRef.document(lotteryId).get()
            .addOnSuccessListener { snapshot ->
                val lottery = try {
                    snapshot.toObject(Lottery::class.java)
                } catch (e: RuntimeException) {
                    Log.e("Model", "Skipping unreadable lottery ${snapshot.id}", e)
                    null
                }
                onResult(lottery)
            }
            .addOnFailureListener { onResult(null) }
    }

    /**
     * gets every lottery a campsite is in, a lottery lists its campsites in campsiteIds
     *
     * @param campsiteId id of the campsite
     * @param onResult gets the lotteries or an empty list if it failed, unreadable ones are skipped
     */
    fun getLotteriesForCampsite(campsiteId: String, onResult: (List<Lottery>) -> Unit) {
        if (campsiteId.isBlank()) {
            onResult(emptyList())
            return
        }
        lotteryRef.whereArrayContains("campsiteIds", campsiteId).get()
            .addOnSuccessListener { documents ->
                onResult(documents.documents.mapNotNull { d ->
                    try {
                        d.toObject(Lottery::class.java)
                    } catch (e: RuntimeException) {
                        Log.e("Model", "Skipping unreadable lottery ${d.id}", e)
                        null
                    }
                })
            }
            .addOnFailureListener { onResult(emptyList()) }
    }

    /**
     * gets the lotteries an owner runs or co-owns
     *
     * Lottery.ownerId is a list so an owner who accepted an invite is found too
     *
     * @param ownerId device id of the owner, the current user by default
     * @param onResult gets the lotteries or an empty list if it failed
     */
    fun getLotteriesByOwner(ownerId: String = currentDeviceId, onResult: (List<Lottery>) -> Unit) {
        if (ownerId.isBlank()) {
            onResult(emptyList())
            return
        }
        lotteryRef.whereArrayContains("ownerId", ownerId).get()
            .addOnSuccessListener { documents ->
                // one bad document shouldnt hide the rest, same as toCampsites
                onResult(documents.documents.mapNotNull { d ->
                    try {
                        d.toObject(Lottery::class.java)
                    } catch (e: RuntimeException) {
                        Log.e("Model", "Skipping unreadable lottery ${d.id}", e)
                        null
                    }
                })
            }
            .addOnFailureListener { onResult(emptyList()) }
    }

    /**
     * draws every open lottery whose registration period is over (US 02.05.01)
     *
     * theres no server, so App calls this when the app starts and whichever device
     * gets there first does the draw. drawLotteryWinner runs in a transaction and
     * refuses lotteries that are already drawn, so a lottery is never drawn twice
     *
     * @param onResult gets how many lotteries were ready to draw
     */
    fun drawEndedLotteries(onResult: (Int) -> Unit = {}) {
        lotteryRef.whereEqualTo("status", LotteryStatus.OPEN.name).get()
            .addOnSuccessListener { snapshot ->
                val ended = snapshot.documents
                    .mapNotNull { it.toObject(Lottery::class.java) }
                    .filter { it.registrationEndedOn() }
                // another device might draw it first, thats fine the transaction just fails here
                ended.forEach { drawLotteryWinner(it.id) { } }
                onResult(ended.size)
            }
            .addOnFailureListener { onResult(0) }
    }

    /**
     * draws the winners of a lottery from the entrants still waiting
     *
     * the lottery has to be OPEN and its registration period has to be over
     * winners get SELECTED, everyone else NOT_SELECTED and the lottery becomes DRAWN
     *
     * @param lotId id of the lottery
     * @param onResult gets the device ids of the winners or the failure
     */
    fun drawLotteryWinner(
        lotId: String,
        onResult: (Result<List<String>>) -> Unit
    ) {
        val lotteryDocument = lotteryRef.document(lotId)

        // returns the winners, the people who didnt win, and the lottery for its owner and name
        db.runTransaction<Triple<List<String>, List<String>, Lottery>> { transaction ->
            val snapshot = transaction.get(lotteryDocument)
            val lottery = snapshot.toObject(Lottery::class.java)
            if (!snapshot.exists() || lottery == null) throw Exception("Lottery not found")

            if (!lottery.registrationEndedOn()) throw Exception("Registration has not ended")
            if (lottery.status != LotteryStatus.OPEN) throw Exception("Lottery has already been drawn")
            if (lottery.numWinners <= 0) throw Exception("Invalid winner count")

            val waiting = lottery.waitlist.filter { it.status == EntryStatus.WAITING }

            // fewer entrants than winners means everyone wins, take() just returns them all
            val winnerIds = waiting.shuffled().take(lottery.numWinners).map { it.deviceId }
            val winnerSet = winnerIds.toSet()
            waiting.forEach {
                it.status = if (it.deviceId in winnerSet) EntryStatus.SELECTED else EntryStatus.NOT_SELECTED
            }

            transaction.update(
                lotteryDocument,
                "waitlist", lottery.waitlist,
                "status", LotteryStatus.DRAWN.name,
                "winnerIds", winnerIds
            )
            Triple(winnerIds, waiting.map { it.deviceId }.filter { it !in winnerSet }, lottery)
        }
            .addOnSuccessListener { (winners, others, lottery) ->
                // only the device whose transaction went through gets here, so nobody is notified twice
                // any device can do the automatic draw, so the lotterys owner is the sender not this device
                // so it shows in the owners sent notifications (US 02.10.02)
                val sender = lottery.ownerId.firstOrNull() ?: ""
                val which = if (lottery.name.isBlank()) "the lottery" else "the ${lottery.name} lottery"
                // US 01.03.01
                winners.forEach {
                    notifyUser("You won $which, you can book your dates now", it, sender, lotId, NotificationType.LOTTERY)
                }
                // US 01.03.02
                others.forEach {
                    notifyUser("You were not selected in $which this time", it, sender, lotId, NotificationType.LOTTERY)
                }
                onResult(Result.success(winners))
                notifyViews()
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }
    //endregion



    //region Waitlist
    // This entire region is rewritten by claude sonnet 5.5
    // Prompt: "Can you change the Waitlist functions in model to update the waitlist in the lottery when someone joins and leaves? Should we use a whole subcollection to store waitlist entries? it is probably easier to get rid of the subcollection, yea get rid of the sub collection and change it so that all waitlist entries are just stored in the list that is in the lottery's document."
    // 2026-11-23

    // entrants should be able to join the waiting list
    /**
     * Adds the current user to the waitlist of the specified lottery.
     *
     * the entry is added to the waitlist list in the lottery document, in a transaction so two people
     * joining at once cant overwrite each other or go over the capacity
     * a waitlistCapacity of 0 or less means no limit
     *
     * @param lottery Target lottery to join
     * @param onResult true if joined successfully, false if full, already joined, registration is closed, or failed
     *
     * the entrant gets a notification from the lotterys owner once they're on the waitlist (US 02.10.01)
     */
    fun joinWaitlist(lottery: Lottery, onResult: (Boolean) -> Unit) {
        val lotteryDoc = lotteryRef.document(lottery.id)
        // the saved lottery, for its name and owner in the joined notification
        var saved: Lottery? = null

        db.runTransaction<Boolean> { transaction ->
            val snapshot = transaction.get(lotteryDoc)
            if (!snapshot.exists()) return@runTransaction false // lottery doesnt exist

            val current = snapshot.toObject(Lottery::class.java) ?: return@runTransaction false
            saved = current
            val entries = current.waitlist

            // lotteries are drawn automatically once registration ends, so no joining after that (US 02.05.01)
            if (current.status != LotteryStatus.OPEN || !current.registrationOpenOn()) {
                return@runTransaction false // registration closed or already drawn
            }
            if (entries.any { it.deviceId == currentDeviceId }) return@runTransaction false // already joined
            if (current.waitlistCapacity > 0 && entries.size >= current.waitlistCapacity) {
                return@runTransaction false // waitlist is full
            }

            val newEntry = WaitlistEntry(
                deviceId = currentDeviceId,
                lotteryId = lottery.id,
                status = EntryStatus.WAITING
            )
            transaction.update(
                lotteryDoc,
                "waitlist", entries + newEntry,
                "entrantIds", FieldValue.arrayUnion(currentDeviceId)
            )
            true
        }
            .addOnSuccessListener { joined ->
                onResult(joined)
                if (joined) {
                    // tell them they made it onto the waitlist, from the lotterys owner (US 02.10.01)
                    // so it also shows in the owners sent notifications (US 02.10.02)
                    val joinedLottery = saved ?: lottery
                    val which = if (joinedLottery.name.isBlank()) "the lottery" else "the ${joinedLottery.name} lottery"
                    notifyUser(
                        "You joined the waitlist for $which",
                        currentDeviceId,
                        joinedLottery.ownerId.firstOrNull() ?: "",
                        lottery.id,
                        NotificationType.LOTTERY,
                    )
                    notifyViews()
                }
            }
            .addOnFailureListener { onResult(false) }
    }

    // entrants need to be able to leave waitlist
    /**
     * leaves the waitlist of the lottery
     *
     * @param lottery Lottery that the entrant wants to leave waitlist from
     * @param onResult true if they are off the waitlist, false if it failed
     */
    fun leaveWaitlist(lottery: Lottery, onResult: (Boolean) -> Unit) {
        removeFromWaitlist(lottery.id)
            .addOnSuccessListener {
                onResult(true) // also true if they were never on it
                notifyViews()
            }
            .addOnFailureListener { onResult(false) }
    }

    // takes the current user out of one lottery, arrayRemove cant be used because it needs the exact entry
    // and the entry status may have changed since they joined
    /**
     * Removes the specified user from a lottery waitlist and returns the Firestore task representing the operation.
     *
     * @param lotteryId ID of the lottery.
     * @param deviceId device ID to remove; defaults to the current user.
     * @return task that completes when the waitlist update finishes.
     */
    fun removeFromWaitlist(lotteryId: String, deviceId: String = currentDeviceId): Task<Void> { // modified [6.h]
        val lotteryDoc = lotteryRef.document(lotteryId)
        return db.runTransaction<Void> { transaction ->
            val snapshot = transaction.get(lotteryDoc)
            val entries = snapshot.toObject(Lottery::class.java)?.waitlist ?: emptyList()
            transaction.update(
                lotteryDoc,
                "waitlist", entries.filter { it.deviceId != deviceId },
                "entrantIds", FieldValue.arrayRemove(deviceId)
            )
            null
        }
    }

    // see [14.a] in Citation.md
    /**
     * lets a lottery winner say no to their win (US 01.04.03)
     *
     * eg they changed their mind or none of the available dates work
     * their entry goes from SELECTED to DECLINED in a transaction so it cant clash with reserving
     * it stays on the waitlist so the owner can still see who declined
     *
     * @param lottery the lottery they won
     * @param onResult success once its declined or a failure saying why eg they already reserved
     */
    fun declineLotteryWin(lottery: Lottery, onResult: (Result<Unit>) -> Unit = {}) {
        if (lottery.id.isBlank()) {
            onResult(Result.failure(IllegalArgumentException("Lottery not found")))
            return
        }
        val lotteryDoc = lotteryRef.document(lottery.id)
        // gives back why it couldnt decline or null if it did so the message isnt lost inside firestores exception
        db.runTransaction<String?> { transaction ->
            val current = transaction.get(lotteryDoc).toObject(Lottery::class.java)
                ?: return@runTransaction "Lottery not found"
            current.whyNotAWinner(currentDeviceId)?.let { return@runTransaction it }
            transaction.update(lotteryDoc, "waitlist", withMyStatus(current, EntryStatus.DECLINED))
            null
        }
            .addOnSuccessListener { error ->
                if (error != null) {
                    onResult(Result.failure(IllegalStateException(error)))
                    return@addOnSuccessListener
                }
                onResult(Result.success(Unit))
                notifyViews()
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    // the lotterys waitlist with the current users entry set to a new status
    // see [14.a] in Citation.md
    /**
     * Returns the entries in a lottery waitlist that have the requested status and belong to the current user.
     *
     * @param lottery lottery whose waitlist is inspected.
     * @param status waitlist status to match.
     */
    private fun withMyStatus(lottery: Lottery, status: EntryStatus): List<WaitlistEntry> =
        lottery.waitlist.map {
            if (it.deviceId == currentDeviceId) WaitlistEntry(deviceId = it.deviceId, lotteryId = it.lotteryId, status = status) else it
        }

    /**
     * Retrieves the waitlist for a lottery and returns it as a result so read failures can be reported.
     *
     * @param lottery lottery whose waitlist should be retrieved.
     * @param onResult receives the waitlist or a failure.
     */
    fun getWaitlist(lottery: Lottery, onResult: (Result<List<WaitlistEntry>>) -> Unit) {
        lotteryRef.document(lottery.id).get()
            .addOnSuccessListener { snapshot ->
                val current = snapshot.toObject(Lottery::class.java)
                if (current == null) {
                    onResult(Result.failure(Exception("Lottery not found")))
                    return@addOnSuccessListener
                }
                onResult(Result.success(current.waitlist.filter { it.status == EntryStatus.WAITING }))
            }
            .addOnFailureListener { exception ->
                onResult(Result.failure(exception))
            }
    }
    //endregion


    //region Reservations
    /**
     * Create a reservation for a campsite
     *
     * the current user is the entrant and the lottery is the one the campsite is in
     * once its saved the entrant gets a confirmation notification (US 01.05.01)
     * if the campsite has rules the entrant has to have agreed to them first (US 02.11.01)
     *
     * @param checkIn check in date like 2027-05-01
     * @param checkOut check out date like 2027-05-03
     * @param guests number of guests
     * @param campsite the campsite to book
     * @param rulesAccepted true if the entrant agreed to the campsite rules
     * @param onResult gets the saved reservation or a failure if the rules werent agreed to or saving failed
     */
    fun makeReservation(
        checkIn: String,
        checkOut: String,
        guests: Int,
        campsite: Campsite,
        rulesAccepted: Boolean = false,
        onResult: (Result<Reservation>) -> Unit = {}
    ) {
        if (campsite.hasRules() && !rulesAccepted) {
            onResult(Result.failure(IllegalArgumentException("You have to agree to the campsite rules first")))
            return
        }
        val doc = reservationRef.document()
        val newReservation = Reservation(
            id = doc.id,
            campsiteId = campsite.id,
            entrantId = currentDeviceId,
            checkIn = checkIn,
            checkOut = checkOut,
            numGuests = guests,
            status = ReservationStatus.ACTIVE,
            rulesAccepted = rulesAccepted,
            lotteryId = campsite.lotteryId
        )
        doc.set(newReservation)
            .addOnSuccessListener {
                // notifyUser skips it if they opted out so the csv download is the backup (US 01.05.02)
                notifyUser(
                    "Your reservation at ${campsite.name} from $checkIn to $checkOut is confirmed",
                    currentDeviceId,
                    type = NotificationType.RESERVATION,
                    campsiteName = campsite.name,
                )
                onResult(Result.success(newReservation))
                notifyViews()
            }
            .addOnFailureListener { exception -> onResult(Result.failure(exception)) }
    }

    // see [14.a] in Citation.md
    /**
     * books a stay at one of the campsites of a lottery the current user won (US 01.04.01 01.04.02)
     *
     * the stay has to fit in the campsites available dates and the winner can only reserve once
     * the reservation is saved and their entry goes from SELECTED to RESERVED in one transaction
     * so tapping twice cant book two stays
     * once its saved the entrant gets a confirmation notification (US 01.05.01)
     *
     * the booked dates are read before the transaction since firestore transactions cant run queries
     * so two winners booking the same nights at the exact same time could still both get them
     *
     * @param lottery the lottery they won
     * @param campsite which of the lotterys campsites they picked
     * @param checkIn check in date like 2027-05-01
     * @param checkOut check out date like 2027-05-03
     * @param guests number of guests
     * @param rulesAccepted true if the entrant agreed to the campsite rules (US 02.11.01)
     * @param today the date to compare against so tests can pick one
     * @param onResult gets the saved reservation or a failure saying whats wrong
     */
    fun reserveLotteryWin(
        lottery: Lottery,
        campsite: Campsite,
        checkIn: String,
        checkOut: String,
        guests: Int,
        rulesAccepted: Boolean = false,
        today: LocalDate = LocalDate.now(),
        onResult: (Result<Reservation>) -> Unit = {}
    ) {
        val fail = { message: String -> onResult(Result.failure(IllegalArgumentException(message))) }
        if (lottery.id.isBlank()) return fail("Lottery not found")
        if (campsite.id !in lottery.campsiteIds) return fail("That campsite isn't part of this lottery")
        if (!campsite.canHold(guests)) return fail("This campsite fits at most ${campsite.maxOccupancy} guests")
        if (campsite.hasRules() && !rulesAccepted) return fail("You have to agree to the campsite rules first")

        getBookedDates(campsite.id) { booked ->
            if (!campsite.availability.canBook(DateRange(checkIn, checkOut), booked, today)) {
                return@getBookedDates fail("Those dates aren't available")
            }

            val lotteryDoc = lotteryRef.document(lottery.id)
            val reservationDoc = reservationRef.document()
            val newReservation = Reservation(
                id = reservationDoc.id,
                campsiteId = campsite.id,
                entrantId = currentDeviceId,
                checkIn = checkIn,
                checkOut = checkOut,
                numGuests = guests,
                status = ReservationStatus.ACTIVE,
                rulesAccepted = rulesAccepted,
                lotteryId = lottery.id
            )

            // gives back why it couldnt reserve or null if it did so the message isnt lost inside firestores exception
            db.runTransaction<String?> { transaction ->
                // read the saved lottery since the one the view has might be out of date
                val current = transaction.get(lotteryDoc).toObject(Lottery::class.java)
                    ?: return@runTransaction "Lottery not found"
                current.whyCantReserve(currentDeviceId, today)?.let { return@runTransaction it }
                transaction.set(reservationDoc, newReservation)
                transaction.update(lotteryDoc, "waitlist", withMyStatus(current, EntryStatus.RESERVED))
                null
            }
                .addOnSuccessListener { error ->
                    if (error != null) return@addOnSuccessListener fail(error)
                    notifyUser(
                        "Your reservation at ${campsite.name} from $checkIn to $checkOut is confirmed",
                        currentDeviceId,
                        lotteryId = lottery.id,
                        type = NotificationType.RESERVATION,
                        campsiteName = campsite.name,
                    )
                    onResult(Result.success(newReservation))
                    notifyViews()
                }
                .addOnFailureListener { onResult(Result.failure(it)) }
        }
    }

    /**
     * lets an owner reject a booked reservation eg when a fire closes the campsite (US 02.08.01)
     *
     * only stays that are active and not over yet can be rejected
     * rejecting frees the dates since booked dates only count active reservations
     *
     * once its rejected the entrant who booked it gets a notification
     *
     * @param reservation the reservation to reject
     * @param onResult success once its rejected or a failure if it wasnt found wasnt active or saving failed
     */
    fun rejectReservation(reservation: Reservation, onResult: (Result<Unit>) -> Unit = {}) {
        endActiveReservation(reservation.id, ReservationStatus.REJECTED) { result ->
            if (result.isSuccess) {
                notifyReservationEnded(reservation, reservation.entrantId, "was rejected by the campsite owner", currentDeviceId)
            }
            onResult(result)
        }
    }

    /**
     * lets an entrant cancel one of their reservations
     *
     * only stays that are active and not over yet can be cancelled
     * cancelling frees the dates since booked dates only count active reservations
     *
     * once its cancelled the entrant gets a confirmation notification (US 01.07.02)
     *
     * @param reservation the reservation to cancel
     * @param onResult success once its cancelled or a failure if it wasnt found wasnt active or saving failed
     */
    fun cancelReservation(reservation: Reservation, onResult: (Result<Unit>) -> Unit = {}) {
        endActiveReservation(reservation.id, ReservationStatus.CANCELLED) { result ->
            if (result.isSuccess) {
                // the entrant is cancelling their own so its them if the id wasnt saved
                notifyReservationEnded(reservation, reservation.entrantId.ifBlank { currentDeviceId }, "was cancelled")
            }
            onResult(result)
        }
    }

    /**
     * tells the entrant who booked a reservation that it was cancelled or rejected
     *
     * reservations only keep the campsite id so this looks up the name for the message
     *
     * @param reservation the reservation that ended
     * @param entrantId who to tell and nobody gets told if its blank
     * @param what how it ended like was cancelled
     * @param ownerId the owner who ended it, or blank if the entrant cancelled it themselves (US 02.10.02)
     */
    private fun notifyReservationEnded(reservation: Reservation, entrantId: String, what: String, ownerId: String = "") {
        if (entrantId.isBlank()) return
        val sendNotification = { campsite: Campsite? ->
            val where = campsite?.name ?: "your campsite"
            notifyUser(
                "Your reservation at $where from ${reservation.checkIn} to ${reservation.checkOut} $what",
                entrantId,
                ownerId,
                type = NotificationType.CANCELLATION,
                campsiteName = campsite?.name ?: "",
            )
        }
        // firestore throws on a blank document id so skip the lookup then
        if (reservation.campsiteId.isBlank()) sendNotification(null)
        else getCampsite(reservation.campsiteId, sendNotification)
    }

    /**
     * moves an active reservation to cancelled or rejected
     *
     * reads the saved reservation first since the one the view has might be out of date
     *
     * @param reservationId id of the reservation
     * @param newStatus what to set it to
     * @param onResult success once its saved or a failure if it wasnt found wasnt active or saving failed
     */
    private fun endActiveReservation(
        reservationId: String,
        newStatus: ReservationStatus,
        onResult: (Result<Unit>) -> Unit,
    ) {
        val reservationDoc = reservationRef.document(reservationId)

        reservationDoc.get()
            .addOnSuccessListener { document ->
                val saved = document.toObject(Reservation::class.java)
                if (saved == null) {
                    onResult(Result.failure(Exception("Reservation not found")))
                    return@addOnSuccessListener
                }

                // a stay thats already over cant be cancelled or rejected even if its still saved as active
                if (!runCatching { saved.isActive() }.getOrDefault(false)) {
                    onResult(Result.failure(Exception("Reservation is not active")))
                    return@addOnSuccessListener
                }

                reservationDoc.update("status", newStatus.name)
                    .addOnSuccessListener {
                        onResult(Result.success(Unit))
                        notifyViews()
                    }
                    .addOnFailureListener { exception -> onResult(Result.failure(exception)) }
            }
            .addOnFailureListener { exception -> onResult(Result.failure(exception)) }
    }

    /**
     * gets the status of every reservation the current user has
     */
    fun getReservationByUID(onResult: (Result<List<ReservationStatus>>) -> Unit) {
        reservationRef.whereEqualTo("entrantId", currentDeviceId).get()
            .addOnSuccessListener { documents ->
                val statuses = documents.documents.mapNotNull { doc ->
                    doc.getString("status")?.let { ReservationStatus.valueOf(it) }
                }

                onResult(Result.success(statuses))
            }
            .addOnFailureListener { exception ->
                onResult(Result.failure(exception))
            }
    }

    /**
     * gets the current users reservations that are still active
     *
     * @param onResult gets the reservations or an empty list if it failed
     */
    fun getActiveReservations(onResult: (List<Reservation>) -> Unit) {
        reservationRef.whereEqualTo("entrantId", currentDeviceId)
            .whereEqualTo("status", "ACTIVE").get()
            .addOnSuccessListener { documents ->
                val reservations = documents.toObjects(Reservation::class.java)
                onResult(reservations)
            }
            .addOnFailureListener {
                onResult(emptyList())
            }
    }

    /**
     * gets the current users cancelled reservations for the reservations view
     *
     * @param onResult gets the reservations or an empty list if it failed
     */
    fun getCancelledReservations(onResult: (List<Reservation>) -> Unit) {
        reservationRef.whereEqualTo("entrantId", currentDeviceId)
            .whereEqualTo("status", "CANCELLED").get()
            .addOnSuccessListener { documents ->
                val reservations = documents.toObjects(Reservation::class.java)
                onResult(reservations)
            }
            .addOnFailureListener {
                onResult(emptyList())
            }
    }

    // Avery's owner reservation functions (#194), brought back after the dev merge dropped them.
    // Changed to match this branch: they use the current user instead of an ownerId parameter
    // (like getCampsiteByOwner) and don't call notifyViews since they only read data

    /**
     * removes user from reservation, this allows user to decline reservation
     *
     * saved as cancelled since rejected is only for the owner rejecting the entrant
     *
     * @param reservation the Reservation object that the user is declining
     */
    fun declineReservation(reservation: Reservation) {
        reservationRef.document(reservation.id).update(
            "status", ReservationStatus.CANCELLED.name
        ).addOnSuccessListener { notifyViews() }
    }

    /**
     * gets every reservation at the current owners campsites with the campsite and entrant name for each card
     *
     * reservations only keep ids so this finds the owners campsites first then their reservations
     * then the entrants names
     * whereIn takes at most 30 values so the ids are asked for in chunks
     *
     * @param onResult gets the reservations or an empty list if anything failed
     */
    private fun getOwnerReservations(onResult: (List<OwnerReservation>) -> Unit) {
        campsiteRef.whereEqualTo("ownerId", currentDeviceId).get()
            .addOnSuccessListener { campDocs ->
                val campsites = campDocs.toObjects(Campsite::class.java).associateBy { it.id }
                if (campsites.isEmpty()) {
                    onResult(emptyList())
                    return@addOnSuccessListener
                }

                val reservationQueries = campsites.keys.chunked(30).map {
                    reservationRef.whereIn("campsiteId", it).get()
                }
                Tasks.whenAllSuccess<QuerySnapshot>(reservationQueries)
                    .addOnSuccessListener { reservationSnaps ->
                        val reservations = reservationSnaps.flatMap { it.toObjects(Reservation::class.java) }
                        val entrantIds = reservations.map { it.entrantId }.filter { it.isNotBlank() }.distinct()
                        if (entrantIds.isEmpty()) {
                            onResult(reservations.map { OwnerReservation(it, campsites[it.campsiteId], "") })
                            return@addOnSuccessListener
                        }

                        // user docs are keyed by device id so look them up by document id
                        val userQueries = entrantIds.chunked(30).map {
                            usersRef.whereIn(FieldPath.documentId(), it).get()
                        }
                        Tasks.whenAllSuccess<QuerySnapshot>(userQueries)
                            .addOnSuccessListener { userSnaps ->
                                val names = userSnaps.flatMap { it.documents }
                                    .associate { it.id to (it.getString("name") ?: "") }
                                onResult(reservations.map {
                                    OwnerReservation(it, campsites[it.campsiteId], names[it.entrantId] ?: "")
                                })
                            }
                            .addOnFailureListener { onResult(emptyList()) }
                    }
                    .addOnFailureListener { onResult(emptyList()) }
            }
            .addOnFailureListener { onResult(emptyList()) }
    }

    /**
     * gets the active reservations at all of the current owners campsites
     *
     * @param onResult gets the reservations sorted by check in or an empty list if it failed
     */
    fun getOwnerActiveReservations(onResult: (List<OwnerReservation>) -> Unit) {
        getOwnerReservations { all ->
            val today = LocalDate.now()
            // skip any reservation saved with bad dates instead of crashing
            onResult(all.filter { runCatching { it.reservation.isActive(today) }.getOrDefault(false) }
                .sortedBy { it.reservation.checkIn })
        }
    }

    /**
     * gets the past reservations at all of the current owners campsites
     *
     * @param onResult gets the reservations newest first or an empty list if it failed
     */
    fun getOwnerPastReservations(onResult: (List<OwnerReservation>) -> Unit) {
        getOwnerReservations { all ->
            val today = LocalDate.now()
            // skip any reservation saved with bad dates instead of crashing
            onResult(all.filter { runCatching { it.reservation.isPast(today) }.getOrDefault(false) }
                .sortedByDescending { it.reservation.checkIn })
        }
    }

    /**
     * gets the cancelled and rejected reservations at all of the current owners campsites
     *
     * rejected ones are in here too so they dont disappear after the owner rejects them (US 02.08.01)
     *
     * @param onResult gets the reservations sorted by check in or an empty list if it failed
     */
    fun getOwnerCancelledReservations(onResult: (List<OwnerReservation>) -> Unit) {
        getOwnerReservations { all ->
            onResult(all.filter { it.reservation.isCancelled() || it.reservation.isRejected() }
                .sortedBy { it.reservation.checkIn })
        }
    }

    /**
     * gets every reservation an entrant made with the campsite for each card
     *
     * reservations only keep the campsite id so this looks the campsites up after
     * whereIn takes at most 30 values so the ids are asked for in chunks
     *
     * @param entrantId device id of the entrant
     * @param onResult gets the reservations or an empty list if anything failed
     */
    private fun getEntrantReservations(entrantId: String, onResult: (List<EntrantReservation>) -> Unit) {
        reservationRef.whereEqualTo("entrantId", entrantId).get()
            .addOnSuccessListener { reservationDocs ->
                val reservations = reservationDocs.toObjects(Reservation::class.java)
                val campsiteIds = reservations.map { it.campsiteId }.filter { it.isNotBlank() }.distinct()

                // campsite docs are keyed by campsite id so look them up by document id
                val campsiteQueries = campsiteIds.chunked(30).map {
                    campsiteRef.whereIn(FieldPath.documentId(), it).get()
                }
                Tasks.whenAllSuccess<QuerySnapshot>(campsiteQueries)
                    .addOnSuccessListener { campsiteSnaps ->
                        val campsites = campsiteSnaps.flatMap { it.toObjects(Campsite::class.java) }
                            .associateBy { it.id }
                        onResult(reservations.map { EntrantReservation(it, campsites[it.campsiteId]) })
                    }
                    .addOnFailureListener { onResult(emptyList()) }
            }
            .addOnFailureListener { onResult(emptyList()) }
    }

    /**
     * gets an entrants reservations that are coming up or happening now
     *
     * stays whose check out has passed are left out even though theyre still saved as active
     *
     * @param entrantId device id of the entrant
     * @param onResult gets the reservations sorted by check in or an empty list if it failed
     */
    fun getEntrantActiveReservations(entrantId: String, onResult: (List<EntrantReservation>) -> Unit) {
        getEntrantReservations(entrantId) { all ->
            val today = LocalDate.now()
            // skip any reservation saved with bad dates instead of crashing
            onResult(all.filter { runCatching { it.reservation.isActive(today) }.getOrDefault(false) }
                .sortedBy { it.reservation.checkIn })
        }
    }

    /**
     * gets an entrants reservations that are over
     *
     * nothing sets PAST yet so finished stays still saved as active count too
     *
     * @param entrantId device id of the entrant
     * @param onResult gets the reservations newest first or an empty list if it failed
     */
    fun getEntrantPastReservations(entrantId: String, onResult: (List<EntrantReservation>) -> Unit) {
        getEntrantReservations(entrantId) { all ->
            val today = LocalDate.now()
            // skip any reservation saved with bad dates instead of crashing
            onResult(all.filter { runCatching { it.reservation.isPast(today) }.getOrDefault(false) }
                .sortedByDescending { it.reservation.checkIn })
        }
    }

    /**
     * gets the booked dates of a campsite for its owner
     *
     * a date is booked when an active reservation covers it
     *
     * @param campId id of the campsite
     * @param onResult gets each stay sorted by check in or an empty list if it failed
     */
    fun getBookedDates(campId: String, onResult: (List<DateRange>) -> Unit) {
        reservationRef.whereEqualTo("campsiteId", campId).whereEqualTo("status", "ACTIVE").get()
            .addOnSuccessListener { documents ->
                onResult(documents.toObjects(Reservation::class.java).toStays())
            }
            .addOnFailureListener {
                onResult(emptyList())
            }
    }

    // see [27.a] in Citation.md
    /**
     * gets every campsites booked stays in one go so search can check them all (US 01.01.02)
     *
     * @param onResult gets the active stays for each campsite id, a campsite with none isnt in the map,
     * or an empty map if it failed
     */
    fun getAllBookedDates(onResult: (Map<String, List<DateRange>>) -> Unit) {
        reservationRef.whereEqualTo("status", "ACTIVE").get()
            .addOnSuccessListener { documents ->
                onResult(
                    documents.toObjects(Reservation::class.java)
                        .groupBy { it.campsiteId }
                        .mapValues { (_, reservations) -> reservations.toStays() }
                )
            }
            .addOnFailureListener {
                onResult(emptyMap())
            }
    }

    // DateRange holds strings now so dates like 2027-05-01 sort correctly as text
    // skip any reservation saved without dates instead of crashing
    /**
     * Converts reservation records into date ranges representing booked stays.
     *
     * @return the stay ranges represented by these reservations.
     */
    private fun List<Reservation>.toStays(): List<DateRange> =
        filter { it.checkIn.isNotBlank() && it.checkOut.isNotBlank() }
            .map { DateRange(it.checkIn, it.checkOut) }
            .sortedBy { it.start }

    // see [14.a] in Citation.md
    /**
     * gets the stays a lottery winner can still book at a campsite (US 01.04.01)
     *
     * the owners open period minus the past and every active reservation
     *
     * @param campsite the campsite to check
     * @param today nights before this arent shown so tests can pick one
     * @param onResult gets each free stretch as check in to latest check out sorted by date
     */
    fun getAvailableDates(campsite: Campsite, today: LocalDate = LocalDate.now(), onResult: (List<DateRange>) -> Unit) {
        getBookedDates(campsite.id) { booked ->
            onResult(campsite.availability.freeStays(booked, today))
        }
    }
    //endregion


    //region Notifications
    // [2]

    /**
     * Sends a notification to the user
     *
     * saves it in the notifications collection and adds its id to the users notifications list
     * if the user turned notifications off its still saved for the admin log (US 03.08.01)
     * but marked not delivered so the user never sees it
     *
     * @param content The notification message
     * @param userId The user to send the notification to
     * @param ownerId Device id of the owner sending the notification, or blank if system-sent
     * @param lotteryId Id of the lottery this notification is about, or blank if not about one
     * @param type what its about so admins can filter the log, LOTTERY_INVITE also gets accept and deny buttons
     * @param campsiteName the campsite its about, or blank if not about one
     * @param campsiteId the campsite a lottery invite is for, blank otherwise
     */
    // see [22.a] in Citation.md
    fun notifyUser( // [2.h]
        content: String,
        userId: String,
        ownerId: String = "",
        lotteryId: String = "",
        type: NotificationType = NotificationType.INFO,
        campsiteName: String = "",
        campsiteId: String = "",
    ) {
        // getUserObj is async so everything that needs the user has to happen inside the callback
        getUserObj(userId) { user ->
            // nobody to send it to so theres nothing to log either
            if (user == null) return@getUserObj

            val doc = notificationRef.document()
            val newNotification = Notification(
                id = doc.id,
                entrantId = userId,
                ownerId = ownerId,
                content = content,
                // format YYYY-MM-DDTHH:MM:SS, truncated so the seconds always show
                timestamp = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS)
                    .format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                lotteryId = lotteryId,
                type = type,
                // opting out holds back everything but invites, those need an answer so they always go through
                delivered = user.notificationsEnabled || type == NotificationType.LOTTERY_INVITE,
                campsiteName = campsiteName,
                campsiteId = campsiteId,
            )

            doc.set(newNotification).addOnSuccessListener {
                // arrayUnion adds just the id so we dont overwrite the whole user document
                // held back ones stay off the users list since they never got them
                if (newNotification.delivered) {
                    usersRef.document(userId).update("notifications", FieldValue.arrayUnion(doc.id))
                }
                notifyViews()
            }
        }
    }

    /**
     * gets all notifications received by this device ID from the notifications collection
     *
     * @param userId device id of the recipient, defaults to [currentDeviceId]
     * @param onResult gets the notifications oldest first or an empty list if it failed
     */
    fun getNotifications( // [2.h]
        userId: String = currentDeviceId,
        onResult: (List<Notification>) -> Unit,
    ) {
        notificationRef.whereEqualTo("entrantId", userId).get()
            .addOnSuccessListener { documents ->
                // ones held back because notifications were off are only for the admin log
                val notifications = documents.toObjects(Notification::class.java)
                    .filter { it.delivered }
                    .sortedBy { it.timestamp }
                onResult(notifications)
            }
            .addOnFailureListener {
                onResult(emptyList())
            }
    }

    /**
     * deletes one of the current users notifications, like an invite once its been answered
     *
     * also takes its id off the users notifications list
     *
     * @param notification the notification to delete
     * @param onResult true if it was deleted
     */
    fun deleteNotification(notification: Notification, onResult: (Boolean) -> Unit = {}) {
        if (notification.id.isBlank()) {
            onResult(false)
            return
        }
        notificationRef.document(notification.id).delete()
            .addOnSuccessListener {
                usersRef.document(notification.entrantId)
                    .update("notifications", FieldValue.arrayRemove(notification.id))
                notifyViews()
                onResult(true)
            }
            .addOnFailureListener { onResult(false) }
    }

    /**
     * gets all notifications sent by an owner
     *
     * @param ownerId device id of the owner, defaults to [currentDeviceId]
     * @param onResult gets the sent notifications newest first or an empty list if it failed
     */
    fun getSentNotifications( // [2.h]
        ownerId: String = currentDeviceId,
        onResult: (List<Notification>) -> Unit,
    ) {
        if (ownerId.isBlank()) {
            onResult(emptyList())
            return
        }
        notificationRef.whereEqualTo("ownerId", ownerId).get()
            .addOnSuccessListener { documents ->
                // only the ones that reached someone, held back ones are in the admin log
                val notifications = documents.toObjects(Notification::class.java)
                    .filter { it.delivered }
                    .sortedByDescending { it.timestamp }
                onResult(notifications)
            }
            .addOnFailureListener {
                onResult(emptyList())
            }
    }

    // see [22.a] in Citation.md
    /**
     * gets every notification the app has sent for the admin log (US 03.08.01)
     *
     * fills in the recipients name and the campsite or lottery each one was about
     * so the log can show and search them, held back ones are included too
     *
     * @param onResult gets the log newest first or an empty list if it failed
     */
    fun getNotificationLogs(onResult: (List<NotificationLog>) -> Unit) {
        val notifications = notificationRef.get()
        val users = usersRef.get()
        val lotteries = lotteryRef.get()
        Tasks.whenAllSuccess<QuerySnapshot>(notifications, users, lotteries)
            .addOnSuccessListener {
                val names = users.result.documents.associate { it.id to (it.getString("name") ?: "") }
                val lotteryNames = lotteries.result.documents.associate { it.id to (it.getString("name") ?: "") }
                val logs = notifications.result.toObjects(Notification::class.java).map {
                    NotificationLog(
                        notification = it,
                        // a deleted profile or one with no name still shows who it was
                        recipientName = names[it.entrantId]?.ifBlank { null } ?: it.entrantId,
                        about = it.campsiteName.ifBlank { lotteryNames[it.lotteryId] ?: "" },
                    )
                }
                onResult(logs.sortedByDescending { it.notification.timestamp })
            }
            .addOnFailureListener { onResult(emptyList()) }
    }

    /**
     * sends a notification from the current owner to all entrants currently waiting on a lottery waitlist
     *
     * verifies the lottery exists and is owned by [currentDeviceId] before notifying
     *
     * @param lotteryId id of the lottery
     * @param content the notification message (must not be blank)
     * @param onResult gets the number of waiting entrants notified or the failure
     */
    fun notifyWaitlistEntrants( // [2.h]
        lotteryId: String,
        content: String,
        onResult: (Result<Int>) -> Unit = {},
    ) {
        if (currentDeviceId.isBlank()) {
            onResult(Result.failure(IllegalStateException("No device id set")))
            return
        }
        if (lotteryId.isBlank()) {
            onResult(Result.failure(IllegalArgumentException("Invalid lottery ID")))
            return
        }
        val trimmedContent = content.trim()
        if (trimmedContent.isBlank()) {
            onResult(Result.failure(IllegalArgumentException("Notification content cannot be blank")))
            return
        }

        lotteryRef.document(lotteryId).get()
            .addOnSuccessListener { snapshot ->
                val lottery = snapshot.toObject(Lottery::class.java)
                if (!snapshot.exists() || lottery == null) {
                    onResult(Result.failure(Exception("Lottery not found")))
                    return@addOnSuccessListener
                }
                if (currentDeviceId !in lottery.ownerId) {
                    onResult(Result.failure(IllegalStateException("You do not own this lottery")))
                    return@addOnSuccessListener
                }

                val waitingEntrantIds = lottery.waitlist
                    .filter { it.status == EntryStatus.WAITING }
                    .map { it.deviceId }
                    .distinct()

                waitingEntrantIds.forEach { entrantId ->
                    notifyUser(
                        content = trimmedContent,
                        userId = entrantId,
                        ownerId = currentDeviceId,
                        lotteryId = lotteryId,
                        type = NotificationType.WAITLIST,
                    )
                }
                onResult(Result.success(waitingEntrantIds.size))
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }
    //endregion

    //region Messages

    // which conversation the Messages screen shows (US 01.14.01, 02.12.01)
    // a blank id means the list of conversations
    var messageReservationId: String = ""
    var messageTitle: String = ""

    // what the admin Message Logs screen opens already searched for, eg a users name from their profile details
    // the screen takes it once when it opens so opening the logs from the admin home starts blank again
    var messageLogsSearch: String = ""

    // see [33.a] in Citation.md
    // the campsite the Map screen opens on, eg from View on map on its details, blank for all of them
    // the screen takes it once when it opens so opening the map from the home screen shows everything
    var mapFocusCampsiteId: String = ""

    /**
     * picks the conversation the Messages screen shows, like settTempCampsite does for campsites
     *
     * @param reservationId the reservation the conversation is about, "" for the list of conversations
     * @param title what to show at the top, eg the campsite or entrant name
     */
    fun settMessageConversation(reservationId: String, title: String) {
        messageReservationId = reservationId
        messageTitle = title
        notifyViews()
    }


    // [1.h]
    /**
     * sends a message from the current entrant to the campsite owner for an active reservation
     *
     * @param reservation the reservation the entrant is messaging about
     * @param contents the message text (must not be blank)
     * @param onResult gets the saved message or the failure
     */
    fun sendMessageToOwner(
        reservation: Reservation,
        contents: String,
        onResult: (Result<Message>) -> Unit = {},
    ) {
        sendReservationMessage(
            reservation = reservation,
            contents = contents,
            expectedRole = Role.ENTRANT,
            onResult = onResult,
        )
    }

    /**
     * sends a message from the current campsite owner to the entrant for an active reservation
     *
     * @param reservation the reservation the owner is messaging about
     * @param contents the message text (must not be blank)
     * @param onResult gets the saved message or the failure
     */
    fun sendMessageToEntrant(
        reservation: Reservation,
        contents: String,
        onResult: (Result<Message>) -> Unit = {},
    ) {
        sendReservationMessage(
            reservation = reservation,
            contents = contents,
            expectedRole = Role.OWNER,
            onResult = onResult,
        )
    }

    /**
     * sends a message to the other party on an active reservation
     *
     * automatically routes entrant -> owner or owner -> entrant based on [currentDeviceId]
     *
     * @param reservation the reservation the message is about
     * @param contents the message text (must not be blank)
     * @param onResult gets the saved message or the failure
     */
    fun sendMessage(
        reservation: Reservation,
        contents: String,
        onResult: (Result<Message>) -> Unit = {},
    ) {
        sendReservationMessage(
            reservation = reservation,
            contents = contents,
            expectedRole = null,
            onResult = onResult,
        )
    }

    /**
     * shared helper that validates the reservation, checks that [currentDeviceId] is either the
     * entrant or the campsite owner, saves the message, and notifies the recipient
     *
     * @param expectedRole if set, enforces that [currentDeviceId] is acting in that role
     */
    private fun sendReservationMessage(
        reservation: Reservation,
        contents: String,
        expectedRole: Role?,
        onResult: (Result<Message>) -> Unit,
    ) {
        if (currentDeviceId.isBlank()) {
            onResult(Result.failure(IllegalStateException("No device id set")))
            return
        }
        if (reservation.id.isBlank()) {
            onResult(Result.failure(IllegalArgumentException("Invalid reservation ID")))
            return
        }
        val trimmedContents = contents.trim()
        if (trimmedContents.isBlank()) {
            onResult(Result.failure(IllegalArgumentException("Message cannot be blank")))
            return
        }

        reservationRef.document(reservation.id).get()
            .addOnSuccessListener { resDoc ->
                val savedReservation = resDoc.toObject(Reservation::class.java)
                if (savedReservation == null) {
                    onResult(Result.failure(Exception("Reservation not found")))
                    return@addOnSuccessListener
                }
                if (!runCatching { savedReservation.isActive() }.getOrDefault(false)) {
                    onResult(Result.failure(IllegalStateException("Can only message about an active reservation")))
                    return@addOnSuccessListener
                }

                campsiteRef.document(savedReservation.campsiteId).get()
                    .addOnSuccessListener { campDoc ->
                        val campsite = campDoc.toObject(Campsite::class.java)
                        if (campsite == null || campsite.ownerId.isBlank()) {
                            onResult(Result.failure(Exception("Campsite owner not found")))
                            return@addOnSuccessListener
                        }

                        val recipientId = when {
                            currentDeviceId == savedReservation.entrantId && expectedRole != Role.OWNER ->
                                campsite.ownerId
                            currentDeviceId == campsite.ownerId && expectedRole != Role.ENTRANT ->
                                savedReservation.entrantId
                            else -> {
                                onResult(Result.failure(IllegalStateException("You are not authorized to message on this reservation")))
                                return@addOnSuccessListener
                            }
                        }

                        if (recipientId.isBlank()) {
                            onResult(Result.failure(Exception("Recipient not found")))
                            return@addOnSuccessListener
                        }

                        val doc = messageRef.document()
                        val message = Message(
                            id = doc.id,
                            senderId = currentDeviceId,
                            recipientId = recipientId,
                            reservationId = savedReservation.id,
                            contents = trimmedContents,
                            timestamp = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS)
                                .format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                        )

                        doc.set(message)
                            .addOnSuccessListener {
                                notifyUser(
                                    "New message about ${campsite.name}: $trimmedContents",
                                    recipientId,
                                    type = NotificationType.MESSAGE,
                                    campsiteName = campsite.name,
                                )
                                notifyViews()
                                onResult(Result.success(message))
                            }
                            .addOnFailureListener { onResult(Result.failure(it)) }
                    }
                    .addOnFailureListener { onResult(Result.failure(it)) }
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    /**
     * gets all messages for a specific reservation, oldest first
     *
     * @param reservationId id of the reservation
     * @param onResult gets the messages or an empty list if it failed
     */
    fun getMessagesForReservation(
        reservationId: String,
        onResult: (List<Message>) -> Unit,
    ) {
        if (reservationId.isBlank()) {
            onResult(emptyList())
            return
        }
        messageRef.whereEqualTo("reservationId", reservationId).get()
            .addOnSuccessListener { documents ->
                val messages = documents.toObjects(Message::class.java)
                    .sortedBy { it.timestamp }
                onResult(messages)
            }
            .addOnFailureListener {
                onResult(emptyList())
            }
    }

    /**
     * gets all messages sent or received by a user, oldest first
     *
     * @param userId device id of the user, defaults to [currentDeviceId]
     * @param onResult gets the messages or an empty list if it failed
     */
    fun getMessages(
        userId: String = currentDeviceId,
        onResult: (List<Message>) -> Unit,
    ) {
        if (userId.isBlank()) {
            onResult(emptyList())
            return
        }
        val sentQuery = messageRef.whereEqualTo("senderId", userId).get()
        val receivedQuery = messageRef.whereEqualTo("recipientId", userId).get()

        Tasks.whenAllSuccess<QuerySnapshot>(sentQuery, receivedQuery)
            .addOnSuccessListener { snapshots ->
                val messages = snapshots
                    .flatMap { it.toObjects(Message::class.java) }
                    .distinctBy { it.id }
                    .sortedBy { it.timestamp }
                onResult(messages)
            }
            .addOnFailureListener {
                onResult(emptyList())
            }
    }

    /**
     * gets every message a campsite owner sent to an entrant who reserved their campsite,
     * for the admins message log (US 03.12.01)
     *
     * a message only keeps the reservation id, so this looks up the reservation and its
     * campsite to tell which messages came from the owner, and fills in everyones names.
     * messages whose reservation or campsite is gone are left out since theres no owner to check
     *
     * @param onResult gets the log newest first or an empty list if it failed
     */
    fun getMessageLogs(onResult: (List<MessageLog>) -> Unit) {
        val messages = messageRef.get()
        val users = usersRef.get()
        val reservations = reservationRef.get()
        val campsites = campsiteRef.get()
        Tasks.whenAllSuccess<QuerySnapshot>(messages, users, reservations, campsites)
            .addOnSuccessListener {
                val names = users.result.documents.associate { it.id to (it.getString("name") ?: "") }
                val campsiteOf = reservations.result.documents.associate { it.id to (it.getString("campsiteId") ?: "") }
                val campsiteDocs = campsites.result.documents.associateBy { it.id }
                // a deleted profile or one with no name still shows who it was
                /**
                 * Returns a resolved display name for an ID, falling back to the ID when no usable name is cached.
                 *
                 * @param id identifier whose display name is requested.
                 */
                fun nameOf(id: String) = names[id]?.ifBlank { null } ?: id

                val logs = messages.result.toObjects(Message::class.java).mapNotNull { message ->
                    val campsite = campsiteDocs[campsiteOf[message.reservationId]] ?: return@mapNotNull null
                    val ownerId = campsite.getString("ownerId") ?: return@mapNotNull null
                    // only owner to entrant, the entrants replies arent part of this log
                    if (message.senderId != ownerId) return@mapNotNull null
                    MessageLog(
                        message = message,
                        ownerName = nameOf(message.senderId),
                        entrantName = nameOf(message.recipientId),
                        campsiteName = campsite.getString("name") ?: "",
                    )
                }
                onResult(logs.sortedByDescending { it.message.timestamp })
            }
            .addOnFailureListener { onResult(emptyList()) }
    }
    //endregion


    //region Deleting data
    // these return a Task so deleteProfile can chain them, onSuccessTask stops the chain at the first failure

    // firestore batches hold at most 500 writes so big lists get split up
    // each write is added to whichever batch it lands in, so writes in different batches arent atomic together
    /**
     * Executes groups of Firestore batch writes, splitting them into batches of at most 500 operations.
     *
     * @param writes write operations to add to the batches.
     * @return task that completes when all batches finish.
     */
    fun commitWrites(writes: List<(WriteBatch) -> Unit>): Task<Void> =
        Tasks.whenAll(writes.chunked(500).map { chunk ->
            val batch = db.batch()
            chunk.forEach { write -> write(batch) }
            batch.commit()
        })

    /**
     * Deletes the supplied Firestore documents using batched writes.
     *
     * @param refs document references to delete.
     * @return task that completes when all delete batches finish.
     */
    fun deleteDocs(refs: List<DocumentReference>): Task<Void> =
        commitWrites(refs.map { ref -> { batch: WriteBatch -> batch.delete(ref) } })

    // deletes every document a query finds
    /**
     * Queries Firestore and deletes every document returned by that query.
     *
     * @param query query identifying the documents to delete.
     * @return task that completes when the matching documents are deleted.
     */
    fun deleteQuery(query: Query): Task<Void> =
        query.get()
            .onSuccessTask { snapshot -> deleteDocs(snapshot.documents.map { it.reference }) }

    /**
     * Adapts a Firestore task into a Boolean callback and notifies registered views
     * after a successful operation.
     *
     * @param onResult receives true on success or false on failure.
     */
    fun Task<Void>.reportTo(onResult: (Boolean) -> Unit) {
        addOnSuccessListener {
            onResult(true)
            notifyViews()
        }
        addOnFailureListener { onResult(false) }
    }
    // the functions with "delete" below were all modified [5.h], then further modified in [6.h]
    // the helpers below default to the current user, deleteProfile passes an id so an admin can delete anyone

    /**
     * Deletes notifications addressed to the specified user.
     *
     * @param deviceId recipient device ID; defaults to the current user.
     * @return task representing the deletion.
     */
    fun deleteMyNotifications(deviceId: String = currentDeviceId): Task<Void> =
        deleteQuery(notificationRef.whereEqualTo("entrantId", deviceId))

    // notifications the user sent as an owner belong to the people who got them so they stay,
    // the sender is blanked so a new account on this device doesnt see them in Sent Notifications
    /**
     * Keeps notifications sent by the specified user for their recipients but clears the sender ID.
     *
     * @param deviceId sender device ID; defaults to the current user.
     * @return task representing the updates.
     */
    fun clearSentNotifications(deviceId: String = currentDeviceId): Task<Void> =
        notificationRef.whereEqualTo("ownerId", deviceId).get().onSuccessTask { snapshot ->
            commitWrites(snapshot.documents.map { doc ->
                { batch: WriteBatch -> batch.update(doc.reference, "ownerId", "") }
            })
        }

    // takes the user off every waitlist they are on, whatever their entry status
    /**
     * Finds lotteries containing the specified entrant and removes that entrant from each waitlist.
     *
     * @param deviceId entrant device ID; defaults to the current user.
     * @return task representing all waitlist removals.
     */
    fun deleteMyWaitlistEntries(deviceId: String = currentDeviceId): Task<Void> =
        lotteryRef.whereArrayContains("entrantIds", deviceId).get().onSuccessTask { snapshot ->
            Tasks.whenAll(snapshot.documents.map { removeFromWaitlist(it.id, deviceId) })
        }

    // deleting a reservation also frees its dates since getBookedDates only looks at reservations
    /**
     * Deletes reservation documents belonging to the specified entrant.
     *
     * @param deviceId entrant device ID; defaults to the current user.
     * @return task representing the deletion.
     */
    fun deleteMyReservations(deviceId: String = currentDeviceId): Task<Void> =
        deleteQuery(reservationRef.whereEqualTo("entrantId", deviceId))

    /**
     * removes the current user from every waitlist they are on, even lotteries they already lost
     *
     * @param onResult true if they were removed, false if it failed
     */
    fun deleteWaitlistEntries(onResult: (Boolean) -> Unit = {}) {
        deleteMyWaitlistEntries().reportTo(onResult)
    }

    /**
     * deletes every reservation the current user made
     *
     * @param onResult true if they were deleted, false if it failed
     */
    fun deleteReservations(onResult: (Boolean) -> Unit = {}) {
        deleteMyReservations().reportTo(onResult)
    }

    // lotteries the user runs, their waitlists are inside them so they go too
    // a lottery with other owners is theirs too, so it stays and only loses this user and their campsites
    // people still waiting or picked in a deleted lottery are told it's gone. people who already reserved
    // are told by deleteOwnedCampsites when their reservation is rejected, so they arent told twice
    /**
     * Removes a user from lotteries they own, deleting solely owned lotteries and updating shared lotteries for the remaining owners.
     *
     * @param deviceId owner device ID; defaults to the current user.
     * @return task representing the lottery cleanup.
     */
    fun leaveOrDeleteOwnedLotteries(deviceId: String = currentDeviceId): Task<Void> {
        val myCampsites = campsiteRef.whereEqualTo("ownerId", deviceId).get()
        val myLotteries = lotteryRef.whereArrayContains("ownerId", deviceId).get()
        return Tasks.whenAllSuccess<QuerySnapshot>(myCampsites, myLotteries).onSuccessTask { snapshots ->
            val myCampsiteIds = snapshots[0].documents.map { it.id }
            val writes = mutableListOf<(WriteBatch) -> Unit>()
            val deleted = mutableListOf<DocumentSnapshot>()
            snapshots[1].documents.forEach { lotteryDoc ->
                @Suppress("UNCHECKED_CAST")
                val owners = lotteryDoc.get("ownerId") as? List<String> ?: emptyList()
                if (owners.any { it != deviceId }) {
                    writes += { it.update(lotteryDoc.reference, "ownerId", FieldValue.arrayRemove(deviceId)) }
                    if (myCampsiteIds.isNotEmpty()) {
                        writes += {
                            it.update(lotteryDoc.reference, "campsiteIds", FieldValue.arrayRemove(*myCampsiteIds.toTypedArray()))
                        }
                    }
                } else {
                    writes += { it.delete(lotteryDoc.reference) }
                    deleted += lotteryDoc
                }
            }
            commitWrites(writes).addOnSuccessListener { deleted.forEach { tellWaitlistLotteryIsGone(it) } }
        }
    }

    // a lottery whose waitlist cant be read still gets deleted, its entrants just arent told
    /**
     * Notifies users who are still waiting or selected when a lottery is being removed.
     *
     * @param lotteryDoc Firestore document for the lottery being removed.
     */
    private fun tellWaitlistLotteryIsGone(lotteryDoc: DocumentSnapshot) {
        val lottery = runCatching { lotteryDoc.toObject(Lottery::class.java) }.getOrNull() ?: return
        val name = lottery.name.ifBlank { "a lottery you joined" }
        lottery.waitlist
            .filter { it.status == EntryStatus.WAITING || it.status == EntryStatus.SELECTED }
            .map { it.deviceId }
            .filter { it.isNotBlank() }
            .distinct()
            .forEach {
                notifyUser(
                    "$name was removed because its owner deleted their profile",
                    it,
                    // no sender, the owner is being deleted (see deleteOwnedCampsites)
                    ownerId = "",
                    type = NotificationType.CANCELLATION,
                )
            }
    }

    // campsites the user owns
    // the cancellations are sent with no sender since the owner is being deleted, notifyUser saves them
    // in the background so they could land after clearSentNotifications and would keep the old id
    /**
     * Deletes all campsites owned by the specified user together with their dependent data.
     *
     * @param deviceId owner device ID; defaults to the current user.
     * @return task representing the campsite deletions.
     */
    fun deleteOwnedCampsites(deviceId: String = currentDeviceId): Task<Void> =
        campsiteRef.whereEqualTo("ownerId", deviceId).get().onSuccessTask { snapshot ->
            val campsites = snapshot.documents
            Tasks.whenAll(campsites.map { rejectActiveReservationsAt(it.id, it.getString("name") ?: "", ownerId = "") })
                .onSuccessTask { Tasks.whenAll(campsites.map { deleteQuery(availabilityRef(it.id)) }) }
                .onSuccessTask { Tasks.whenAll(campsites.map { deleteQuery(ratingsRef(it.id)) }) }
                .onSuccessTask {
                    Tasks.whenAll(campsites.mapNotNull { it.getString("imageUrl") }
                        .filter { it.isNotBlank() }
                        .map { deleteCampsiteImageFile(it) })
                }
                .onSuccessTask { deleteDocs(campsites.map { it.reference }) }
        }

    // ratings the user left on other peoples campsites, each one is saved under its campsite with the users id
    // getAllRatings reads every ratings collection the same way, filtering here avoids needing a firestore index
    /**
     * Deletes rating documents authored by the specified user across all campsite rating subcollections.
     *
     * @param deviceId rating author device ID; defaults to the current user.
     * @return task representing the deletion.
     */
    fun deleteMyRatings(deviceId: String = currentDeviceId): Task<Void> =
        db.collectionGroup("ratings").get().onSuccessTask { snapshot ->
            deleteDocs(snapshot.documents.filter { it.getString("userId") == deviceId }.map { it.reference })
        }

    // messages the user sent or got, so the other person loses that conversation too
    // and admin Message Logs no longer show them. the reservations they were about are left alone
    /**
     * Deletes messages where the specified user is either the sender or recipient.
     *
     * @param deviceId user device ID; defaults to the current user.
     * @return task representing both message queries and deletions.
     */
    fun deleteMyMessages(deviceId: String = currentDeviceId): Task<Void> =
        Tasks.whenAll(
            deleteQuery(messageRef.whereEqualTo("senderId", deviceId)),
            deleteQuery(messageRef.whereEqualTo("recipientId", deviceId)),
        )

    // other people booked these stays so reject them and tell them instead of just deleting
    // ownerId is who the notice comes from, blank when there is no sender to show
    /**
     * Rejects active reservations for a campsite and sends cancellation notifications to affected entrants.
     *
     * @param campsiteId ID of the campsite being removed.
     * @param campsiteName campsite name used in the notification.
     * @param ownerId sender device ID for the notification; an empty value represents an admin action.
     * @return task representing the reservation updates and notifications.
     */
    fun rejectActiveReservationsAt(
        campsiteId: String,
        campsiteName: String = "",
        ownerId: String = currentDeviceId,
    ): Task<Void> =
        reservationRef.whereEqualTo("campsiteId", campsiteId)
            .whereEqualTo("status", ReservationStatus.ACTIVE.name).get()
            .onSuccessTask { snapshot ->
                val rejected = commitWrites(snapshot.documents.map { doc ->
                    { batch: WriteBatch -> batch.update(doc.reference, "status", ReservationStatus.REJECTED.name) }
                })
                snapshot.documents.mapNotNull { it.getString("entrantId") }.distinct().forEach {
                    notifyUser(
                        "Your reservation was cancelled because the owner removed their campsite",
                        it,
                        ownerId,
                        type = NotificationType.CANCELLATION,
                        campsiteName = campsiteName,
                    )
                }
                rejected
            }

    // senderId is who the cancellation notices come from, an admin passes "" so they dont look like they came from the admin
    /**
     * Removes a campsite and its dependent data, including active reservations, lottery links, availability, ratings, and stored image.
     *
     * @param campsiteId ID of the campsite to remove.
     * @param senderId notification sender device ID; defaults to the current user, while an empty value can represent an admin.
     * @return task representing the cleanup and deletion.
     */
    fun deleteCampsiteData(campsiteId: String, senderId: String = currentDeviceId): Task<Void> =
        campsiteRef.document(campsiteId).get().onSuccessTask { doc ->
            val name = doc.getString("name") ?: ""
            val url = doc.getString("imageUrl")
            rejectActiveReservationsAt(campsiteId, name, senderId)                    // tell people with bookings
                .onSuccessTask { detachFromLotteries(campsiteId) }                    // lotteries and their waitlists
                .onSuccessTask { deleteQuery(availabilityRef(campsiteId)) }           // campsites/{id}/availability
                .onSuccessTask { deleteQuery(ratingsRef(campsiteId)) }                // campsites/{id}/ratings
                .onSuccessTask { if (url.isNullOrBlank()) Tasks.forResult<Void>(null) else deleteCampsiteImageFile(url) }
                .onSuccessTask { campsiteRef.document(campsiteId).delete() }
        }

    /**
     * Removes a campsite from every lottery that references it, deleting lotteries that have no other official campsites and notifying affected waitlist users.
     *
     * @param campsiteId ID of the campsite being detached.
     * @return task representing the lottery updates.
     */
    fun detachFromLotteries(campsiteId: String): Task<Void> =
        lotteryRef.whereArrayContains("campsiteIds", campsiteId).get().onSuccessTask { snapshot ->
            val batch = db.batch()
            val toTell = mutableSetOf<String>()
            snapshot.documents.forEach { doc ->
                val ids = (doc.get("campsiteIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                if (ids.all { it == campsiteId }) {
                    val lottery = runCatching { doc.toObject(Lottery::class.java) }.getOrNull()
                    lottery?.waitlist?.filter { it.status == EntryStatus.WAITING || it.status == EntryStatus.SELECTED }?.forEach { toTell.add(it.deviceId) }
                    batch.delete(doc.reference)
                } else {
                    batch.update(doc.reference, "campsiteIds", FieldValue.arrayRemove(campsiteId))
                }
            }
            // only tell people once the change is saved
            batch.commit().addOnSuccessListener {
                toTell.forEach {
                    notifyUser("A lottery you joined was cancelled because the campsite was removed", it)
                }
            }
        }

    //endregion

    //region rating & reviews

    // ratings live under their campsite: campsites/{campsiteId}/ratings/{userId}
    // the document id is the user's device id, so rating again replaces the old rating (one per user per campsite)
    /**
     * Returns the ratings subcollection reference for a campsite.
     *
     * @param campsiteId ID of the campsite.
     */
    private fun ratingsRef(campsiteId: String) = campsiteRef.document(campsiteId).collection("ratings")

    // Rating checks its own fields and has no empty constructor, so it is built by hand from the document
    // a bad document is skipped instead of crashing the app
    /**
     * Converts this Firestore rating document into a Rating object. Invalid or
     * missing documents are skipped instead of propagating a conversion error.
     *
     * @return the parsed rating, or null if the document cannot be read.
     */
    private fun DocumentSnapshot.toRating(): Rating? {
        if (!exists()) return null
        return try {
            Rating(
                userId = getString("userId") ?: "",
                campsiteId = getString("campsiteId") ?: "",
                title = getString("title") ?: "",
                review = getString("review") ?: "",
                score = (getLong("score") ?: 0L).toInt()
            )
        } catch (e: IllegalArgumentException) {
            Log.w("Model", "Skipping unreadable rating $id")
            null
        }
    }

    /**
     * Creates or replaces the current user’s rating for a campsite after validating the score and checking that the user is not the campsite owner.
     *
     * @param campId ID of the campsite being rated.
     * @param title short review title.
     * @param review written review text.
     * @param score integer rating from 1 through 5.
     * @param onResult receives success status and an optional error message.
     */
    fun createRating (campId: String, title: String, review: String, score: Int, onResult: (Boolean, String?) -> Unit) {
        if (currentDeviceId.isBlank()) {
            onResult(false, "Invalid User")
            return
        }

        if (campId.isBlank()) {
            onResult(false, "INvalid Campsite")
            return
        }

        if (score !in 1..5) {
            onResult(false, "Score must be from 1 to 5")
            return
        }

        val rating = try {
            Rating(currentDeviceId, campId, title.trim(), review.trim(), score)
        } catch (e: IllegalArgumentException) {
            onResult(false, e.message)
            return
        }

        val campRef = campsiteRef.document(campId)

        db.runTransaction { transaction ->
            val campsiteDoc = transaction.get(campRef)

            if (!campsiteDoc.exists()) {
                throw Exception("Campsite does not exist.")
            }

            val ownerId = campsiteDoc.getString("ownerId")

            if (ownerId == currentDeviceId) {
                throw Exception("You cannot rate your own campsite")
            }

            transaction.set(ratingsRef(campId).document(currentDeviceId),
                mapOf(
                    "userId" to rating.userId,
                    "campsiteId" to rating.campsiteId,
                    "title" to rating.title,
                    "review" to rating.review,
                    "score" to rating.score
                ))

            null
        }.addOnSuccessListener { onResult(true, null)
        }.addOnFailureListener { exception ->
            onResult(false, exception.message?: "Couldn't save your rating")
        }
    }

    /** the current user's own rating of a campsite, or null if they never rated it */
    fun getMyRating(campId: String, onResult: (Rating?) -> Unit) {
        if (currentDeviceId.isBlank() || campId.isBlank()) {
            onResult(null)
            return
        }
        ratingsRef(campId).document(currentDeviceId).get()
            .addOnSuccessListener { onResult(it.toRating()) }
            .addOnFailureListener { onResult(null) }
    }

    /**
     * Retrieves readable rating documents from all campsite ratings subcollections.
     *
     * @param onResult receives all readable ratings, or an empty list if retrieval fails.
     */
    fun getAllRatings(onResult: (List<Rating>) -> Unit) {
        db.collectionGroup("ratings").get()
            .addOnSuccessListener { snap -> onResult(snap.documents.mapNotNull { it.toRating() }) }
            .addOnFailureListener { onResult(emptyList()) }
    }

    /**
     * Deletes a rating after verifying that the requester has the admin role.
     *
     * @param campId ID of the campsite containing the rating.
     * @param userId device ID of the user who authored the rating.
     * @param onResult receives success status and an optional error message.
     */
    fun deleteRating(campId: String, userId: String, onResult: (Boolean, String?) -> Unit) {
        if (campId.isBlank() || userId.isBlank()) {
            onResult(false, "Invalid Rating")
            return
        }

        getUserObj { user ->
            if (user?.hasRole(Role.ADMIN) != true) {
                onResult(false, "Only Admins can delete ratings")
                return@getUserObj
            }
            ratingsRef(campId).document(userId).delete()
                .addOnSuccessListener { onResult(true, null) }
                .addOnFailureListener { onResult(false, "Couldn't delete the rating") }
        }
    }

    //See [20] in nat_citation.md
    /**
     * Fetches display names for a set of document IDs from the supplied Firestore collection.
     *
     * @param collection collection containing the documents.
     * @param ids document IDs whose names should be fetched.
     * @param onResult receives a map from each ID to its resolved name.
     */
    private fun fetchNames(collection: CollectionReference, ids: Set<String>, onResult: (Map<String, String>) -> Unit) {
        if (ids.isEmpty()) {
            onResult(emptyMap())
            return
        }

        val names = mutableMapOf<String, String>()
        var remaining = ids.size
        ids.forEach { id ->
            collection.document(id).get()
                .addOnSuccessListener { d -> d.getString("name")?.let { names[id] = it } }
                .addOnCompleteListener {
                    remaining--
                    if (remaining == 0) onResult(names)
                }
        }
    }

    //See [20] in nat_citation.md
    /**
     * Fetches display names for the requested campsite IDs.
     *
     * @param ids campsite document IDs.
     * @param onResult receives a map from campsite ID to campsite name.
     */
    fun getCampsiteNames(ids: Set<String>, onResult: (Map<String, String>) -> Unit) {
        fetchNames(campsiteRef, ids, onResult)
    }

    //See [20] in nat_citation.md
    /**
     * Fetches display names for the requested user IDs.
     *
     * @param ids user document IDs.
     * @param onResult receives a map from user ID to user name.
     */
    fun getUserNames(ids: Set<String>, onResult: (Map<String, String>) -> Unit) {
        fetchNames(usersRef, ids, onResult)
    }

    //See [20] in nat_citation.md
    /**
     * Loads each campsite’s rating subcollection, populates its in-memory ratings, then returns the campsites.
     *
     * @param campsites campsites whose ratings should be loaded.
     * @param onResult receives the campsites after rating data has been attached.
     */
    private fun withRatings(campsites: List<Campsite>, onResult: (List<Campsite>) -> Unit) {
        val saved = campsites.filter { it.id.isNotBlank() }
        if (saved.isEmpty()) {
            onResult(campsites)
            return
        }
        var remaining = saved.size
        saved.forEach { campsite ->
            ratingsRef(campsite.id).get()
                .addOnSuccessListener { snap ->
                    snap.documents.mapNotNull { it.toRating() }.forEach { rating ->
                        try {
                            campsite.rate(rating)
                        } catch (e: IllegalArgumentException) {

                        }
                    }
                }
                .addOnCompleteListener {
                    remaining--
                    if (remaining == 0) onResult(campsites)
                }
        }
    }

    //endregion

    //region admin

    /**
     * Runs an action only after confirming that the current user has the admin role.
     *
     * @param onResult receives false and an error message if the current user is not an admin.
     * @param action operation to run after admin authorization succeeds.
     */
    private fun asAdmin(onResult: (Boolean, String?) -> Unit, action: () -> Unit) {
        getUserObj { user ->
            if (user?.hasRole(Role.ADMIN) != true) {
                onResult(false, "Only admins can do that")
            } else {
                action()
            }
        }
    }

    /**
     * Deletes a campsite and its dependent data after confirming that the current user is an administrator.
     *
     * @param campId ID of the campsite to delete.
     * @param onResult receives success status and an optional error message.
     */
    fun adminDeleteCampsite(campId: String, onResult: (Boolean, String?) -> Unit) {
        if (campId.isBlank()) {
            onResult(false, "Invalid campsite ID.")
            return
        }
        asAdmin(onResult) {
            deleteCampsiteData(campId, senderId = "")
                .addOnSuccessListener {
                    notifyViews()
                    onResult(true, null)
                }
                .addOnFailureListener { exception ->
                    onResult(false, exception.message?: "Failed to remove the campsite.")
                }
        }
    }

    //endregion
}
