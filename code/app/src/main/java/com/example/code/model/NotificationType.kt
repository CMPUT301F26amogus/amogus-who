package com.example.code.model

/**
 * the kinds of notifications, so the notifications screen knows what to show for each one
 *
 * INFO is just a message to read
 * LOTTERY_INVITE is another owner asking you to add your campsite to their lottery, it has accept and deny buttons
 */
enum class NotificationType {
    INFO,
    LOTTERY_INVITE,
}
