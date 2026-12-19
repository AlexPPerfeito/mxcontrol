package com.yamahamx.editor.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.util.Log
import java.util.concurrent.TimeUnit

object ReviewPromptManager {
    private const val TAG = "ReviewPromptManager"
    private const val PREFS_NAME = "mxcontrol_review_prefs"

    const val PLAY_STORE_PACKAGE = "com.android.vending"

    const val KEY_FIRST_SEEN = "first_seen_timestamp"
    const val KEY_NEXT_REVIEW_PROMPT = "next_review_prompt_timestamp"
    const val KEY_SESSION_COUNT = "session_count"

    const val DAYS_REMIND_LATER = 7L
    const val DAYS_RATED = 30L
    const val DAYS_INITIAL_WAIT = 1L
    const val SESSIONS_INITIAL_WAIT = 2

    fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    /**
     * Registers an app launch / session. Sets the initial installation timestamp
     * and sets the initial prompt timestamp if not previously initialized.
     */
    fun registerAppLaunch(context: Context) {
        val prefs = getPrefs(context)
        val now = System.currentTimeMillis()
        val firstSeen = prefs.getLong(KEY_FIRST_SEEN, 0L)
        val sessionCount = prefs.getInt(KEY_SESSION_COUNT, 0) + 1

        val editor = prefs.edit().putInt(KEY_SESSION_COUNT, sessionCount)

        if (firstSeen == 0L) {
            editor.putLong(KEY_FIRST_SEEN, now)
            val initialNextPrompt = now + TimeUnit.DAYS.toMillis(DAYS_INITIAL_WAIT)
            editor.putLong(KEY_NEXT_REVIEW_PROMPT, initialNextPrompt)
        }
        editor.apply()
    }

    /**
     * Checks whether the in-app review prompt should be displayed.
     * Returns true only if System.currentTimeMillis() >= next_review_prompt_timestamp
     * and the initial period (at least 1 day or 2 sessions) has elapsed.
     */
    fun shouldShowReviewPrompt(context: Context): Boolean {
        val prefs = getPrefs(context)
        val now = System.currentTimeMillis()
        val firstSeen = prefs.getLong(KEY_FIRST_SEEN, 0L)
        val nextPrompt = prefs.getLong(KEY_NEXT_REVIEW_PROMPT, 0L)
        val sessionCount = prefs.getInt(KEY_SESSION_COUNT, 0)

        if (firstSeen == 0L || nextPrompt == 0L) {
            registerAppLaunch(context)
            return false
        }

        return shouldShowPrompt(now, firstSeen, nextPrompt, sessionCount)
    }

    /**
     * Pure logic function determining if prompt should be shown.
     */
    fun shouldShowPrompt(
        now: Long,
        firstSeen: Long,
        nextPrompt: Long,
        sessionCount: Int
    ): Boolean {
        if (firstSeen == 0L || nextPrompt == 0L) return false
        val hasWaitedInitialPeriod = (now - firstSeen >= TimeUnit.DAYS.toMillis(DAYS_INITIAL_WAIT)) || (sessionCount >= SESSIONS_INITIAL_WAIT)
        return hasWaitedInitialPeriod && (now >= nextPrompt)
    }

    /**
     * Calculates the target timestamp given a base time and number of days.
     */
    fun calculateNextPromptTimestamp(baseTime: Long, days: Long): Long {
        return baseTime + TimeUnit.DAYS.toMillis(days)
    }

    /**
     * Builds the Google Play Store app URI (`market://`) for the given package name.
     */
    fun buildPlayStoreMarketUri(packageName: String): String {
        return "market://details?id=$packageName"
    }

    /**
     * Builds the Google Play Store web fallback URI (`https://`) for the given package name.
     */
    fun buildPlayStoreWebUri(packageName: String): String {
        return "https://play.google.com/store/apps/details?id=$packageName"
    }

    /**
     * Handles when user explicitly clicks "Avaliar agora" in the custom review dialog.
     * Opens the app's page directly on Google Play Store (with immediate browser fallback),
     * avoiding the silent no-op behavior of Google Play In-App Review behind custom buttons.
     * Schedules the next prompt (+30 days) only after confirming the Intent launched successfully.
     */
    fun openPlayStoreForReview(context: Context): Boolean {
        val launched = openPlayStoreFallback(context)
        if (launched) {
            scheduleNextPrompt(context, DAYS_RATED)
        } else {
            Log.w(TAG, "Play Store and browser intents failed; review prompt state was not updated.")
        }
        return launched
    }

    /**
     * Handles "Lembrar na próxima semana".
     * Postpones the next prompt by 7 days.
     */
    fun onRemindLater(context: Context) {
        scheduleNextPrompt(context, DAYS_REMIND_LATER)
    }

    /**
     * Handles onDismissRequest.
     * Postpones the next prompt by 7 days.
     */
    fun onDismiss(context: Context) {
        scheduleNextPrompt(context, DAYS_REMIND_LATER)
    }

    /**
     * Updates next_review_prompt_timestamp in SharedPreferences.
     */
    fun scheduleNextPrompt(context: Context, days: Long) {
        val targetTimestamp = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(days)
        getPrefs(context).edit()
            .putLong(KEY_NEXT_REVIEW_PROMPT, targetTimestamp)
            .apply()
        Log.d(TAG, "Scheduled next review prompt for +$days days (timestamp: $targetTimestamp)")
    }

    /**
     * Opens the Google Play Store app page directly via com.android.vending,
     * falling back immediately to the browser URL if the Play Store app is unavailable or fails.
     *
     * @return true if either the Play Store app Intent or the web browser Intent launched successfully.
     */
    fun openPlayStoreFallback(context: Context): Boolean {
        val packageName = context.packageName
        return launchStoreWithFallback(
            launchPlayStoreApp = {
                val marketIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(buildPlayStoreMarketUri(packageName))
                ).apply {
                    setPackage(PLAY_STORE_PACKAGE)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(marketIntent)
                Log.d(TAG, "Opened Google Play Store app for $packageName")
            },
            launchWebBrowser = {
                val webIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(buildPlayStoreWebUri(packageName))
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(webIntent)
                Log.d(TAG, "Opened Google Play Store web page for $packageName")
            },
            onPlayStoreAppFailed = { e ->
                Log.w(TAG, "Google Play Store app unavailable or failed (${e.message}). Falling back to browser.")
            },
            onWebBrowserFailed = { e ->
                Log.e(TAG, "Failed to open Google Play Store web page for $packageName: ${e.message}", e)
            }
        )
    }

    /**
     * Core launch + fallback helper extracted for unit testing.
     */
    internal fun launchStoreWithFallback(
        launchPlayStoreApp: () -> Unit,
        launchWebBrowser: () -> Unit,
        onPlayStoreAppFailed: (Exception) -> Unit = {},
        onWebBrowserFailed: (Exception) -> Unit = {},
        onSuccess: () -> Unit = {}
    ): Boolean {
        val launched = try {
            launchPlayStoreApp()
            true
        } catch (e: ActivityNotFoundException) {
            onPlayStoreAppFailed(e)
            tryWebFallback(launchWebBrowser, onWebBrowserFailed)
        } catch (e: Exception) {
            onPlayStoreAppFailed(e)
            tryWebFallback(launchWebBrowser, onWebBrowserFailed)
        }

        if (launched) {
            onSuccess()
        }
        return launched
    }

    private fun tryWebFallback(
        launchWebBrowser: () -> Unit,
        onWebBrowserFailed: (Exception) -> Unit
    ): Boolean {
        return try {
            launchWebBrowser()
            true
        } catch (e: ActivityNotFoundException) {
            onWebBrowserFailed(e)
            false
        } catch (e: Exception) {
            onWebBrowserFailed(e)
            false
        }
    }
}
