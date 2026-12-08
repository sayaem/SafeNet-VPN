package com.example.ui.screens.premium

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.ads.AdManager
import com.example.data.local.prefs.UserPreferences
import com.example.data.local.prefs.UserPreferencesRepository
import com.example.domain.model.ThemeMode
import com.example.ui.components.GlassCard
import com.example.ui.components.SafeNetBackground
import com.example.ui.theme.LocalSafeNetColors
import com.example.ui.theme.SafeNetVpnTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PremiumViewModel @Inject constructor(
    preferencesRepository: UserPreferencesRepository,
    private val adManager: AdManager
) : ViewModel() {
    val prefs: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val isRewardedReady: StateFlow<Boolean> = adManager.isRewardedReady

    fun watchRewardedForFastPass(
        activity: Activity?,
        onGranted: () -> Unit,
        onUnavailable: () -> Unit
    ) {
        if (activity == null) {
            onUnavailable()
            return
        }
        adManager.showRewardedForFastPass(activity, onGranted, onUnavailable)
    }
}

@Composable
fun PremiumScreen(
    onBack: () -> Unit,
    viewModel: PremiumViewModel = hiltViewModel()
) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val rewardedReady by viewModel.isRewardedReady.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val activity = LocalContext.current as? Activity

    PremiumContent(
        prefs = prefs,
        rewardedReady = rewardedReady,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onWatchAdClick = {
            viewModel.watchRewardedForFastPass(
                activity = activity,
                onGranted = {
                    scope.launch { snackbarHostState.showSnackbar("1-Hour Fast Servers unlocked!") }
                },
                onUnavailable = {
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            if (rewardedReady) "Unable to display ad right now."
                            else "Rewarded ad is loading, try again in a moment."
                        )
                    }
                }
            )
        },
        onContinuePlan = { message ->
            scope.launch { snackbarHostState.showSnackbar(message) }
        }
    )
}

@Composable
fun PremiumContent(
    prefs: UserPreferences,
    rewardedReady: Boolean,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onBack: () -> Unit,
    onWatchAdClick: () -> Unit,
    onContinuePlan: (String) -> Unit
) {
    var selectedPlan by remember { mutableStateOf("annual") }
    val ext = LocalSafeNetColors.current

    SafeNetBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(bottom = innerPadding.calculateBottomPadding())
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Text(
                        text = "SafeNet Pro",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Hero Pro Header Card
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = ext.violetGlow.copy(alpha = 0.6f)
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Brush.linearGradient(listOf(ext.violetGlow, ext.cyanGlow))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.WorkspacePremium,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Unlock Maximum Velocity",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Priority high-score servers, zero ads, and upcoming WireGuard dedicated nodes.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            listOf(
                                "Priority Fast-tier global VPN relays",
                                "100% Ad-free experience across all screens",
                                "AdGuard Malware & Family DNS protection",
                                "Upcoming dedicated WireGuard high-speed nodes"
                            ).forEach { benefit ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = ext.connected,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = benefit,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // Rewarded Ad 1-Hour Fast Pass Card
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = ext.warning.copy(alpha = 0.6f)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Bolt, contentDescription = null, tint = ext.warning)
                                Text(
                                    text = "Free 1-Hour Fast Pass",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (prefs.isFastPassActive) "Your 1-hour Fast Server pass is currently active!"
                                else "Watch one short rewarded video ad to unlock Fast servers for 60 minutes.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = onWatchAdClick,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("premium_watch_ad_button"),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ext.warning,
                                    contentColor = Color(0xFF0F172A)
                                )
                            ) {
                                Icon(Icons.Filled.PlayCircleFilled, contentDescription = null)
                                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                                Text(
                                    text = if (rewardedReady) "Watch an Ad for 1h Fast Servers" else "Watch an Ad for 1h Fast Servers",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Pricing Cards
                    Text(
                        text = "Membership Plans",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PricingPlanCard(
                            title = "Monthly",
                            price = "$4.99",
                            period = "per month",
                            badge = null,
                            selected = selectedPlan == "monthly",
                            onClick = { selectedPlan = "monthly" },
                            modifier = Modifier.weight(1f)
                        )
                        PricingPlanCard(
                            title = "Annual",
                            price = "$29.99",
                            period = "$2.49 / mo",
                            badge = "SAVE 50%",
                            selected = selectedPlan == "annual",
                            onClick = { selectedPlan = "annual" },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Button(
                        onClick = {
                            onContinuePlan("Pro subscriptions will be enabled in Play Billing release. Use the Free 1-Hour Fast Pass above!")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.violetGlow,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text(
                            text = if (selectedPlan == "annual") "Continue Annual ($29.99/yr)" else "Continue Monthly ($4.99/mo)",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PricingPlanCard(
    title: String,
    price: String,
    period: String,
    badge: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalSafeNetColors.current
    GlassCard(
        modifier = modifier,
        cornerRadius = 22.dp,
        borderColor = if (selected) ext.cyanGlow else ext.glassBorder,
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (badge != null) {
                Surface(
                    modifier = Modifier.wrapContentWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = ext.cyanGlow.copy(alpha = 0.2f)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = ext.cyanGlow,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
            } else {
                Spacer(modifier = Modifier.height(28.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = price,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1
            )
            Text(
                text = period,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Preview(name = "Premium Dark", showBackground = true, widthDp = 360)
@Composable
private fun PremiumDarkPreview() {
    SafeNetVpnTheme(themeMode = ThemeMode.DARK) {
        PremiumContent(
            prefs = UserPreferences(),
            rewardedReady = true,
            onBack = {},
            onWatchAdClick = {},
            onContinuePlan = {}
        )
    }
}

@Preview(name = "Premium Light", showBackground = true, widthDp = 360)
@Composable
private fun PremiumLightPreview() {
    SafeNetVpnTheme(themeMode = ThemeMode.LIGHT) {
        PremiumContent(
            prefs = UserPreferences(themeMode = ThemeMode.LIGHT),
            rewardedReady = true,
            onBack = {},
            onWatchAdClick = {},
            onContinuePlan = {}
        )
    }
}
