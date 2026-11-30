package com.example.code

import Model
import androidx.compose.runtime.DisposableEffect                                          // nat[8]
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle                                                       // nat[8]
import androidx.lifecycle.LifecycleEventObserver                                          // nat[8]
import androidx.lifecycle.compose.LocalLifecycleOwner                                     // nat[8]
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState                           // nat[8]
import androidx.navigation.compose.rememberNavController
import com.example.code.model.Role
import com.example.code.model.User
import com.example.code.views.AddEditCampsite
import com.example.code.views.AddEditLottery
import com.example.code.views.AdminBrowseProfilesView
import com.example.code.views.AdminCampsiteView
import com.example.code.views.AdminHomeView
import com.example.code.views.ImagesView
import com.example.code.views.AdminRatingsView
import com.example.code.views.CampsiteDetailsView
import com.example.code.views.CampsiteOwnerHomeView
import com.example.code.views.EntrantHomeView
import com.example.code.views.LotteriesView
import com.example.code.views.LotteryWaitlistView                                         // nat[5]
import com.example.code.views.MapView
import com.example.code.views.NotificationsView
import com.example.code.views.NotificationLogsView
import com.example.code.views.MessageLogsView
import com.example.code.views.MessagesView
import com.example.code.views.OwnerCampsiteListView
import com.example.code.views.OwnerLotteriesView
import com.example.code.views.OwnerSentNotificationsView
import com.example.code.views.OwnerReservationsView
import com.example.code.views.ProfileSettingsView
import com.example.code.views.RegistrationView
import com.example.code.views.ReservationsView
import com.example.code.views.ReserveCampsite
import com.example.code.views.SearchResultsView
import com.example.code.views.SearchView
import com.example.code.views.OwnerQRView
import com.example.code.views.ReviewsView
import com.example.code.views.ScanQRView
import java.time.Duration                                                                 // nat[8]
import java.time.Instant                                                                  // nat[8]
import java.time.LocalDate                                                                // nat[8]
import java.time.ZoneId                                                                   // nat[8]
import kotlinx.coroutines.delay                                                           // nat[8]

/**
 * Contains the navigation route identifiers used throughout the application.
 *
 * Each constant represents a screen in the app. These constants are used
 * with [NavController.navigate] and the navigation graph to ensure that
 * screens are referenced consistently.
 *
 * Routes are organized into registration, shared, entrant, owner, and
 * administrator screens.
 */
object Routes {
    const val REGISTRATION = "registration"
    const val REVIEWS = "reviews"

    // Home screens, one per role.
    const val ENTRANT_HOME = "entrant_home"
    const val OWNER_HOME = "owner_home"
    const val ADMIN_HOME = "admin_home"

    // Shared screens.
    const val PROFILE = "profile"
    const val NOTIFICATIONS = "notifications"
    const val MESSAGES = "messages"
    const val CAMPSITE_DETAILS = "campsite_details"
    const val MAP = "map"

    // Entrant screens.
    const val RESERVATIONS = "reservations"
    const val LOTTERIES = "lotteries"
    const val SEARCH = "search"
    const val SEARCH_RESULTS = "search_results"
    const val RESERVE_CAMPSITE = "reserve_campsite"
    const val SCAN_QR = "scan_qr"

    // Owner screens.
    const val OWNER_CAMPSITES = "owner_campsites"
    const val OWNER_RESERVATIONS = "owner_reservations"
    const val OWNER_LOTTERIES = "owner_lotteries"
    const val LOTTERY_WAITLIST = "lottery_waitlist" // nat[5]
    const val OWNER_SENT_NOTIFICATIONS = "owner_sent_notifications"
    const val ADD_EDIT_CAMPSITE = "add_edit_campsite"
    const val ADD_EDIT_LOTTERY = "add_edit_lottery"
    const val OWNER_QR = "owner_qr"

    // Administrator screens.
    const val NOTIFICATION_LOGS = "notification_logs"
    const val MESSAGE_LOGS = "message_logs" // US 03.12.01
    const val IMAGES = "images" // see [26.a] in Citation.md
    const val ADMIN_RATINGS = "admin_ratings"
    const val ADMIN_CAMPSITES = "admin_campsites"

    const val BROWSE_PROFILES = "browse_profiles"

}

/**
 * Determines which screen should be displayed when the application starts.
 *
 * Users without an account are directed to registration. Registered users
 * are directed to their home screen based on their role. If a user has
 * multiple roles, administrator access takes priority over owner access,
 * and owner access takes priority over entrant access.
 *
 * @param user The currently logged-in user, or null if no user is registered.
 * @return The route identifier for the appropriate starting screen.
 */
fun startRouteFor(user: User?): String = when {
    user == null -> Routes.REGISTRATION
    user.hasRole(Role.ADMIN) -> Routes.ADMIN_HOME
    user.hasRole(Role.OWNER) -> Routes.OWNER_HOME
    else -> Routes.ENTRANT_HOME
}

/**
 * Navigates back to the home screen by removing entries from the
 * navigation back stack until no previous entries remain.
 *
 * This ensures that pressing the back button after returning home
 * does not navigate through the screens that were previously visited.
 */
fun NavController.goHome() {
    while (previousBackStackEntry != null) {
        popBackStack()
    }
}

/**
 * Sets up and manages the application's navigation system.
 *
 * Creates a navigation controller, initializes the application's views,
 * retrieves the current user, and determines the appropriate starting
 * destination based on the user's role.
 *
 * While the user is being retrieved, a loading indicator is displayed.
 * Once the starting destination is available, the navigation graph is
 * created and each screen is associated with its corresponding route.
 *
 * The function also:
 * - Registers views with the [Model] so they can receive model updates.
 * - Loads registered views when the navigation graph is ready.
 * - Starts and stops the lottery status listener according to the
 *   composable's lifecycle.
 * - Refreshes lottery statuses when the current route, local date,
 *   or application resume state changes.
 * - Updates the local date when the application resumes and at midnight.
 *
 * @param id The unique identifier for the current device, matching the
 * identifier used to initialize the model.
 * @param model The application's model, responsible for retrieving user
 * information, managing data, and notifying registered views of updates.
 */
@Composable
fun App(id: String, model: Model) {
    val navController = rememberNavController()
    val currentRoute = navController.currentBackStackEntryAsState()                       // nat[8]
        .value?.destination?.route                                                        // nat[8]
    val lifecycleOwner = LocalLifecycleOwner.current                                      // nat[8]
    var localDate by remember { mutableStateOf(LocalDate.now()) }                 // nat[8]
    var refreshOnResume by remember { mutableIntStateOf(0) }                      // nat[8]
    var startDestination by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner) {                                             // nat[8]
        val observer = LifecycleEventObserver { _, event ->                               // nat[8]
            if (event == Lifecycle.Event.ON_RESUME) {                                     // nat[8]
                localDate = LocalDate.now()                                               // nat[8]
                refreshOnResume++                                                         // nat[8]
            }                                                                             // nat[8]
        }                                                                                 // nat[8]
        lifecycleOwner.lifecycle.addObserver(observer)                                    // nat[8]
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }                   // nat[8]
    }                                                                                     // nat[8]

    DisposableEffect(model) {             // nat[9]
        model.startLotteryStatusListener() // nat[9]
        onDispose { model.stopLotteryStatusListener() } // nat[9]
    }                                     // nat[9]

    LaunchedEffect(Unit) {                                                         // nat[8]
        while (true) {                                                                    // nat[8]
            localDate = LocalDate.now()                                                   // nat[8]
            val nextMidnight = LocalDate.now().plusDays(1)                    // nat[8]
                .atStartOfDay(ZoneId.systemDefault()).toInstant()                         // nat[8]
            val millisUntilMidnight = Duration.between(                                   // nat[8]
                Instant.now(),                                                            // nat[8]
                nextMidnight,                                                             // nat[8]
            ).toMillis()                                                                  // nat[8]
            delay(millisUntilMidnight.coerceAtLeast(1L))         // nat[8]
        }                                                                                 // nat[8]
    }                                                                                     // nat[8]

    // Create each view once so the model and navigation graph share
    // the same view instance.
    val registrationView = remember { RegistrationView(model) }
    val entrantHomeView = remember { EntrantHomeView() }
    val ownerHomeView = remember { CampsiteOwnerHomeView() }
    val adminHomeView = remember { AdminHomeView() }
    val profileView = remember { ProfileSettingsView(model) }
    val notificationsView = remember { NotificationsView(model) }
    val messagesView = remember { MessagesView(model) }
    val campsiteDetailsView = remember { CampsiteDetailsView(model) }
    val mapView = remember { MapView(model) } // see [33.a] in Citation.md
    val reservationsView = remember { ReservationsView(model) }
    val reserveCampsiteView = remember { ReserveCampsite(model) }
    val lotteriesView = remember { LotteriesView(model) }
    val searchView = remember { SearchView(model) }
    val searchResultsView = remember { SearchResultsView(model) }
    val ownerCampsitesView = remember { OwnerCampsiteListView(model) }
    val ownerReservationsView = remember { OwnerReservationsView(model) }
    val ownerLotteriesView = remember { OwnerLotteriesView(model) }
    val lotteryWaitlistView = remember { LotteryWaitlistView() } // nat[5]
    val ownerSentNotificationsView = remember { OwnerSentNotificationsView(model) }
    val addEditCampsiteView = remember { AddEditCampsite(model) }
    val addEditLotteryView = remember { AddEditLottery(model) }
    val scanQRView = remember { ScanQRView(model) }
    val ownerQRView = remember { OwnerQRView(model) }
    val notificationLogsView = remember { NotificationLogsView(model) }
    val messageLogsView = remember { MessageLogsView(model) }
    val imagesView = remember { ImagesView(model) }
    val reviews = remember { ReviewsView(model) }
    val adminRatingsView = remember { AdminRatingsView(model) }
    val adminCampsiteView = remember { AdminCampsiteView(model) }
    val adminBrowseProfilesView = remember { AdminBrowseProfilesView(model) } // see [29.a] in Citation.md

    // Retrieve the current user and determine the initial route.
    LaunchedEffect(Unit) {
        model.getUserObj { user ->
            startDestination = startRouteFor(user)
        }
    }

    // Display a loading indicator while the starting route is being determined.
    val start = startDestination
    if (start == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    // Register each view with the model and associate it with its route.
    NavHost(navController = navController, startDestination = start) {
        model.addView(registrationView)
        composable(Routes.REGISTRATION) { registrationView.ShowScreen(navController) }

        model.addView(entrantHomeView)
        composable(Routes.ENTRANT_HOME) { entrantHomeView.ShowScreen(navController) }

        model.addView(ownerHomeView)
        composable(Routes.OWNER_HOME) { ownerHomeView.ShowScreen(navController) }

        model.addView(adminHomeView)
        composable(Routes.ADMIN_HOME) { adminHomeView.ShowScreen(navController) }

        model.addView(profileView)
        composable(Routes.PROFILE) { profileView.ShowScreen(navController) }

        model.addView(notificationsView)
        composable(Routes.NOTIFICATIONS) { notificationsView.ShowScreen(navController) }

        model.addView(messagesView)
        composable(Routes.MESSAGES) { messagesView.ShowScreen(navController) }

        model.addView(campsiteDetailsView)
        composable(Routes.CAMPSITE_DETAILS) { campsiteDetailsView.ShowScreen(navController) }

        model.addView(mapView)
        // loads its campsites itself when it opens (US 02.01.02)
        composable(Routes.MAP) { mapView.ShowScreen(navController) }

        model.addView(reservationsView)
        composable(Routes.RESERVATIONS) { reservationsView.ShowScreen(navController) }

        model.addView(reserveCampsiteView)
        composable(Routes.RESERVE_CAMPSITE) { reserveCampsiteView.ShowScreen(navController) }

        model.addView(lotteriesView)
        composable(Routes.LOTTERIES) { lotteriesView.ShowScreen(navController) }

        model.addView(searchView)
        composable(Routes.SEARCH) { searchView.ShowScreen(navController) }

        model.addView(searchResultsView)
        composable(Routes.SEARCH_RESULTS) { searchResultsView.ShowScreen(navController) }

        model.addView(ownerCampsitesView)
        composable(Routes.OWNER_CAMPSITES) { ownerCampsitesView.ShowScreen(navController) }

        model.addView(ownerReservationsView)
        composable(Routes.OWNER_RESERVATIONS) { ownerReservationsView.ShowScreen(navController) }

        model.addView(ownerLotteriesView)
        composable(Routes.OWNER_LOTTERIES) { ownerLotteriesView.ShowScreen(navController) }

        model.addView(lotteryWaitlistView)                                                // nat[5]
        composable(Routes.LOTTERY_WAITLIST) { lotteryWaitlistView.ShowScreen(navController) } // nat[5]

        model.addView(ownerSentNotificationsView)
        composable(Routes.OWNER_SENT_NOTIFICATIONS) { ownerSentNotificationsView.ShowScreen(navController) }

        model.addView(addEditCampsiteView)
        composable(Routes.ADD_EDIT_CAMPSITE) { addEditCampsiteView.ShowScreen(navController) }

        model.addView(addEditLotteryView)
        composable(Routes.ADD_EDIT_LOTTERY) { addEditLotteryView.ShowScreen(navController) }

        composable(Routes.SCAN_QR) { scanQRView.ShowScreen(navController) }

        composable(Routes.OWNER_QR) { ownerQRView.ShowScreen(navController) }

        // These screens load their own data when opened.
        composable(Routes.NOTIFICATION_LOGS) { notificationLogsView.ShowScreen(navController) }
        composable(Routes.MESSAGE_LOGS) { messageLogsView.ShowScreen(navController) }

        // The images screen loads its own data when opened and after an image is removed.
        composable(Routes.IMAGES) { imagesView.ShowScreen(navController) }

        model.addView(reviews)
        composable(Routes.REVIEWS) { reviews.ShowScreen(navController) }

        composable(Routes.ADMIN_RATINGS) { adminRatingsView.ShowScreen(navController) }

        composable(Routes.ADMIN_CAMPSITES) { adminCampsiteView.ShowScreen(navController) }

        // loads itself when it opens and after deleting someone (US 03.05.01 03.02.01 03.07.01)
        composable(Routes.BROWSE_PROFILES) { adminBrowseProfilesView.ShowScreen(navController) } // see [29.a] in Citation.md
    }

    // The views have been registered, so load their initial data.
    LaunchedEffect(start) {
        model.loadViews()
    }                                                                                     // nat[8]
    LaunchedEffect(currentRoute, localDate, refreshOnResume) {       // nat[8]
        if (currentRoute != null) model.refreshLotteryStatuses()                          // nat[8]
    }
}
