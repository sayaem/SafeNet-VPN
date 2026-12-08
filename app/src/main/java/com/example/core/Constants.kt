package com.example.core

/**
 * Centralized application constants including Google's official AdMob TEST unit IDs,
 * VPN Gate API endpoints, AdGuard DNS addresses, and feature timings.
 */
object Constants {
    // Official Google AdMob TEST Ad Unit IDs (Never replace with production IDs in debug/test builds)
    const val ADMOB_TEST_BANNER_ID = "ca-app-pub-3940256099942544/9214589741"
    const val ADMOB_TEST_INTERSTITIAL_ID = "ca-app-pub-3940256099942544/1033173712"
    const val ADMOB_TEST_REWARDED_ID = "ca-app-pub-3940256099942544/5224354917"

    // Interstitial cooldown: max once every 3 minutes after disconnect
    const val INTERSTITIAL_COOLDOWN_MS = 3L * 60L * 1000L

    // Rewarded Fast-server pass duration: 1 hour
    const val FAST_PASS_DURATION_MS = 60L * 60L * 1000L

    // VPN Gate public server list endpoint
    const val VPN_GATE_BASE_URL = "https://www.vpngate.net/"
    const val PUBLIC_IP_LOOKUP_URL = "https://ipwho.is/"

    // AdGuard DNS & public DNS resolvers
    const val ADGUARD_DNS_PRIMARY = "94.140.14.14"
    const val ADGUARD_DNS_SECONDARY = "94.140.15.15"
    const val ADGUARD_FAMILY_PRIMARY = "94.140.14.15"
    const val ADGUARD_FAMILY_SECONDARY = "94.140.15.16"
    const val CLOUDFLARE_DNS_PRIMARY = "1.1.1.1"
    const val CLOUDFLARE_DNS_SECONDARY = "1.0.0.1"
    const val GOOGLE_DNS_PRIMARY = "8.8.8.8"
    const val GOOGLE_DNS_SECONDARY = "8.8.4.4"

    // Notification channels & actions
    const val VPN_CHANNEL_ID = "safenet_vpn_tunnel_channel"
    const val VPN_NOTIFICATION_ID = 1001
    const val ACTION_VPN_CONNECT = "com.example.action.VPN_CONNECT"
    const val ACTION_VPN_DISCONNECT = "com.example.action.VPN_DISCONNECT"

    // Speed test endpoints (public HTTPS CDN probes)
    const val SPEED_TEST_PING_URL = "https://www.google.com/generate_204"
    const val SPEED_TEST_DOWNLOAD_URL = "https://speed.cloudflare.com/__down?bytes=5000000"
    const val SPEED_TEST_UPLOAD_URL = "https://speed.cloudflare.com/__up"
}
