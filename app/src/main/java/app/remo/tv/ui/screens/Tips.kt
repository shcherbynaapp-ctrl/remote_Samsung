package app.remo.tv.ui.screens

import app.remo.tv.util.tr

import app.remo.tv.ui.components.Tip
import app.remo.tv.ui.theme.RemoIcons

/** Short hints, one at a time per screen. Dismissed ids are remembered; Settings can bring them back. */
object Tips {
    val remote get() = listOf(
        Tip("remote.hold", tr("Удерживайте громкость, каналы или стрелки: команда повторяется, пока держите палец."), RemoIcons.Plus),
        Tip("remote.volkeys", tr("Кнопки громкости на корпусе телефона тоже управляют ТВ, пока открыт пульт."), RemoIcons.Mute),
        Tip("remote.header", tr("Нажмите на плашку с именем ТВ, чтобы выбрать другой телевизор."), RemoIcons.Tv),
        Tip("remote.text", tr("Кнопка «Текст» открывает клавиатуру телефона: искать на YouTube так намного быстрее."), RemoIcons.Keyboard),
    )
    val touchArrows get() = listOf(
        Tip("touch.drag", tr("Ведите пальцем, не отрывая: каждые полсантиметра пути — ещё один шаг стрелкой."), RemoIcons.Touch),
        Tip("touch.cursor", tr("В браузере и приложениях с указателем включите «Курсор»: палец двигает стрелку на ТВ."), RemoIcons.Right),
    )
    val touchCursor get() = listOf(
        Tip("touch.speed", tr("Курсор слишком быстрый или медленный? Подстройте чувствительность ползунком."), RemoIcons.Gear),
        Tip("touch.accel", tr("Быстрое движение пальца разгоняет курсор, медленное позволяет попасть точно."), RemoIcons.Touch),
    )
    val numbers get() = listOf(
        Tip("num.colors", tr("Цветные кнопки A B C D работают в телетексте и в меню многих приложений."), RemoIcons.Info),
        Tip("num.prev", tr("«Пред.» возвращает на прошлый канал, а «−» набирает подканал цифрового ТВ."), RemoIcons.Numbers),
    )
    val keyboard get() = listOf(
        Tip("kbd.field", tr("Сначала выберите на ТВ поле поиска, затем печатайте здесь."), RemoIcons.Search),
        Tip("kbd.recent", tr("Отправленные запросы сохраняются: повторите поиск одним касанием."), RemoIcons.Refresh),
    )
    val apps get() = listOf(
        Tip("apps.pin", tr("Долгое нажатие на приложение закрепляет его в верхнем ряду."), RemoIcons.Apps),
    )
    val ir get() = listOf(
        Tip("ir.aim", tr("Держите телефон верхним торцом к телевизору: ИК-луч узкий, как у обычного пульта."), RemoIcons.Ir),
        Tip("ir.codes", tr("Если ТВ реагирует не на все кнопки, смените набор кодов в настройках."), RemoIcons.Gear),
    )
}
