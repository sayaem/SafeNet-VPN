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
    fun `vpngate csv parser filters slow or high ping servers, prefers udp, and tunes ovpn`() {
        val udpOvpn = "client\ndev tun\nproto udp\nremote 203.0.113.10 1195\ncipher AES-256-CBC\n"
        val tcpOvpn = "client\ndev tun\nproto tcp\nremote 198.51.100.2 443\ncipher AES-256-CBC\n"
        val b64Udp = Base64.encodeToString(udpOvpn.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val b64Tcp = Base64.encodeToString(tcpOvpn.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

        val csv = """
            *vpn_servers
            #HostName,IP,Score,Ping,Speed,CountryLong,CountryShort,NumVpnSessions,Uptime,TotalUsers,TotalTraffic,LogType,Operator,Message,OpenVPN_ConfigData_Base64
            vpn-too-slow,198.51.100.99,990000,20,3000000,Japan,JP,5,500000,100,100000,2weeks,Vol,,$b64Udp
            vpn-high-ping,198.51.100.98,990000,350,80000000,Japan,JP,5,500000,100,100000,2weeks,Vol,,$b64Udp
            vpn-tcp,198.51.100.2,900000,35,60000000,Japan,JP,10,400000,100,100000,2weeks,Vol,,$b64Tcp
            vpn-udp,203.0.113.10,950000,22,60000000,Singapore,SG,5,500000,200,900000,2weeks,Vol,,$b64Udp
            *
        """.trimIndent()

        val servers = VpnGateCsvParser.parse(csv)
        assertEquals(2, servers.size)
        assertEquals("203.0.113.10", servers.first().ip)
        assertEquals("UDP", servers.first().protocol)
        assertTrue(servers.first().isFast)

        val parsedOvpn = OvpnConfigParser.parseBase64(b64Udp, "1.1.1.1")
        assertEquals("203.0.113.10", parsedOvpn.remoteHost)
        assertEquals(1195, parsedOvpn.remotePort)
        assertEquals("udp", parsedOvpn.proto)
        assertEquals("AES-256-CBC", parsedOvpn.cipher)
        assertTrue(parsedOvpn.optimizedConfig.contains("tun-mtu 1400"))
        assertTrue(parsedOvpn.optimizedConfig.contains("mssfix 1360"))
        assertTrue(parsedOvpn.optimizedConfig.contains("sndbuf 524288"))
        assertTrue(parsedOvpn.optimizedConfig.contains("rcvbuf 524288"))
    }
}
