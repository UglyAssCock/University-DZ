package com.universitydz.app.ads

/**
 * Every AdMob value of the app. These are Google's official TEST IDs.
 *
 * To go live, replace the four IDs with yours from https://apps.admob.com and push.
 * The build copies APP_ID into the Android manifest, so nothing else needs editing.
 * Never tap your own live ads: AdMob suspends accounts for it.
 */
object AdConfig {
    const val APP_ID = "ca-app-pub-3940256099942544~3347511713"
    const val BANNER_ID = "ca-app-pub-3940256099942544/9214589741"
    const val INTERSTITIAL_ID = "ca-app-pub-3940256099942544/1033173712"
    const val REWARDED_ID = "ca-app-pub-3940256099942544/5224354917"

    /** An interstitial needs both: this many PDFs opened, and this much time since the last one. */
    const val PDF_OPENS_PER_INTERSTITIAL = 3
    const val MIN_MILLIS_BETWEEN_INTERSTITIALS = 4 * 60 * 1000L

    /** How long one rewarded ad unlocks the pass predictor. */
    const val PREDICTOR_UNLOCK_MILLIS = 24 * 60 * 60 * 1000L

    /** After this wait the reward is granted anyway, so a missing ad never blocks a student. */
    const val REWARDED_TIMEOUT_MILLIS = 8_000L
}
