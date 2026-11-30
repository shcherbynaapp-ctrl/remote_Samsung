package app.remo.tv.cast

import org.junit.Assert.assertEquals
import org.junit.Test

class TsMuxerTest {
    @Test fun crcOfPatMatchesReference() {
        // Standard PAT for program 1 -> PMT 0x1000; CRC from ffmpeg-produced streams.
        val body = byteArrayOf(0x00, 0xB0.toByte(), 13, 0x00, 0x01, 0xC1.toByte(), 0, 0, 0x00, 0x01, 0xF0.toByte(), 0x00)
        assertEquals(0x2AB104B2, TsMuxer.crc32(body))
    }

    @Test fun packetsAreAlignedAndSynced() {
        val m = TsMuxer()
        for (size in listOf(1, 150, 170, 171, 172, 176, 177, 183, 184, 300, 5000, 100_000)) {
            val out = m.writeFrame(ByteArray(size) { 7 }, 33_333L * size, key = size % 2 == 0)
            assertEquals(0, out.size % 188)
            for (i in out.indices step 188) assertEquals(0x47.toByte(), out[i])
            // payload bytes all made it through
            var payload = 0
            for (i in out.indices step 188) {
                val pid = ((out[i + 1].toInt() and 0x1F) shl 8) or (out[i + 2].toInt() and 0xFF)
                if (pid != 0x100) continue
                val afc = (out[i + 3].toInt() shr 4) and 3
                val start = if (afc == 3) 5 + (out[i + 4].toInt() and 0xFF) else 4
                payload += 188 - start
            }
            assertEquals(14 + 6 + size, payload)
        }
    }
}
