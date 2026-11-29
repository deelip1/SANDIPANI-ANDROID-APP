package com.example.data.model

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Firestore-backed app version release record stored in `app_releases/current`.
 * Allows the Principal/Admin to publish new version metadata & official Play Store / HTTPS
 * distribution links so every user on an older app version receives a real-time in-app
 * update notification with a one-tap update action (100% Google Play Policy compliant —
 * zero Dynamic Code Loading or sideloaded APK execution).
 */
@Keep
@IgnoreExtraProperties
data class AppReleaseInfo(
    @DocumentId val id: String = "current",
    val ownerId: String = "",
    val latestVersionCode: Int = 1,
    val latestVersionName: String = "1.0",
    val minSupportedVersionCode: Int = 1,
    val releaseTitle: String = "",
    val releaseNotes: String = "",
    val updateUrl: String = "",
    val forceUpdate: Boolean = false,
    val publishedAtMillis: Long = 0L,
    val publishedByUid: String = "",
    val publishedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isUpdateAvailable(currentVersionCode: Int): Boolean =
        latestVersionCode > currentVersionCode

    fun isForceUpdateRequired(currentVersionCode: Int): Boolean =
        isUpdateAvailable(currentVersionCode) &&
            (forceUpdate || currentVersionCode < minSupportedVersionCode)

    companion object {
        const val COLLECTION = "app_releases"
        const val CURRENT_DOC_ID = "current"

        /**
         * Validates that an update URL uses strictly safe, Play-Policy-compliant schemes
         * (`https://` or `market://`) and rejects unsafe schemes (`http://`, `file://`, `javascript:`).
         */
        fun isValidSafeUpdateUrl(rawUrl: String): Boolean {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) return true
            if (trimmed.length > 500) return false
            return trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("market://", ignoreCase = true)
        }

        fun buildPlayStoreMarketUri(packageName: String): String =
            "market://details?id=${packageName.trim()}"

        fun buildPlayStoreWebUrl(packageName: String): String =
            "https://play.google.com/store/apps/details?id=${packageName.trim()}"
    }
}

object AppUpdateLauncher {

    /**
     * One-tap Play-Policy-compliant update launcher:
     * 1. If the Principal/Admin configured a verified `https://` or `market://` URL, opens it directly.
     * 2. Otherwise tries the Google Play Store app (`market://details?id=<package>`), falling back
     *    to the official Play Store web listing (`https://play.google.com/store/apps/details?id=...`).
     */
    fun openOneTapUpdate(context: Context, release: AppReleaseInfo): Result<String> = runCatching {
        val customUrl = release.updateUrl.trim()
        val pkg = context.packageName
        val candidateUrls = buildList {
            if (customUrl.isNotBlank() && AppReleaseInfo.isValidSafeUpdateUrl(customUrl)) {
                add(customUrl)
            }
            add(AppReleaseInfo.buildPlayStoreMarketUri(pkg))
            add(AppReleaseInfo.buildPlayStoreWebUrl(pkg))
        }

        var lastError: Throwable? = null
        for (url in candidateUrls) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val started = runCatching {
                context.startActivity(intent)
                true
            }.onFailure { lastError = it }.getOrDefault(false)
            if (started) {
                return@runCatching url
            }
        }
        throw IllegalStateException(
            lastError?.localizedMessage ?: "अपडेट लिंक खोलने के लिए ब्राउज़र या Play Store नहीं मिला।"
        )
    }
}
