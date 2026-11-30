package app.remo.tv.ir

import app.remo.tv.net.Keys
import org.junit.Assert.assertEquals
import org.junit.Test

class Samsung32Test {
    @Test fun powerPattern() {
        val p = Samsung32.pattern(Samsung32.codes.getValue(Keys.POWER))
        assertEquals(2 + 64 + 2, p.size)
        assertEquals(4500, p[0])
        assertEquals(4500, p[1])
        // E = 1110: first three bits are ones
        assertEquals(1690, p[3]); assertEquals(1690, p[5]); assertEquals(1690, p[7]); assertEquals(560, p[9])
    }
}
