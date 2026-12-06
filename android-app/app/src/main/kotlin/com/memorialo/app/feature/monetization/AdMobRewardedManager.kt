package com.memorialo.app.feature.monetization

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.rewarded.ServerSideVerificationOptions
import com.memorialo.app.core.database.UuidV7
import com.memorialo.app.domain.RewardedActionType

class AdMobRewardedManager(private val appContext: Context) {

    @Volatile
    private var initialized = false

    @Volatile
    private var preloadedAd: RewardedAd? = null

    private val adPrefs by lazy {
        appContext.getSharedPreferences(AD_PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun hasWatchedFirstDailyLogAdToday(dateIso: String): Boolean {
        return adPrefs.getString(KEY_LAST_FIRST_LOG_AD_DATE, null) == dateIso
    }

    fun markFirstDailyLogAdWatched(dateIso: String) {
        adPrefs.edit().putString(KEY_LAST_FIRST_LOG_AD_DATE, dateIso).apply()
    }

    fun initializeAndPreload() {
        if (!initialized) {
            initialized = true
            runCatching { MobileAds.initialize(appContext) {} }
        }
        loadNextAd()
    }

    private fun loadNextAd() {
        val adRequest = AdRequest.Builder().build()
        RewardedAd.load(
            appContext,
            TEST_REWARDED_AD_UNIT_ID,
            adRequest,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    preloadedAd = ad
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    preloadedAd = null
                }
            },
        )
    }

    fun showRewardedVideo(
        activity: Activity,
        actionType: RewardedActionType,
        userId: String?,
        deviceId: String,
        onEarned: (clientNonce: String) -> Unit,
        onDismissedWithoutReward: () -> Unit,
    ) {
        val ad = preloadedAd
        if (ad == null) {
            // Load on demand and notify cleanly if offline/ad unavailable
            RewardedAd.load(
                activity,
                TEST_REWARDED_AD_UNIT_ID,
                AdRequest.Builder().build(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(loaded: RewardedAd) {
                        presentAd(activity, loaded, actionType, userId, deviceId, onEarned, onDismissedWithoutReward)
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        onDismissedWithoutReward()
                    }
                },
            )
            return
        }
        preloadedAd = null
        presentAd(activity, ad, actionType, userId, deviceId, onEarned, onDismissedWithoutReward)
    }

    private fun presentAd(
        activity: Activity,
        ad: RewardedAd,
        actionType: RewardedActionType,
        userId: String?,
        deviceId: String,
        onEarned: (clientNonce: String) -> Unit,
        onDismissedWithoutReward: () -> Unit,
    ) {
        val nonce = UuidV7.nextString()
        val customPayload = """{"actionType":"${actionType.name}","clientNonce":"$nonce","deviceId":"$deviceId"}"""
        val ssvBuilder = ServerSideVerificationOptions.Builder()
            .setCustomData(customPayload)
        if (!userId.isNullOrBlank()) {
            ssvBuilder.setUserId(userId)
        }
        ad.setServerSideVerificationOptions(ssvBuilder.build())

        var rewarded = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                loadNextAd()
                if (!rewarded) onDismissedWithoutReward()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                loadNextAd()
                onDismissedWithoutReward()
            }
        }

        ad.show(activity) {
            rewarded = true
            onEarned(nonce)
        }
    }

    companion object {
        private const val AD_PREFS_NAME = "memorialo_ad_prefs"
        private const val KEY_LAST_FIRST_LOG_AD_DATE = "last_first_log_ad_date"
        // Google Official AdMob Test Rewarded Video Unit ID
        const val TEST_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"
    }
}
