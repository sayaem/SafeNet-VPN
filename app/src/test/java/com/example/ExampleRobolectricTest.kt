package com.example

import android.content.Context
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.example.data.remote.VpnGateCsvParser
import com.example.vpn.engine.OvpnConfigParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("SafeNet VPN", appName)
    }

    @Test
    fun `vpngate csv parser sorts by score and marks fast servers`() {
        val ovpnSample = "client\ndev tun\nproto udp\nremote 203.0.113.10 1195\ncipher AES-256-CBC\n"
        val b64 = Base64.encodeToString(ovpnSample.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val csv = """
            *vpn_servers
            #HostName,IP,Score,Ping,Speed,CountryLong,CountryShort,NumVpnSessions,Uptime,TotalUsers,TotalTraffic,LogType,Operator,Message,OpenVPN_ConfigData_Base64
            vpn-low,198.51.100.2,120000,90,5000000,Japan,JP,10,100000,50,100000,2weeks,Vol,,$b64
            vpn-high,203.0.113.10,950000,22,45000000,Singapore,SG,40,500000,200,900000,2weeks,Vol,,$b64
            *
        """.trimIndent()

        val servers = VpnGateCsvParser.parse(csv)
        assertEquals(2, servers.size)
        assertEquals("203.0.113.10", servers.first().ip)
        assertTrue(servers.first().isFast)

        val parsedOvpn = OvpnConfigParser.parseBase64(b64, "1.1.1.1")
        assertEquals("203.0.113.10", parsedOvpn.remoteHost)
        assertEquals(1195, parsedOvpn.remotePort)
        assertEquals("udp", parsedOvpn.proto)
        assertEquals("AES-256-CBC", parsedOvpn.cipher)
    }
}
