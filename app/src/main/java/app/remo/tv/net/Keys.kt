package app.remo.tv.net

/** Samsung key names (shared by every Wi‑Fi protocol) and their spoken / toast labels. */
object Keys {
    const val POWER = "KEY_POWER"
    const val SOURCE = "KEY_SOURCE"
    const val MUTE = "KEY_MUTE"
    const val MENU = "KEY_MENU"
    const val RETURN = "KEY_RETURN"
    const val HOME = "KEY_HOME"
    const val PLAY = "KEY_PLAY"
    const val PAUSE = "KEY_PAUSE"
    const val TOOLS = "KEY_TOOLS"
    const val UP = "KEY_UP"
    const val DOWN = "KEY_DOWN"
    const val LEFT = "KEY_LEFT"
    const val RIGHT = "KEY_RIGHT"
    const val ENTER = "KEY_ENTER"
    const val VOLUP = "KEY_VOLUP"
    const val VOLDOWN = "KEY_VOLDOWN"
    const val CHUP = "KEY_CHUP"
    const val CHDOWN = "KEY_CHDOWN"
    const val CH_LIST = "KEY_CH_LIST"
    const val GUIDE = "KEY_GUIDE"
    const val INFO = "KEY_INFO"
    const val PLUS100 = "KEY_PLUS100"
    const val PRECH = "KEY_PRECH"
    const val RED = "KEY_RED"
    const val GREEN = "KEY_GREEN"
    const val YELLOW = "KEY_YELLOW"
    const val CYAN = "KEY_CYAN"
    const val REWIND = "KEY_REWIND"
    const val FF = "KEY_FF"
    const val STOP = "KEY_STOP"
    const val REC = "KEY_REC"
    const val TV = "KEY_TV"
    const val HDMI1 = "KEY_HDMI1"
    const val HDMI2 = "KEY_HDMI2"
    const val HDMI3 = "KEY_HDMI3"
    const val HDMI4 = "KEY_HDMI4"
    fun digit(n: Int) = "KEY_$n"

    private val labels = buildMap {
        put(POWER, "Питание"); put(SOURCE, "Источник"); put(MUTE, "Без звука"); put(MENU, "Меню")
        put(RETURN, "Назад"); put(HOME, "Домой"); put(PLAY, "Пуск / пауза"); put(PAUSE, "Пауза")
        put(TOOLS, "Ещё"); put(UP, "Вверх"); put(DOWN, "Вниз"); put(LEFT, "Влево"); put(RIGHT, "Вправо")
        put(ENTER, "OK"); put(VOLUP, "Громкость +"); put(VOLDOWN, "Громкость −"); put(CHUP, "Канал +")
        put(CHDOWN, "Канал −"); put(CH_LIST, "Список каналов"); put(GUIDE, "Телегид"); put(INFO, "Инфо")
        put(PLUS100, "Подканал"); put(PRECH, "Пред. канал"); put(RED, "A"); put(GREEN, "B")
        put(YELLOW, "C"); put(CYAN, "D"); put(REWIND, "Перемотка назад"); put(FF, "Перемотка вперёд")
        put(STOP, "Стоп"); put(REC, "Запись"); put(TV, "ТВ"); put(HDMI1, "HDMI 1"); put(HDMI2, "HDMI 2")
        put(HDMI3, "HDMI 3"); put(HDMI4, "HDMI 4")
        for (d in 0..9) put(digit(d), d.toString())
    }

    fun label(key: String): String = app.remo.tv.util.tr(labels[key] ?: key)

    /** Keys that repeat while held (every 120 ms after a 420 ms delay). */
    val repeating = setOf(UP, DOWN, LEFT, RIGHT, VOLUP, VOLDOWN, CHUP, CHDOWN)
}
