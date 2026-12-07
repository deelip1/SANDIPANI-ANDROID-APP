package com.example.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Handles explicit "Dismiss / खारिज करें" taps or swipe-dismissal on the Birthday notification
 * so the alert stays dismissed for the rest of today.
 */
class BirthdayNotificationDismissReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == BirthdayHelper.ACTION_DISMISS_BIRTHDAY_NOTIFICATION) {
            BirthdayHelper.dismissBirthdayBannerForToday(context.applicationContext)
        }
    }
}
