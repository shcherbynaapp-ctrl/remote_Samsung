package app.remo.tv.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** The icon set from the design: 24×24, 1.8 stroke, round caps. Tinted by Icon(). */
object RemoIcons {
    private class P(val d: String, val fill: Boolean = false, val stroke: Boolean = true)

    private fun s(d: String) = P(d)
    private fun f(d: String) = P(d, fill = true, stroke = false)
    private fun fs(d: String) = P(d, fill = true, stroke = true)

    private fun n(v: Float): String = if (v == v.toInt().toFloat()) v.toInt().toString() else v.toString()

    private fun rr(x: Float, y: Float, w: Float, h: Float, r: Float): String =
        "M${n(x + r)} ${n(y)}H${n(x + w - r)}A${n(r)} ${n(r)} 0 0 1 ${n(x + w)} ${n(y + r)}" +
            "V${n(y + h - r)}A${n(r)} ${n(r)} 0 0 1 ${n(x + w - r)} ${n(y + h)}H${n(x + r)}" +
            "A${n(r)} ${n(r)} 0 0 1 ${n(x)} ${n(y + h - r)}V${n(y + r)}A${n(r)} ${n(r)} 0 0 1 ${n(x + r)} ${n(y)}Z"

    private fun c(cx: Float, cy: Float, r: Float): String =
        "M${n(cx - r)} ${n(cy)}A${n(r)} ${n(r)} 0 1 0 ${n(cx + r)} ${n(cy)}A${n(r)} ${n(r)} 0 1 0 ${n(cx - r)} ${n(cy)}Z"

    private fun icon(name: String, vararg paths: P): ImageVector {
        val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        for (p in paths) {
            b.addPath(
                pathData = addPathNodes(p.d),
                fill = if (p.fill) SolidColor(Color.Black) else null,
                stroke = if (p.stroke) SolidColor(Color.Black) else null,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return b.build()
    }

    val Power = icon("power", s("M12 3v8"), s("M6.3 6.8a8 8 0 1 0 11.4 0"))
    val Home = icon("home", s("M4 10.5L12 4l8 6.5V19a1 1 0 0 1-1 1h-4.5v-5.5h-5V20H5a1 1 0 0 1-1-1z"))
    val Back = icon("back", s("M9 14L4 9l5-5"), s("M4 9h10.5a5.5 5.5 0 0 1 0 11H12"))
    val Dots = icon("dots", f(c(5.5f, 12f, 1.6f)), f(c(12f, 12f, 1.6f)), f(c(18.5f, 12f, 1.6f)))
    val Source = icon("source", s(rr(3f, 4f, 18f, 13f, 2.5f)), s("M8.5 21h7"), s("M7 10.5h7M11 7.5l3 3l-3 3"))
    val Mute = icon("mute", s("M4 9.5v5h3.5L12 19V5L7.5 9.5z"), s("M16 9.5l5 5M21 9.5l-5 5"))
    val Plus = icon("plus", s("M12 5v14M5 12h14"))
    val Minus = icon("minus", s("M5 12h14"))
    val Up = icon("up", s("M6 15l6-6l6 6"))
    val Down = icon("down", s("M6 9l6 6l6-6"))
    val Left = icon("left", s("M15 6l-6 6l6 6"))
    val Right = icon("right", s("M9 6l6 6l-6 6"))
    val ChevronDown = icon("chevD", s("M7 10l5 5l5-5"))
    val ChevronRight = icon("chevR", s("M10 7l5 5l-5 5"))
    val Gear = icon(
        "gear", s(c(12f, 12f, 3f)),
        s("M12 2.8v2.4M12 18.8v2.4M2.8 12h2.4M18.8 12h2.4M5.5 5.5l1.7 1.7M16.8 16.8l1.7 1.7M5.5 18.5l1.7-1.7M16.8 7.2l1.7-1.7"),
    )
    val Wifi = icon(
        "wifi", s("M2.5 9a14 14 0 0 1 19 0"), s("M5.5 12.5a9.5 9.5 0 0 1 13 0"), s("M8.8 16a5 5 0 0 1 6.4 0"),
        fs(c(12f, 19.3f, 1f)),
    )
    val WifiOff = icon(
        "wifioff", s("M2.5 9a14 14 0 0 1 19 0"), s("M5.5 12.5a9.5 9.5 0 0 1 13 0"), s("M8.8 16a5 5 0 0 1 6.4 0"),
        s("M3 3l18 18"),
    )
    val Ir = icon(
        "ir", s(c(5f, 12f, 2f)), s("M10 8.5a5 5 0 0 1 0 7"), s("M13.5 6a9 9 0 0 1 0 12"), s("M17 3.5a13 13 0 0 1 0 17"),
    )
    val Tv = icon("tv", s(rr(2.5f, 4.5f, 19f, 13f, 2.5f)), s("M8 20.5h8"))
    val Search = icon("search", s(c(11f, 11f, 6.5f)), s("M20 20l-4.2-4.2"))
    val Keyboard = icon("kbd", s(rr(2.5f, 6f, 19f, 12f, 2.5f)), s("M6.5 10h.01M10 10h.01M14 10h.01M17.5 10h.01M8 14h8"))
    val Apps = icon(
        "apps", s(rr(4f, 4f, 7f, 7f, 2f)), s(rr(13f, 4f, 7f, 7f, 2f)), s(rr(4f, 13f, 7f, 7f, 2f)), s(rr(13f, 13f, 7f, 7f, 2f)),
    )
    val Touch = icon(
        "touch", s(rr(3.5f, 3.5f, 17f, 17f, 5f)), s(c(12f, 12f, 2.6f)), s("M12 6.5v1M12 16.5v1M6.5 12h1M16.5 12h1"),
    )
    val Numbers = icon(
        "num",
        *listOf(6f, 12f, 18f).flatMap { y -> listOf(6f, 12f, 18f).map { x -> f(c(x, y, 1.6f)) } }.toTypedArray(),
    )
    val Remote = icon("remote", s(rr(7f, 2.5f, 10f, 19f, 5f)), s(c(12f, 8.5f, 2.3f)), s("M10 14.5h4M10 17.5h4"))
    val PlayPause = icon("pp", fs("M4 6v12l8-6z"), s("M15 6v12M19.5 6v12"))
    val Play = icon("play", fs("M7 4.8v14.4L19 12z"))
    val FastForward = icon("ff", f("M3.5 6.5v11L11 12zM12 6.5v11l7.5-5.5z"))
    val Rewind = icon("rew", f("M20.5 6.5v11L13 12zM12 6.5v11L4.5 12z"))
    val Stop = icon("stop", f(rr(6f, 6f, 12f, 12f, 2.5f)))
    val Record = icon("rec", f(c(12f, 12f, 6f)))
    val Check = icon("check", s("M5 12.5l4.5 4.5L19 7.5"))
    val Close = icon("x", s("M6 6l12 12M18 6L6 18"))
    val Lock = icon("lock", s(rr(5f, 10.5f, 14f, 10f, 2.5f)), s("M8 10.5V7a4 4 0 0 1 8 0v3.5"))
    val Refresh = icon("refresh", s("M20 11.5a8 8 0 1 1-2.4-5.7"), s("M20 4v5h-5"))
    val Cast = icon("cast", s("M3 8V7a2.5 2.5 0 0 1 2.5-2.5h13A2.5 2.5 0 0 1 21 7v10a2.5 2.5 0 0 1-2.5 2.5H14"), s("M3 12a7.5 7.5 0 0 1 7.5 7.5M3 15.8a3.7 3.7 0 0 1 3.7 3.7"), f(c(3.6f, 19.4f, 1.2f)))
    val Photo = icon("photo", s(rr(3f, 4.5f, 18f, 15f, 3f)), s("M3.5 16.5l5-5 4 4 2.5-2.5 5.5 5.5"), s(c(15.5f, 9f, 1.6f)))
    val Phone = icon("phone", s(rr(6.5f, 2.5f, 11f, 19f, 3f)), s("M10.5 18.5h3"))
    val Sparkle = icon("sparkle", s("M12 3l1.9 5.6L19.5 10.5l-5.6 1.9L12 18l-1.9-5.6L4.5 10.5l5.6-1.9z"), s("M19 15.5l.7 1.8 1.8.7-1.8.7-.7 1.8-.7-1.8-1.8-.7 1.8-.7z"))
    val Gesture = icon("gesture", s("M9 11V5.5a1.5 1.5 0 0 1 3 0V11"), s("M12 10V8.5a1.5 1.5 0 0 1 3 0V11"), s("M15 10.5a1.5 1.5 0 0 1 3 0v3.5a6.5 6.5 0 0 1-6.5 6.5h-.6a6 6 0 0 1-4.6-2.2L4 15.5a1.6 1.6 0 0 1 2.4-2.1L9 15.5"))
    val Globe = icon("globe", s(c(12f, 12f, 9f)), s("M3 12h18M12 3a13 13 0 0 1 0 18M12 3a13 13 0 0 0 0 18"))
    val Info = icon("info", s(c(12f, 12f, 9f)), s("M12 11v5.5M12 7.8h.01"))
    val Channels = icon("list", s("M9 6.5h11M9 12h11M9 17.5h11M4.5 6.5h.01M4.5 12h.01M4.5 17.5h.01"))
    val Guide = icon("guide", s(rr(3f, 4.5f, 18f, 15f, 2.5f)), s("M3 9.5h18M9 9.5v10"))
    val Bolt = icon("bolt", s("M13 2.5L4.5 13.5H11l-1 8l8.5-11H12z"))
    val Backspace = icon(
        "bs", s("M9 5h10.5a1.5 1.5 0 0 1 1.5 1.5v11a1.5 1.5 0 0 1-1.5 1.5H9l-6-7z"), s("M12 9.5l5 5M17 9.5l-5 5"),
    )
    val Enter = icon("enter", s("M19 5v7a3 3 0 0 1-3 3H5"), s("M9 11l-4 4l4 4"))
    val Clipboard = icon(
        "clip", s(rr(8f, 3f, 8f, 4f, 1f)),
        s("M8 5H6.5A2.5 2.5 0 0 0 4 7.5v11A2.5 2.5 0 0 0 6.5 21h11a2.5 2.5 0 0 0 2.5-2.5v-11A2.5 2.5 0 0 0 17.5 5H16"),
    )
    val Send = icon("send", s("M4 12L20 4l-4 16l-4-7z"), s("M12 13l8-9"))
    val Shield = icon("shield", s("M12 3L4.5 6v6c0 4.5 3.2 7.7 7.5 9c4.3-1.3 7.5-4.5 7.5-9V6z"), s("M9 12l2.2 2.2L15.5 10"))
    val Bell = icon("bell", s("M6 16V11a6 6 0 0 1 12 0v5l1.5 2h-15z"), s("M10 20.5a2 2 0 0 0 4 0"))
    val Ban = icon("ban", s(c(12f, 12f, 8.5f)), s("M6 6l12 12"))
    val Edit = icon("edit", s("M4 20h4L19 9l-4-4L4 16z"))
}
