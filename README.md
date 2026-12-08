# SafeNet VPN

One-tap Android VPN built with **Kotlin**, **Jetpack Compose (Material 3)**, **Hilt**, **Room**, **DataStore**, **Retrofit/OkHttp**, **Android VpnService**, and **Google AdMob + UMP Consent**.

---

## Architecture & Key Packages

- `com.example.vpn.engine`: Protocol-agnostic `VpnEngine` interface, `OpenVpnEngine`, `WireGuardEngine` (own-server ready), `OvpnConfigParser`, and `VpnEngineManager`.
- `com.example.vpn.service`: Foreground `SafeNetVpnService` (`VpnService`) with TUN creation, Kill Switch (`allowBypass()` control), Split Tunneling (`addAllowedApplication` / `addDisallowedApplication`), AdGuard DNS (`94.140.14.14` / `94.140.15.15`), persistent notification with live timer and Disconnect action, and `TrafficStats` monitoring.
- `com.example.data`: Room (`SafeNetDatabase`, `ServerDao`, `SessionHistoryDao`, `SpeedTestDao`), DataStore (`UserPreferencesRepository`), VPN Gate CSV API (`https://www.vpngate.net/api/iphone/`), and HTTP Speed Test runner.
- `com.example.ads`: `AdManager` with Google UMP GDPR consent, adaptive banner ads (Server List & Settings only), disconnect interstitial (3-minute cooldown), and rewarded 1-hour Fast Pass.
- `com.example.ui`: Dark-first glassmorphism Material 3 theme (`Poppins` + `Inter`), Navigation Compose type-safe routes, and all 14 screens.

---

## Setup Steps

1. Open the project in Android Studio (AGP 9.x / JDK 17+).
2. Sync Gradle (`gradle/libs.versions.toml` manages all versions).
3. Test AdMob IDs are pre-configured in `com.example.core.Constants` and `AndroidManifest.xml`:
   - App ID: `ca-app-pub-3940256099942544~3347511713`
   - Banner: `ca-app-pub-3940256099942544/9214589741`
   - Interstitial: `ca-app-pub-3940256099942544/1033173712`
   - Rewarded: `ca-app-pub-3940256099942544/5224354917`
   Replace these with your production AdMob IDs before releasing.
4. *(Optional Full Native OpenVPN Binary Integration)*: `SafeNetVpnService` establishes the Android TUN interface, parses VPN Gate `.ovpn` configs, and executes protected OpenVPN control probes. To bundle full GPLv2 native OpenVPN packet encryption (`libopenvpn.so`), import the `ics-openvpn` native module (`schwabe/ics-openvpn`) and forward the TUN file descriptor into `OpenVpnEngine`.

---

## Play Store Readiness

### VpnService Declaration Notes
- `SafeNetVpnService` declares `android:permission="android.permission.BIND_VPN_SERVICE"` and `android:foregroundServiceType="specialUse"` with `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`.
- On Google Play Console (**App Content → VpnService**), explain that `VpnService` is the core functionality of SafeNet VPN, encrypting user traffic to VPN Gate relays and routing DNS through AdGuard DNS for tracker blocking.
- Split Tunneling uses a scoped `<queries>` launcher intent instead of `QUERY_ALL_PACKAGES` to comply with Play Store permission minimization rules.

### Privacy Policy Template
- **Data Stored Locally**: Favorite servers, session duration/traffic totals, speed test history, and app preferences are stored exclusively on-device via Room and DataStore.
- **Public Volunteer Relays**: Users are shown a mandatory disclosure notice before their first connection explaining that VPN Gate servers are volunteer-run and may log metadata.
- **Advertising & Consent**: AdMob is initialized only after Google UMP GDPR consent is obtained.

### Google Play Data Safety Notes
- **Collected by App**: None transmitted to SafeNet servers.
- **Third-Party SDKs**: Google Mobile Ads SDK (Advertising ID, approximate location, app interactions for ad delivery/measurement, controlled via UMP consent).
- **Security Practices**: All API requests (VPN Gate CSV, IP lookup, speed test) use HTTPS (`usesCleartextTraffic="false"`).
