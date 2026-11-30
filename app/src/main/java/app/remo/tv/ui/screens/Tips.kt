package app.remo.tv.ui.screens

import app.remo.tv.ui.components.Tip
import app.remo.tv.ui.theme.RemoIcons

/** Short hints, one at a time per screen. Dismissed ids are remembered; Settings can bring them back. */
object Tips {
    val remote = listOf(
        Tip("remote.hold", "Удерживайте громкость, каналы или стрелки: команда повторяется, пока держите палец.", RemoIcons.Plus),
        Tip("remote.volkeys", "Кнопки громкости на корпусе телефона тоже управляют ТВ, пока открыт пульт.", RemoIcons.Mute),
        Tip("remote.header", "Нажмите на плашку с именем ТВ, чтобы выбрать другой телевизор.", RemoIcons.Tv),
        Tip("remote.text", "Кнопка «Текст» открывает клавиатуру телефона: искать на YouTube так намного быстрее.", RemoIcons.Keyboard),
    )
    val touchArrows = listOf(
        Tip("touch.drag", "Ведите пальцем, не отрывая: каждые полсантиметра пути — ещё один шаг стрелкой.", RemoIcons.Touch),
        Tip("touch.cursor", "В браузере и приложениях с указателем включите «Курсор»: палец двигает стрелку на ТВ.", RemoIcons.Right),
    )
    val touchCursor = listOf(
        Tip("touch.speed", "Курсор слишком быстрый или медленный? Подстройте чувствительность ползунком.", RemoIcons.Gear),
        Tip("touch.accel", "Быстрое движение пальца разгоняет курсор, медленное позволяет попасть точно.", RemoIcons.Touch),
    )
    val numbers = listOf(
        Tip("num.colors", "Цветные кнопки A B C D работают в телетексте и в меню многих приложений.", RemoIcons.Info),
        Tip("num.prev", "«Пред.» возвращает на прошлый канал, а «−» набирает подканал цифрового ТВ.", RemoIcons.Numbers),
    )
    val keyboard = listOf(
        Tip("kbd.field", "Сначала выберите на ТВ поле поиска, затем печатайте здесь.", RemoIcons.Search),
        Tip("kbd.recent", "Отправленные запросы сохраняются: повторите поиск одним касанием.", RemoIcons.Refresh),
    )
    val apps = listOf(
        Tip("apps.pin", "Долгое нажатие на приложение закрепляет его в верхнем ряду.", RemoIcons.Apps),
    )
    val ir = listOf(
        Tip("ir.aim", "Держите телефон верхним торцом к телевизору: ИК-луч узкий, как у обычного пульта.", RemoIcons.Ir),
        Tip("ir.codes", "Если ТВ реагирует не на все кнопки, смените набор кодов в настройках.", RemoIcons.Gear),
    )
}
