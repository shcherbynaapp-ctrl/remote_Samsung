package app.remo.tv.net

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WakeOnLanTest {
    @Test fun parsesMac() {
        assertArrayEquals(
            byteArrayOf(0x28, 0x39, 0x5E, 0x01, 0xAB.toByte(), 0xCD.toByte()),
            WakeOnLan.parseMac("28:39:5e:01:ab:cd"),
        )
        assertNull(WakeOnLan.parseMac("nope"))
    }

    @Test fun magicPacketLayout() {
        val mac = WakeOnLan.parseMac("28-39-5E-01-AB-CD")!!
        val p = WakeOnLan.magicPacket(mac)
        assertEquals(102, p.size)
        assertEquals(0xFF.toByte(), p[5])
        assertEquals(0x28.toByte(), p[6])
        assertEquals(0xCD.toByte(), p[101])
    }
}
