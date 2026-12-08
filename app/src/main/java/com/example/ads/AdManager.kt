package com.example.ads

import android.app.Activity
import android.content.Context
import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.Constants
import com.example.data.local.prefs.UserPreferencesRepository
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Centralized AdMob + UMP GDPR consent manager using Google's official TEST ad unit IDs only.
 * Enforces:
 * - Adaptive banners on Server List & Settings only (never on Connect screen)
 * - Interstitial after disconnect with a 3-minute cooldown (never during connecting)
 * - Rewarded ad for 1-hour Fast server access
 */
@Singleton
class AdManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: UserPreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val isMobileAdsInitialized = AtomicBoolean(false)

    private var interstitialAd: InterstitialAd? = null
    private var rewardedAd: RewardedAd? = null

    private val _canRequestAds = MutableStateFlow(false)
    val canRequestAds: StateFlow<Boolean> = _canRequestAds.asStateFlow()

    private val _isRewardedReady = MutableStateFlow(false)
    val isRewardedReady: StateFlow<Boolean> = _isRewardedReady.asStateFlow()

    fun initializeWithConsent(activity: Activity) {
        val params = ConsentRequestParameters.Builder()
            .setTagForUnderAgeOfConsent(false)
            .build()

        val consentInfo: ConsentInformation = UserMessagingPlatform.getConsentInformation(activity)
        consentInfo.requestConsentInfoUpdate(
            activity,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { _ ->
                    if (consentInfo.canRequestAds()) {
                        initMobileAds()
                    }
                }
            },
            {
                // Fallback if UMP network check fails offline; retry ads init if already consented
                if (consentInfo.canRequestAds()) {
                    initMobileAds()
                }
            }
        )

        if (consentInfo.canRequestAds()) {
            initMobileAds()
        }
    }

    private fun initMobileAds() {
        _canRequestAds.value = true
        if (isMobileAdsInitialized.getAndSet(true)) return
        MobileAds.initialize(context) {
            preloadInterstitial()
            preloadRewarded()
        }
    }

    fun preloadInterstitial() {
        if (!_canRequestAds.value || interstitialAd != null) return
        val request = AdRequest.Builder().build()
        InterstitialAd.load(
            context,
            Constants.ADMOB_TEST_INTERSTITIAL_ID,
            request,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitialAd = null
                }
            }
        )
    }

    fun preloadRewarded() {
        if (!_canRequestAds.value || rewardedAd != null) return
        val request = AdRequest.Builder().build()
        RewardedAd.load(
            context,
            Constants.ADMOB_TEST_REWARDED_ID,
            request,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewardedAd = ad
                    _isRewardedReady.value = true
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    rewardedAd = null
                    _isRewardedReady.value = false
                }
            }
        )
    }

    /**
     * Shows interstitial ONLY after a completed disconnect and respects the 3-minute cooldown.
     */
    fun maybeShowDisconnectInterstitial(activity: Activity) {
        scope.launch {
            val prefs = preferencesRepository.preferencesFlow.first()
            val now = System.currentTimeMillis()
            if (now - prefs.lastInterstitialShownMillis < Constants.INTERSTITIAL_COOLDOWN_MS) {
                return@launch
            }
            val ad = interstitialAd ?: run {
                preloadInterstitial()
                return@launch
            }
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    interstitialAd = null
                    preloadInterstitial()
                }

                override fun onAdFailedToShowFullScreenContent(error: AdError) {
                    interstitialAd = null
                    preloadInterstitial()
                }
            }
            preferencesRepository.recordInterstitialShown(now)
            ad.show(activity)
        }
    }

    fun showRewardedForFastPass(
        activity: Activity,
        onRewardGranted: () -> Unit,
        onUnavailable: () -> Unit
    ) {
        val ad = rewardedAd
        if (ad == null) {
            preloadRewarded()
            onUnavailable()
            return
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewardedAd = null
                _isRewardedReady.value = false
                preloadRewarded()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                rewardedAd = null
                _isRewardedReady.value = false
                preloadRewarded()
            }
        }
        ad.show(activity) {
            scope.launch {
                val until = System.currentTimeMillis() + Constants.FAST_PASS_DURATION_MS
                preferencesRepository.grantFastPass(until)
                onRewardGranted()
            }
        }
    }
}

@Composable
fun AdaptiveBannerAd(
    canRequestAds: Boolean,
    modifier: Modifier = Modifier
) {
    if (!canRequestAds) return

    val context = LocalContext.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp.coerceAtLeast(320)

    val adView = remember(screenWidthDp) {
        AdView(context).apply {
            adUnitId = Constants.ADMOB_TEST_BANNER_ID
            val adSize = AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, screenWidthDp)
            setAdSize(adSize)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            loadAd(AdRequest.Builder().build())
        }
    }

    DisposableEffect(adView) {
        onDispose { adView.destroy() }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(16.dp))
    ) {
        AndroidView(
            factory = { adView },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
        )
    }
}
