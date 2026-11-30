package app.remo.tv.cast

import java.io.ByteArrayOutputStream

/**
 * Minimal MPEG-TS muxer for one H.264 video stream (Annex-B access units in, 188-byte packets out).
 * PAT and PMT are repeated before every keyframe so a TV can join the live stream at any keyframe.
 */
class TsMuxer {
    private val cc = IntArray(0x2000)
    private val videoPid = 0x100
    private val pmtPid = 0x1000

    fun writeFrame(annexB: ByteArray, ptsUs: Long, key: Boolean): ByteArray {
        val out = ByteArrayOutputStream(annexB.size + annexB.size / 180 * 4 + 1024)
        if (key) { out.write(pat()); out.write(pmt()) }
        val clock = ptsUs * 90 / 1000
        val pts = clock + 63_000 // 0.7 s ahead of PCR gives the TV's buffer room
        val aud = byteArrayOf(0, 0, 0, 1, 0x09, 0xF0.toByte())
        val pesHeader = byteArrayOf(
            0, 0, 1, 0xE0.toByte(), 0, 0, // stream id video, unbounded length
            0x80.toByte(), 0x80.toByte(), 5,
            (0x21 or ((pts shr 29).toInt() and 0x0E)).toByte(),
            (pts shr 22).toByte(), ((pts shr 14).toInt() or 1).toByte(),
            (pts shr 7).toByte(), ((pts shl 1).toInt() or 1).toByte(),
        )
        val payload = pesHeader + aud + annexB
        var off = 0
        var first = true
        while (off < payload.size) {
            val pkt = ByteArray(188) { 0xFF.toByte() }
            pkt[0] = 0x47
            pkt[1] = ((if (first) 0x40 else 0) or (videoPid shr 8)).toByte()
            pkt[2] = videoPid.toByte()
            val counter = cc[videoPid]; cc[videoPid] = (counter + 1) and 0x0F
            var pos = 4
            val adapt = ByteArrayOutputStream()
            if (first) {
                // adaptation: flags + PCR
                adapt.write((if (key) 0x40 else 0) or 0x10)
                val base = clock
                adapt.write((base shr 25).toInt()); adapt.write((base shr 17).toInt()); adapt.write((base shr 9).toInt())
                adapt.write((base shr 1).toInt()); adapt.write((((base and 1) shl 7).toInt() or 0x7E)); adapt.write(0)
            }
            val remainingPayload = payload.size - off
            var adaptLen = if (first) adapt.size() else -1 // -1: no adaptation field
            val room = 184 - (if (adaptLen >= 0) adaptLen + 1 else 0)
            if (remainingPayload < room) {
                // stuff the adaptation field so the packet is exactly 188 bytes
                val need = 184 - remainingPayload // bytes for length byte + adaptation
                if (adaptLen < 0) { adaptLen = need - 1; if (adaptLen > 0) { adapt.write(0); } }
                else adaptLen = need - 1
            }
            if (adaptLen >= 0) {
                pkt[3] = (0x30 or counter).toByte()
                pkt[pos++] = adaptLen.toByte()
                val a = adapt.toByteArray()
                System.arraycopy(a, 0, pkt, pos, minOf(a.size, adaptLen))
                pos += adaptLen // remaining stays 0xFF stuffing
            } else {
                pkt[3] = (0x10 or counter).toByte()
            }
            val n = minOf(188 - pos, remainingPayload)
            System.arraycopy(payload, off, pkt, pos, n)
            off += n
            out.write(pkt)
            first = false
        }
        return out.toByteArray()
    }

    private fun section(pid: Int, body: ByteArray): ByteArray {
        val crc = crc32(body)
        val sec = body + byteArrayOf((crc shr 24).toByte(), (crc shr 16).toByte(), (crc shr 8).toByte(), crc.toByte())
        val pkt = ByteArray(188) { 0xFF.toByte() }
        pkt[0] = 0x47; pkt[1] = (0x40 or (pid shr 8)).toByte(); pkt[2] = pid.toByte()
        val counter = cc[pid]; cc[pid] = (counter + 1) and 0x0F
        pkt[3] = (0x10 or counter).toByte()
        pkt[4] = 0 // pointer field
        System.arraycopy(sec, 0, pkt, 5, sec.size)
        return pkt
    }

    private fun pat(): ByteArray = section(0, byteArrayOf(
        0x00, 0xB0.toByte(), 13, 0x00, 0x01, 0xC1.toByte(), 0, 0,
        0x00, 0x01, (0xE0 or (pmtPid shr 8)).toByte(), pmtPid.toByte(),
    ))

    private fun pmt(): ByteArray = section(pmtPid, byteArrayOf(
        0x02, 0xB0.toByte(), 18, 0x00, 0x01, 0xC1.toByte(), 0, 0,
        (0xE0 or (videoPid shr 8)).toByte(), videoPid.toByte(), 0xF0.toByte(), 0,
        0x1B, (0xE0 or (videoPid shr 8)).toByte(), videoPid.toByte(), 0xF0.toByte(), 0,
    ))

    companion object {
        fun crc32(data: ByteArray): Int {
            var crc = -1
            for (b in data) {
                crc = crc xor ((b.toInt() and 0xFF) shl 24)
                repeat(8) { crc = if (crc and 0x80000000.toInt() != 0) (crc shl 1) xor 0x04C11DB7 else crc shl 1 }
            }
            return crc
        }
    }
}
