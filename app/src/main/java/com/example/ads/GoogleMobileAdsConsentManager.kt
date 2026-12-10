package com.example.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.FormError
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Wraps Google's User Messaging Platform (UMP) SDK to:
 * - Request updated consent information on every app launch
 * - Present the consent form strictly when required by the configured privacy message
 * - Expose [canRequestAds] so MobileAds initialization and ad requests respect user choices
 * - Expose [isPrivacyOptionsRequired] and [showPrivacyOptionsForm] for Settings privacy management
 * - Handle offline launches and consent update errors gracefully without blocking gameplay
 */
class GoogleMobileAdsConsentManager private constructor(appContext: Context) {

    private val consentInformation: ConsentInformation? = try {
        UserMessagingPlatform.getConsentInformation(appContext)
    } catch (t: Throwable) {
        Log.w(TAG, "Unable to obtain UMP ConsentInformation gracefully: ${t.message}")
        null
    }

    private val _isPrivacyOptionsRequired = MutableStateFlow(computePrivacyOptionsRequired())
    val isPrivacyOptionsRequired: StateFlow<Boolean> = _isPrivacyOptionsRequired.asStateFlow()

    /**
     * Returns true strictly when UMP indicates the app is permitted to initialize MobileAds
     * and request advertisements under the user's current consent state.
     */
    val canRequestAds: Boolean
        get() = try {
            val consentInformation = consentInformation ?: return false
            consentInformation.canRequestAds()
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to read UMP canRequestAds(): ${t.message}")
            false
        }

    private fun computePrivacyOptionsRequired(): Boolean {
        return try {
            val consentInformation = consentInformation ?: return false
            consentInformation.privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to read privacyOptionsRequirementStatus: ${t.message}")
            false
        }
    }

    private fun refreshPrivacyOptionsStatus() {
        _isPrivacyOptionsRequired.value = computePrivacyOptionsRequired()
    }

    /**
     * Requests updated consent info from Google UMP and displays the consent form only if required.
     * Always invokes [onConsentGatheringComplete] on completion or graceful failure (including offline).
     */
    fun gatherConsent(
        activity: Activity,
        onConsentGatheringComplete: (FormError?) -> Unit
    ) {
        refreshPrivacyOptionsStatus()
        val info = consentInformation
        if (info == null || activity.isFinishing || activity.isDestroyed) {
            onConsentGatheringComplete(null)
            return
        }

        val params = ConsentRequestParameters.Builder().build()

        try {
            info.requestConsentInfoUpdate(
                activity,
                params,
                {
                    refreshPrivacyOptionsStatus()
                    if (activity.isFinishing || activity.isDestroyed) {
                        onConsentGatheringComplete(null)
                        return@requestConsentInfoUpdate
                    }
                    try {
                        UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                            if (formError != null) {
                                Log.w(
                                    TAG,
                                    "UMP consent form error (${formError.errorCode}): ${formError.message}"
                                )
                            }
                            refreshPrivacyOptionsStatus()
                            onConsentGatheringComplete(formError)
                        }
                    } catch (t: Throwable) {
                        Log.w(TAG, "UMP loadAndShowConsentFormIfRequired failed gracefully: ${t.message}")
                        refreshPrivacyOptionsStatus()
                        onConsentGatheringComplete(null)
                    }
                },
                { requestConsentError ->
                    Log.w(
                        TAG,
                        "UMP consent info update failed gracefully (${requestConsentError.errorCode}): ${requestConsentError.message}"
                    )
                    refreshPrivacyOptionsStatus()
                    onConsentGatheringComplete(requestConsentError)
                }
            )
        } catch (t: Throwable) {
            Log.w(TAG, "UMP requestConsentInfoUpdate threw gracefully: ${t.message}")
            refreshPrivacyOptionsStatus()
            onConsentGatheringComplete(null)
        }
    }

    /**
     * Displays the UMP privacy options form so users in applicable regions can revisit
     * or modify their ad consent preferences from Settings.
     */
    fun showPrivacyOptionsForm(
        activity: Activity,
        onConsentFormDismissed: (FormError?) -> Unit
    ) {
        if (activity.isFinishing || activity.isDestroyed) {
            onConsentFormDismissed(null)
            return
        }
        try {
            UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
                if (formError != null) {
                    Log.w(
                        TAG,
                        "UMP privacy options form error (${formError.errorCode}): ${formError.message}"
                    )
                }
                refreshPrivacyOptionsStatus()
                onConsentFormDismissed(formError)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "UMP showPrivacyOptionsForm failed gracefully: ${t.message}")
            refreshPrivacyOptionsStatus()
            onConsentFormDismissed(null)
        }
    }

    companion object {
        private const val TAG = "ParkGridConsentManager"

        @Volatile
        private var instance: GoogleMobileAdsConsentManager? = null

        fun getInstance(context: Context): GoogleMobileAdsConsentManager {
            return instance ?: synchronized(this) {
                instance ?: GoogleMobileAdsConsentManager(context.applicationContext).also {
                    instance = it
                }
            }
        }
    }
}
