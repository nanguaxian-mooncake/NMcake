package com.nangua.nmcake.core.legal

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class OnboardingConsentTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("version_welcome", Context.MODE_PRIVATE).edit(commit = true) { clear() }
    }

    @Test
    fun freshInstallHasNoConsent() {
        assertFalse(OnboardingConsentStore.hasPrivacyConsent(context))
    }

    @Test
    fun agreementTapGrantsConsentImmediatelyAndCompletionKeepsIt() {
        assertFalse(OnboardingConsentStore.hasPrivacyConsent(context))
        OnboardingConsentStore.grantPrivacyConsent(context)
        assertTrue(OnboardingConsentStore.hasPrivacyConsent(context))
        assertFalse(OnboardingConsentStore.hasSeen(context))
        OnboardingConsentStore.markSeen(context)
        assertTrue(OnboardingConsentStore.hasSeen(context))
        assertTrue(OnboardingConsentStore.hasPrivacyConsent(context))
    }

    @Test
    fun decliningAfterGoingBackInvalidatesWorkFromTheFirstAgreement() {
        OnboardingConsentStore.grantPrivacyConsent(context)
        val previouslyAllowed = OnboardingConsentStore.currentConsent(context)
        assertTrue(previouslyAllowed())
        OnboardingConsentStore.revokePrivacyConsent(context)
        assertFalse(OnboardingConsentStore.hasPrivacyConsent(context))
        assertFalse(OnboardingConsentStore.hasPreviouslyCompleted(context))
        OnboardingConsentStore.grantPrivacyConsent(context)
        assertFalse(previouslyAllowed())
    }

    @Test
    fun withdrawingRevokesConsent() {
        OnboardingConsentStore.grantPrivacyConsent(context)
        OnboardingConsentStore.markSeen(context)
        OnboardingConsentStore.withdrawConsentAndRestartOnboarding(context)
        assertFalse(OnboardingConsentStore.hasPrivacyConsent(context))
        assertFalse(OnboardingConsentStore.hasSeen(context))
        assertTrue(OnboardingConsentStore.hasPreviouslyCompleted(context))
    }

    @Test
    fun olderPolicyAndTutorialCompletionCannotGrantConsentForCurrentPolicy() {
        context.getSharedPreferences("version_welcome", Context.MODE_PRIVATE).edit(commit = true) {
            putBoolean("version_2_0_4_onboarding_seen", true)
            putBoolean("privacy_consent_granted_v1", true)
            putString("accepted_privacy_policy", "2.1")
        }
        OnboardingConsentStore.markSeen(context)
        assertFalse(OnboardingConsentStore.hasPrivacyConsent(context))
        assertFalse(OnboardingConsentStore.hasSeen(context))
        assertTrue(OnboardingConsentStore.hasPreviouslyCompleted(context))
        OnboardingConsentStore.grantPrivacyConsent(context)
        assertTrue(OnboardingConsentStore.hasSeen(context))
    }
}
