package com.example.data

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val DEBUG_SECRET_VERIFIED_KEY = "has_verified_intent_debug_token"
private const val DEBUG_SECRET_SOURCE_KEY = "appcheck_debug_source"
private const val SOURCE_INTENT = "intent"
private const val SOURCE_MANUAL = "manual"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

sealed interface AppCheckTokenDiagnostic {
    data class Valid(val summary: String) : AppCheckTokenDiagnostic
    data class Failed(val reason: String) : AppCheckTokenDiagnostic
}

private fun resolveRecaptchaSiteKey(context: Context): String? {
    val resId = context.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        context.packageName
    )
    if (resId == 0) return null
    val siteKey = context.getString(resId)
    return siteKey.takeIf { it.isNotBlank() && !it.contains("pending-publish", ignoreCase = true) }
}

private fun debugStorePrefs(context: Context) = context.getSharedPreferences(
    "$DEBUG_STORE_PREFIX${FirebaseApp.getInstance().persistenceKey}",
    Context.MODE_PRIVATE
)

private fun installRecaptchaProvider(context: Context): Boolean {
    val siteKey = resolveRecaptchaSiteKey(context)
    return if (siteKey != null) {
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
            RecaptchaAppCheckProviderFactory.getInstance(siteKey)
        )
        Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
        true
    } else {
        Log.e(TAG, "recaptcha_site_key resource missing, blank, or pending publish.")
        false
    }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        if (BuildConfig.DEBUG) {
            val prefs = debugStorePrefs(context)
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)

            if (!debugToken.isNullOrEmpty()) {
                // Synchronous commit() is required so the secret exists before DebugAppCheckProviderFactory reads it.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .putBoolean(DEBUG_SECRET_VERIFIED_KEY, true)
                    .putString(DEBUG_SECRET_SOURCE_KEY, SOURCE_INTENT)
                    .commit()
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "App Check debug secret configured; DebugAppCheckProviderFactory installed.")
            } else if (prefs.getBoolean(DEBUG_SECRET_VERIFIED_KEY, false)) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "Reusing previously configured App Check debug token.")
            } else if (!installRecaptchaProvider(context)) {
                Log.w(TAG, "No debug token or reCAPTCHA key available; falling back to DebugAppCheckProviderFactory.")
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
            }
        } else {
            installRecaptchaProvider(context)
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

fun getActiveAppCheckProviderLabel(context: Context): String {
    return try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        if (BuildConfig.DEBUG) {
            val prefs = debugStorePrefs(context)
            if (prefs.getBoolean(DEBUG_SECRET_VERIFIED_KEY, false)) {
                when (prefs.getString(DEBUG_SECRET_SOURCE_KEY, SOURCE_INTENT)) {
                    SOURCE_MANUAL -> "Manual Debug Token"
                    else -> "Debug Token"
                }
            } else if (resolveRecaptchaSiteKey(context) != null) {
                "reCAPTCHA Enterprise"
            } else {
                "Local Debug Provider"
            }
        } else {
            if (resolveRecaptchaSiteKey(context) != null) {
                "reCAPTCHA Enterprise"
            } else {
                "Not Configured"
            }
        }
    } catch (_: Exception) {
        "Unknown"
    }
}

fun hasManualAppCheckDebugToken(context: Context): Boolean {
    return try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val prefs = debugStorePrefs(context)
        prefs.getBoolean(DEBUG_SECRET_VERIFIED_KEY, false) &&
            prefs.getString(DEBUG_SECRET_SOURCE_KEY, null) == SOURCE_MANUAL &&
            !prefs.getString(DEBUG_SECRET_KEY, null).isNullOrBlank()
    } catch (_: Exception) {
        false
    }
}

fun saveManualAppCheckDebugToken(context: Context, rawToken: String): Boolean {
    val cleanToken = rawToken.trim()
    if (cleanToken.isBlank()) return false
    if (FirebaseApp.getApps(context).isEmpty()) {
        FirebaseApp.initializeApp(context)
    }
    // Synchronous commit() ensures token exists immediately if user restarts or re-initializes provider.
    val committed = debugStorePrefs(context).edit()
        .putString(DEBUG_SECRET_KEY, cleanToken)
        .putBoolean(DEBUG_SECRET_VERIFIED_KEY, true)
        .putString(DEBUG_SECRET_SOURCE_KEY, SOURCE_MANUAL)
        .commit()
    if (committed && BuildConfig.DEBUG) {
        try {
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
        } catch (e: Exception) {
            Log.w(TAG, "Unable to hot-swap DebugAppCheckProviderFactory", e)
        }
    }
    return committed
}

fun clearManualAppCheckDebugToken(context: Context): Boolean {
    if (FirebaseApp.getApps(context).isEmpty()) {
        FirebaseApp.initializeApp(context)
    }
    val committed = debugStorePrefs(context).edit()
        .remove(DEBUG_SECRET_KEY)
        .remove(DEBUG_SECRET_VERIFIED_KEY)
        .remove(DEBUG_SECRET_SOURCE_KEY)
        .commit()
    if (committed) {
        try {
            installRecaptchaProvider(context)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to hot-swap RecaptchaAppCheckProviderFactory", e)
        }
    }
    return committed
}

suspend fun testAppCheckToken(forceRefresh: Boolean = true): AppCheckTokenDiagnostic {
    return try {
        val tokenResult = withTimeoutOrNull(8_000L) {
            FirebaseAppCheck.getInstance().getAppCheckToken(forceRefresh).await()
        } ?: return AppCheckTokenDiagnostic.Failed("App Check token request timed out after 8s.")

        val token = tokenResult.token
        if (token.isBlank()) {
            AppCheckTokenDiagnostic.Failed("App Check returned an empty token.")
        } else {
            val preview = if (token.length > 12) "${token.take(6)}…${token.takeLast(4)}" else "ready"
            AppCheckTokenDiagnostic.Valid("Token verified ($preview)")
        }
    } catch (e: Exception) {
        val details = generateSequence<Throwable>(e) { it.cause }
            .mapNotNull { it.localizedMessage ?: it.message }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" → ")
            .ifBlank { e::class.java.simpleName }
        AppCheckTokenDiagnostic.Failed(details)
    }
}

