package com.tunisianprayertimes.mosqueadmin

import java.net.Inet4Address
import java.net.InetAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneNetworkTest {
    @Test fun aPhoneHotspotCodeGivesItsNameAndPassword() {
        assertEquals(WifiCode("Galaxy A15", "abc;12345"), WifiCode.parse("WIFI:T:WPA;S:Galaxy A15;P:abc\\;12345;H:false;;"))
        assertEquals(WifiCode("Masjid", "12345678"), WifiCode.parse("WIFI:S:Masjid;T:WPA2;P:12345678;;"))
    }

    @Test fun theNetworkAPhoneMakesIsReadBackFromItsCodeAndHasAnEasyPassword() {
        val made = newMosqueNetwork()
        assertTrue(made.ssid.matches(Regex("DIRECT-ms-Masjid-[0-9]{3}")))
        assertTrue(made.password.matches(Regex("[0-9]{8}")))
        assertEquals(made, WifiCode.parse(made.encode()))
        val awkward = WifiCode("a;b:c", "pass;word\\1")
        assertEquals(awkward, WifiCode.parse(awkward.encode()))
    }

    @Test fun codesThatAreNotAWpaHotspotAreRefused() {
        assertNull(WifiCode.parse("WIFI:T:nopass;S:Open;;"))
        assertNull(WifiCode.parse("WIFI:T:WPA;S:Short;P:1234;;"))
        assertNull(WifiCode.parse("mosque-screen://192.168.1.2:8764/v1/a/b"))
    }

    @Test fun aSmallSubnetListsItsOtherAddressesAndKnowsItsOwn() {
        val subnet = Subnet(InetAddress.getByName("192.168.43.1") as Inet4Address, 24, null, null)
        val neighbours = subnet.neighbours()
        assertEquals(253, neighbours.size)
        assertEquals("192.168.43.2", neighbours.first())
        assertEquals("192.168.43.254", neighbours.last())
        assertFalse("192.168.43.1" in neighbours)
        assertTrue(subnet.contains("192.168.43.77"))
        assertFalse(subnet.contains("192.168.44.77"))
        assertTrue(Subnet(InetAddress.getByName("10.0.0.5") as Inet4Address, 16, null, null).neighbours().isEmpty())
    }
}
