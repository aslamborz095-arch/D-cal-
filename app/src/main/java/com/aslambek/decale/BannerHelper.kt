package com.aslambek.decale

import android.app.Activity
import android.view.View
import android.widget.FrameLayout
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

/** Bannière AdMob en bas d'écran (version gratuite uniquement), consentement RGPD via UMP. */
class BannerHelper(private val act: Activity, private val container: FrameLayout) {

    private var view: AdView? = null
    private var started = false
    private val consent = UserMessagingPlatform.getConsentInformation(act)

    fun start() {
        if (Prefs.isPremium(act)) { hide(); return }
        consent.requestConsentInfoUpdate(
            act, ConsentRequestParameters.Builder().build(),
            { UserMessagingPlatform.loadAndShowConsentFormIfRequired(act) { if (consent.canRequestAds()) init() } },
            { if (consent.canRequestAds()) init() }
        )
        if (consent.canRequestAds()) init()
    }

    private fun init() {
        if (started) return
        started = true
        MobileAds.initialize(act) { act.runOnUiThread { load() } }
    }

    private fun load() {
        if (Prefs.isPremium(act)) { hide(); return }
        val dm = act.resources.displayMetrics
        val width = (dm.widthPixels / dm.density).toInt()
        val ad = AdView(act).apply {
            adUnitId = BuildConfig.BANNER_ID
            setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(act, width))
        }
        container.removeAllViews()
        container.addView(ad)
        container.visibility = View.VISIBLE
        ad.loadAd(AdRequest.Builder().build())
        view = ad
    }

    /** Appelé quand l'état Premium change. */
    fun setPremium(premium: Boolean) = act.runOnUiThread {
        if (premium) hide() else if (started) load() else start()
    }

    private fun hide() {
        view?.destroy(); view = null
        container.removeAllViews()
        container.visibility = View.GONE
    }

    fun privacyRequired() =
        consent.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun showPrivacyOptions() = UserMessagingPlatform.showPrivacyOptionsForm(act) { }

    fun pause() = view?.pause()
    fun resume() = view?.resume()
    fun destroy() = view?.destroy()
}
