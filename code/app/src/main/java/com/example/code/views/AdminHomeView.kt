package com.example.code.views

import com.example.code.Routes
import androidx.navigation.compose.rememberNavController
import Option
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.tooling.preview.Preview

class AdminHomeView : HomeView() {
    override val bgColor = secondaryGreenColor
    override val headerColor = adminHeaderBackgroundColor
    override val headerTextColor = adminHeaderTextColor
    override val footerColor = adminFooterBackgroundColor
    override val footerTextColor = adminFooterTextColor
    override val footerButtonColor = adminFooterButtonColor
    override val options = mutableStateListOf(
        Option("Browse Profiles", Routes.ADMIN_PROFILES), // see [29] in Citation.md
        Option("Browse Campsites", Routes.ADMIN_CAMPSITES),
        Option("Browse Images", Routes.IMAGES), // see [26] in Citation.md
        Option("Browse Ratings", Routes.ADMIN_RATINGS),
        Option("Notification Logs", Routes.NOTIFICATION_LOGS), // see [22] in Citation.md
        Option("Message Logs", Routes.MESSAGE_LOGS), // US 03.12.01
        Option("View as Camper", Routes.ENTRANT_HOME),
        Option("View as Owner", Routes.OWNER_HOME),
    )
}

@Preview(showBackground = true)
@Composable
fun AdminHomeViewPreview() {
    val homeView = AdminHomeView()
    homeView.ShowScreen(rememberNavController())
}