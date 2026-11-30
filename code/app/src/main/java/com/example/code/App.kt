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
 * The names of every screen in the app.
 * Use these with navController.navigate(...) instead of typing the string by hand.
 */
object Routes {
    const val REGISTRATION = "registration"
    const val REVIEWS = "reviews"

    // home screens, one per role
    const val ENTRANT_HOME = "entrant_home"
    const val OWNER_HOME = "owner_home"
    const val ADMIN_HOME = "admin_home"

    // shared screens
    const val PROFILE = "profile"
    const val NOTIFICATIONS = "notifications"
    const val MESSAGES = "messages"
    const val CAMPSITE_DETAILS = "campsite_details"
    const val MAP = "map"

    // entrant screens
    const val RESERVATIONS = "reservations"
    const val LOTTERIES = "lotteries"
    const val SEARCH = "search"
    const val SEARCH_RESULTS = "search_results"
    const val RESERVE_CAMPSITE = "reserve_campsite"
    const val SCAN_QR = "scan_qr"

    // owner screens
    const val OWNER_CAMPSITES = "owner_campsites"
    const val OWNER_RESERVATIONS = "owner_reservations"
    const val OWNER_LOTTERIES = "owner_lotteries"
    const val LOTTERY_WAITLIST = "lottery_waitlist" // [5]
    const val OWNER_SENT_NOTIFICATIONS = "owner_sent_notifications"
    const val ADD_EDIT_CAMPSITE = "add_edit_campsite"

    const val ADD_EDIT_LOTTERY = "add_edit_lottery"
    const val OWNER_QR = "owner_qr"

    // admin screens
    const val NOTIFICATION_LOGS = "notification_logs"
    const val MESSAGE_LOGS = "message_logs" // US 03.12.01
    const val IMAGES = "images" // see [26] in Citation.md
    const val ADMIN_RATINGS = "admin_ratings"
    const val ADMIN_CAMPSITES = "admin_campsites"
    const val ADMIN_PROFILES = "admin_profiles" // see [29] in Citation.md

}

/**
 * Picks the first screen to show for [user].
 * No user means they haven't registered yet. Otherwise admin wins over owner, and owner over entrant.
 */
fun startRouteFor(user: User?): String = when {
    user == null -> Routes.REGISTRATION
    user.hasRole(Role.ADMIN) -> Routes.ADMIN_HOME
    user.hasRole(Role.OWNER) -> Routes.OWNER_HOME
    else -> Routes.ENTRANT_HOME
}

/**
 * Goes back to the home screen at the bottom of the back stack, clearing everything above it.
 */
fun NavController.goHome() {
    while (previousBackStackEntry != null) {
        popBackStack()
    }
}

/**
 * Sets up navigation between all the views in the app.
 * Waits for [model] to load the current user, then starts on the screen for their role.
 *
 * @param id this device's id, the same one given to [model]
 * @param model the app's model, already set up with [id]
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

    // make each view once so the model and the nav graph share the same object
    val registrationView = remember { RegistrationView(model) }
    val entrantHomeView = remember { EntrantHomeView() }
    val ownerHomeView = remember { CampsiteOwnerHomeView() }
    val adminHomeView = remember { AdminHomeView() }
    val profileView = remember { ProfileSettingsView(model) }
    val notificationsView = remember { NotificationsView(model) }
    val messagesView = remember { MessagesView(model) }
    val campsiteDetailsView = remember { CampsiteDetailsView(model) }
    val mapView = remember { MapView() }
    val reservationsView = remember { ReservationsView(model) }
    val reserveCampsiteView = remember { ReserveCampsite(model) }
    val lotteriesView = remember { LotteriesView(model) }
    val searchView = remember { SearchView(model) }
    val searchResultsView = remember { SearchResultsView(model) }
    val ownerCampsitesView = remember { OwnerCampsiteListView(model) }
    val ownerReservationsView = remember { OwnerReservationsView(model) }
    val ownerLotteriesView = remember { OwnerLotteriesView(model) }
    val lotteryWaitlistView = remember { LotteryWaitlistView() } // [5]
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
    val adminProfilesView = remember { AdminBrowseProfilesView(model) } // see [29] in Citation.md

    LaunchedEffect(Unit) {
        model.getUserObj { user -> startDestination = startRouteFor(user) }
    }

    // still waiting on the database
    val start = startDestination
    if (start == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    // register each view with the model and its route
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

        // the log loads itself when it opens so it doesnt need model updates (US 03.08.01)
        composable(Routes.NOTIFICATION_LOGS) { notificationLogsView.ShowScreen(navController) }
        composable(Routes.MESSAGE_LOGS) { messageLogsView.ShowScreen(navController) }

        // the images screen also loads itself when it opens and after removing one (US 03.06.01 03.03.01)
        composable(Routes.IMAGES) { imagesView.ShowScreen(navController) }

        model.addView(reviews)
        composable(Routes.REVIEWS) {reviews.ShowScreen(navController)}

        composable(Routes.ADMIN_RATINGS) { adminRatingsView.ShowScreen(navController) }

        composable(Routes.ADMIN_CAMPSITES) { adminCampsiteView.ShowScreen(navController) }

        // loads itself when it opens and after deleting someone (US 03.05.01 03.02.01 03.07.01)
        composable(Routes.ADMIN_PROFILES) { adminProfilesView.ShowScreen(navController) } // see [29] in Citation.md
    }

    // the views are registered above, so give them their data once now.
    // otherwise update() only runs after something changes and screens start out empty
    LaunchedEffect(start) {                                                        // nat[8]
        model.loadViews()
    }                                                                                     // nat[8]
    LaunchedEffect(currentRoute, localDate, refreshOnResume) {       // nat[8]
        if (currentRoute != null) model.refreshLotteryStatuses()                          // nat[8]
    }
}
