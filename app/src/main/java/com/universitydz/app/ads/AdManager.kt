package com.universitydz.app.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlin.concurrent.thread

/** Loads and shows full-screen ads. Call every function on the main thread. */
class AdManager(private val context: Context) {

    private val handler = Handler(Looper.getMainLooper())
    private var interstitial: InterstitialAd? = null
    private var interstitialLoading = false
    private var pdfOpens = 0
    private var lastInterstitialAt = 0L
    private var rewardedPending = false

    fun initialize() {
        thread(name = "ads-init") {
            MobileAds.initialize(context) { handler.post(::loadInterstitial) }
        }
    }

    private fun loadInterstitial() {
        if (interstitial != null || interstitialLoading) return
        interstitialLoading = true
        InterstitialAd.load(
            context,
            AdConfig.INTERSTITIAL_ID,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialLoading = false
                    interstitial = ad
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitialLoading = false
                }
            },
        )
    }

    /** Runs [onDone] right away, or after an interstitial when one is due and ready. */
    fun beforePdfOpens(activity: Activity, onDone: () -> Unit) {
        pdfOpens++
        val now = SystemClock.elapsedRealtime()
        val waitedEnough = lastInterstitialAt == 0L ||
            now - lastInterstitialAt >= AdConfig.MIN_MILLIS_BETWEEN_INTERSTITIALS
        val ad = interstitial
        if (pdfOpens < AdConfig.PDF_OPENS_PER_INTERSTITIAL || !waitedEnough || ad == null) {
            loadInterstitial()
            onDone()
            return
        }
        interstitial = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                pdfOpens = 0
                lastInterstitialAt = SystemClock.elapsedRealtime()
            }

            override fun onAdDismissedFullScreenContent() {
                loadInterstitial()
                onDone()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                loadInterstitial()
                onDone()
            }
        }
        ad.show(activity)
    }

    /**
     * Shows a rewarded ad, then calls [onResult] once: true when the reward was earned or when
     * no ad could be shown, false when the student closed the ad early.
     */
    fun showRewarded(activity: Activity, onResult: (Boolean) -> Unit) {
        if (rewardedPending) return
        rewardedPending = true

        fun finish(granted: Boolean) {
            if (!rewardedPending) return
            rewardedPending = false
            handler.removeCallbacksAndMessages(REWARDED_TIMEOUT)
            onResult(granted)
        }

        var expired = false
        handler.postAtTime(
            {
                expired = true
                finish(true)
            },
            REWARDED_TIMEOUT,
            SystemClock.uptimeMillis() + AdConfig.REWARDED_TIMEOUT_MILLIS,
        )
        RewardedAd.load(
            context,
            AdConfig.REWARDED_ID,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    if (expired) return
                    handler.removeCallbacksAndMessages(REWARDED_TIMEOUT)
                    var earned = false
                    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                        override fun onAdDismissedFullScreenContent() = finish(earned)
                        override fun onAdFailedToShowFullScreenContent(error: AdError) = finish(true)
                    }
                    if (activity.isDestroyed || activity.isFinishing) {
                        finish(false)
                    } else {
                        ad.show(activity) { earned = true }
                    }
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    if (!expired) finish(true)
                }
            },
        )
    }

    private companion object {
        val REWARDED_TIMEOUT = Any()
    }
}
