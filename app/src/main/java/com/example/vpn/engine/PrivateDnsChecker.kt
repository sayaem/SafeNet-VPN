package com.example.vpn.engine

import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import android.provider.Settings
import com.example.domain.model.PrivateDnsInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Inspects Android ConnectivityManager LinkProperties to detect strict Private DNS
 * ("Private DNS provider hostname") that can break VPN DNS routing.
 */
@Singleton
class PrivateDnsChecker @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun checkPrivateDns(): PrivateDnsInfo {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val activeNetwork = cm?.activeNetwork
            val linkProperties = activeNetwork?.let { cm.getLinkProperties(it) }
            if (linkProperties != null && linkProperties.isPrivateDnsActive) {
                val host = linkProperties.privateDnsServerName
                if (!host.isNullOrBlank()) {
                    return PrivateDnsInfo(isStrictMode = true, serverName = host)
                }
            }
        }

        val mode = runCatching {
            Settings.Global.getString(context.contentResolver, "private_dns_mode")
        }.getOrNull()
        val specifier = runCatching {
            Settings.Global.getString(context.contentResolver, "private_dns_specifier")
        }.getOrNull()

        return if (mode == "hostname" && !specifier.isNullOrBlank()) {
            PrivateDnsInfo(isStrictMode = true, serverName = specifier)
        } else {
            PrivateDnsInfo(isStrictMode = false, serverName = null)
        }
    }
}
