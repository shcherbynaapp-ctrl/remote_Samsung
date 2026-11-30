package app.remo.tv.ir

import android.content.Context
import android.hardware.ConsumerIrManager
import app.remo.tv.data.IrCodeSet
import app.remo.tv.net.Keys

/** Samsung32 over the phone's IR blaster: 38 kHz carrier, 4.5 ms header, custom code E0E0. */
class IrRemote(context: Context) {
    private val ir = context.applicationContext.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager

    val available: Boolean get() = runCatching { ir?.hasIrEmitter() == true }.getOrDefault(false)

    fun send(key: String, set: IrCodeSet): Boolean {
        val code = Samsung32.codes[key] ?: return false
        val mgr = ir ?: return false
        val pattern = Samsung32.pattern(code)
        return runCatching {
            mgr.transmit(Samsung32.CARRIER, pattern)
            if (set == IrCodeSet.SAMSUNG32_REPEAT) {
                Thread.sleep(40)
                mgr.transmit(Samsung32.CARRIER, pattern)
            }
            true
        }.getOrDefault(false)
    }
}

object Samsung32 {
    const val CARRIER = 38000
    private const val HDR = 4500
    private const val BIT = 560
    private const val ONE = 1690
    private const val ZERO = 560

    /** Pulse / space durations in microseconds, most significant bit first. */
    fun pattern(code: Long): IntArray {
        val p = ArrayList<Int>(68)
        p += HDR; p += HDR
        for (i in 31 downTo 0) {
            p += BIT
            p += if ((code shr i) and 1L == 1L) ONE else ZERO
        }
        p += BIT
        p += 46_000 // trailing gap before a possible repeat
        return p.toIntArray()
    }

    val codes: Map<String, Long> = mapOf(
        Keys.POWER to 0xE0E040BF, Keys.SOURCE to 0xE0E0807F, Keys.MUTE to 0xE0E0F00F,
        Keys.VOLUP to 0xE0E0E01F, Keys.VOLDOWN to 0xE0E0D02F, Keys.CHUP to 0xE0E048B7,
        Keys.CHDOWN to 0xE0E008F7, Keys.MENU to 0xE0E058A7, Keys.UP to 0xE0E006F9,
        Keys.DOWN to 0xE0E08679, Keys.LEFT to 0xE0E0A659, Keys.RIGHT to 0xE0E046B9,
        Keys.ENTER to 0xE0E016E9, Keys.RETURN to 0xE0E01AE5, Keys.HOME to 0xE0E09E61,
        Keys.INFO to 0xE0E0F807, Keys.TOOLS to 0xE0E0D22D, Keys.GUIDE to 0xE0E0F20D,
        Keys.CH_LIST to 0xE0E0D629, Keys.PRECH to 0xE0E0C837, Keys.PLUS100 to 0xE0E0C43B,
        Keys.RED to 0xE0E036C9, Keys.GREEN to 0xE0E028D7, Keys.YELLOW to 0xE0E0A857,
        Keys.CYAN to 0xE0E06897, Keys.PLAY to 0xE0E0E21D, Keys.PAUSE to 0xE0E052AD,
        Keys.STOP to 0xE0E0629D, Keys.REWIND to 0xE0E0A25D, Keys.FF to 0xE0E012ED,
        Keys.REC to 0xE0E0926D, Keys.TV to 0xE0E0D827,
        Keys.digit(1) to 0xE0E020DF, Keys.digit(2) to 0xE0E0A05F, Keys.digit(3) to 0xE0E0609F,
        Keys.digit(4) to 0xE0E010EF, Keys.digit(5) to 0xE0E0906F, Keys.digit(6) to 0xE0E050AF,
        Keys.digit(7) to 0xE0E030CF, Keys.digit(8) to 0xE0E0B04F, Keys.digit(9) to 0xE0E0708F,
        Keys.digit(0) to 0xE0E08877,
    )
}
