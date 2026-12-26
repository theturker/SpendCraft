package com.alperen.spendcraft.core.ui

import android.app.Activity
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.lang.ref.WeakReference

/** Yasanın istediği ülkelerde reklam izni penceresini gösterir. */
object AndroidAdConsent {
    /** [onAllowed], reklam istemeye izin olduğu her sonuçta çağrılır; tekrar çağrılmaya dayanıklı olmalı. */
    fun gather(activity: Activity, onAllowed: () -> Unit) {
        val info = UserMessagingPlatform.getConsentInformation(activity)
        val activityRef = WeakReference(activity)
        fun publish() {
            val allowed = info.canRequestAds()
            AdConsent.update(
                canRequestAds = allowed,
                privacyOptionsRequired = info.privacyOptionsRequirementStatus ==
                    ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED,
            )
            if (allowed) onAllowed()
        }
        AdConsent.setPrivacyOptionsPresenter {
            activityRef.get()?.let { current ->
                UserMessagingPlatform.showPrivacyOptionsForm(current) { publish() }
            }
        }
        info.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                val current = activityRef.get()
                if (current == null || current.isFinishing || current.isDestroyed) {
                    publish()
                } else {
                    UserMessagingPlatform.loadAndShowConsentFormIfRequired(current) { publish() }
                }
            },
            { publish() },
        )
        // Önceki oturumda alınan izinle beklemeden başla.
        publish()
    }
}
