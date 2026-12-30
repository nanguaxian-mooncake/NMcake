package com.nangua.nmcake.core.legal

import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import com.nangua.nmcake.core.remoteconfig.SleepDownRemoteConfig

internal object OnboardingConsentStore {
    private const val PreferencesName = "version_welcome"
    private const val Version20Seen = "version_2_0_4_onboarding_seen"
    private const val PreviouslyCompleted = "previously_completed_onboarding"
    private const val AcceptedPolicy = "accepted_privacy_policy"
    private const val PolicyVersion = "1.0"
    private const val MainActivityClassName = "com.nangua.nmcake.MainActivity"
    @Volatile private var consentSession = Any()

    /** Work queued before withdrawal must stay cancelled even after a new agreement. */
    fun currentConsent(context: Context): () -> Boolean {
        val app = context.applicationContext
        val session = consentSession
        val granted = hasPrivacyConsent(app)
        return { granted && session === consentSession && hasPrivacyConsent(app) }
    }

    fun hasSeen(context: Context): Boolean =
        hasPrivacyConsent(context) && preferences(context).getBoolean(Version20Seen, false)

    /** A completed tutorial is not evidence of agreement to the current policy. */
    fun hasPrivacyConsent(context: Context): Boolean =
        preferences(context).getString(AcceptedPolicy, null) == PolicyVersion

    /** Records the explicit tap on the agreement page's agree button; effective immediately. */
    fun grantPrivacyConsent(context: Context) {
        val appContext = context.applicationContext
        if (hasPrivacyConsent(appContext)) return
        preferences(appContext).edit(commit = true) {
            putString(AcceptedPolicy, PolicyVersion)
            remove("privacy_consent_granted_v1")
            remove("installation_reporting")
        }
        SleepDownRemoteConfig.onConsentGranted(appContext)
    }

    fun markSeen(context: Context) {
        val appContext = context.applicationContext
        if (!hasPrivacyConsent(appContext)) return
        preferences(appContext).edit(commit = true) {
            putBoolean(Version20Seen, true)
            putBoolean(PreviouslyCompleted, true)
        }
    }

    fun hasPreviouslyCompleted(context: Context): Boolean =
        preferences(context).run { getBoolean(Version20Seen, false) || getBoolean(PreviouslyCompleted, false) }

    /** Explicit refusal also cancels work queued after an earlier tap on Agree. */
    fun revokePrivacyConsent(context: Context) {
        val appContext = context.applicationContext
        if (!hasPrivacyConsent(appContext)) return
        val completed = hasPreviouslyCompleted(appContext)
        preferences(appContext).edit(commit = true) {
            putBoolean(PreviouslyCompleted, completed)
            putBoolean(Version20Seen, false)
            remove(AcceptedPolicy)
            remove("installation_reporting")
            remove("privacy_consent_granted_v1")
        }
        consentSession = Any()
        SleepDownRemoteConfig.onConsentRevoked()
    }

    fun withdrawConsentAndRestartOnboarding(context: Context) {
        revokePrivacyConsent(context)
        val restartIntent = Intent()
            .setClassName(context.packageName, MainActivityClassName)
            .setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION,
            )
        context.startActivity(restartIntent)
    }

    private fun preferences(context: Context) =
        context.getSharedPreferences(PreferencesName, Context.MODE_PRIVATE)
}
