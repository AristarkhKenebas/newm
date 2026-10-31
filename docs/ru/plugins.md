# Плагины

[English](../en/plugins.md) · **Русский**

Плагин дополняет работающий newm: модуль на панели, результаты в лаунчере, тема, клавиша, жест. Положите файл в
`~/.config/newm/plugins/`, и он заработает; замените, и он перезагрузится; удалите, и он исчезнет вместе со всем,
что добавил. Окна остаются на месте.

| | Lua | Jar (Kotlin, Java) |
|---|---|---|
| Что писать | один файл | небольшой проект |
| Что доступно | таблица `plugin` | всё: любые хуки, весь newm и Caulis |
| Безопасность | **песочница** | **без песочницы** |
| Перезагрузка | при сохранении | при замене jar |

> **Jar-плагин работает с вашими правами и не изолирован.** Он может читать ваши файлы, то, что вы печатаете, и то,
> что на экране, как любая запущенная вами программа. Установить его значит запустить программу: ставьте только то,
> чему доверяете. newm не даёт *сломанному* плагину уронить рабочий стол, но никак не защищает от *вредоносного*.
>
> У Lua-плагина нет файлов, программ (если вы их не разрешили) и Java, и он не может подслушивать клавиши.

## Команды

```
newm cmd plugin list
newm cmd plugin disable <id>     # остаётся выключенным и после перезапуска
newm cmd plugin enable <id>
newm cmd plugin reload [id]
newm cmd <имя> ...               # команда, которую предлагает плагин
```

При заблокированном экране они не отвечают, и сами по себе плагины тогда не запускаются и не останавливаются.
Для клавиши: `"L-F8": "plugin reload"`. Клавиша может называть то, что предлагает плагин, ещё до его запуска:
`plugin run <действие>`, `plugin cmd <имя>`.

## Настройки

```kotlin
plugins {
    disabled = listOf("noisy")
    settings("bar-clock", "format" to "HH:mm")
    allow("my-launcher", "exec")          // этому Lua-плагину можно запускать программы
}
```

То же в `config.json` и `config.lua`: `"plugins": { "disabled": ["noisy"], "settings": { "bar-clock": { "format": "HH:mm" } }, "allow": { "my-launcher": ["exec"] } }`.

| config.kts | config.json, config.lua, config.py | По умолчанию | Что делает |
|---|---|---|---|
| `enabled` | `enabled` | `true` | false: плагины не работают, папки не отслеживаются (нужен перезапуск) |
| `directories` | `directories` | `~/.config/newm/plugins` | где лежат плагины (нужен перезапуск) |
| `disabled` | `disabled` | нет | id, которые остаются выключенными |
| `watch` | `watch` | `true` | следить за папками: горячая перезагрузка (нужен перезапуск) |
| `settleMillis` | `settle_ms` | 300 | столько изменённый файл должен не меняться, прежде чем его прочитают |
| `failuresBeforeDisable` | `failures_before_disable` | 1 | сколько сбоев до выключения плагина |
| `hangReportMillis` | `hang_report_ms` | 2000 | вызов дольше этого попадает в журнал со стеком; 0: никогда (нужен перезапуск) |
| `hangInterruptMillis` | `hang_interrupt_ms` | 5000 | вызову такой длины прерывается поток; 0: никогда (нужен перезапуск) |
| `hangQuarantineMillis` | `hang_quarantine_ms` | 10000 | после вызова такой длины плагин не запустится при следующем старте; 0: никогда (нужен перезапуск) |
| `disableAfterHang` | `disable_after_hang` | `true` | плагин, задержавший рабочий стол, выключается, когда вызов вернётся |
| `leakCheckMillis` | `leak_check_ms` | 30000 | когда после выгрузки проверить, ушли ли его классы из памяти; 0: никогда |
| `maxLeakedGenerations` | `max_leaked_generations` | 8 | при стольких оставшихся в памяти горячая перезагрузка ждёт перезапуска |
| `allowUnsafePermissions` | `allow_unsafe_permissions` | `false` | запускать и файлы, которые могут менять другие |
| `stateFile` | `state_file` | `~/.local/state/newm/plugins.properties` | где хранится сказанное `plugin disable` и зависанием |
| `settings(id, ...)` | `settings` | нет | что сообщается каждому плагину |
| `allow(id, ...)` | `allow` | нет | что можно Lua-плагину вне песочницы: `exec` запускает программы |

Журнал: `newm cmd log plugins 3`, а для одного плагина `newm cmd log plugin-<id> 3`.

## Урок: первый плагин на Lua

Сохраните как `~/.config/newm/plugins/bar-clock.lua`:

```lua
-- id: bar-clock
-- version: 1.0
-- api: newm:0.1
plugin.bar_module("bar-clock", {
  where = "right",
  icon = "schedule",
  every_seconds = 10,
  text = function() return os.date("HH:mm") end,
  on_click = function() plugin.notify(os.date("EEEE, d MMMM")) end,
})
```

Он сразу появится на панели. Измените что-нибудь и сохраните: он запустится заново. Ошибётесь: карточка скажет, что не
так, а плагин будет выключен до следующего сохранения. Готовые примеры каждого вида лежат в
[`examples/plugins/`](../../examples/plugins/README.md).

Есть всё из [плагинов Caulis](https://github.com/AristarkhKenebas/caulis/blob/main/docs/plugins.md) (`plugin.bind`, `plugin.on`,
`plugin.action`, `plugin.command`, `plugin.every`, `plugin.after`, `plugin.run`, `plugin.windows`, `plugin.notify`,
`plugin.get`, `plugin.set` и другие) и части newm:

| Вызов | Что делает |
|---|---|
| `plugin.bar_module(name, { text, icon, where, every_seconds, on_click, on_right, on_middle, on_scroll })` | модуль на панелях; конфигурация может и сама назвать его в `left`, `center`, `right` |
| `plugin.launcher_provider(function(query) ... end)` | результаты: `{ title, comment, icon, kind, value, run }` |
| `plugin.launcher_panel(kind, function(result) ... end)` | панель результатов этого вида (открывается стрелкой вправо): `{ title, subtitle, facts, actions }` |
| `plugin.power_item(label, fn)` | строка в меню питания на панели |
| `plugin.menu(title, { { label, run }, ... })` | меню у указателя, сейчас |
| `plugin.radial_item(label, fn)` | сектор радиального меню |
| `plugin.key_help(keys, what)` | строка в справке по клавишам (Super+/) |
| `plugin.wallpaper(name, glsl)` | живые обои для `background { shader = "name" }` |
| `plugin.swipe(fingers, "up", fn)` | свайп на тачпаде |

Темы доступны только jar-плагинам. `os.date` принимает шаблоны дат Java (`"HH:mm"`, `"EEEE, d MMMM"`).

Каждый вызов возвращает ручку: `handle.remove()`. Всё исчезает само, когда уходит плагин.

Предел: один вызов может идти полсекунды; более долгий, даже внутри `pcall`, выключает плагин.

## Урок: jar-плагин

Скопируйте [`examples/plugins/jar`](../../examples/plugins/jar). `caulis-plugin.properties` говорит, кто он:

```
id = my-plugin
version = 1.0
api = newm:0.1
main = example.ExamplePlugin
depends = other-plugin>=1.0, nice-to-have?
```

`api` значит, для чего он написан. `newm:0.1` требует newm; `caulis:0.1` работает на любом композиторе на Caulis. Плагин
для API, которого в этом newm нет, отклоняется с карточкой, и ничего не ломается.

```kotlin
class ExamplePlugin : NewmPlugin {
    override fun enable(context: PluginContext<NewmPluginApi>) {
        val api = context.api
        api.barModule("example") { text { "привет" }; onClick { toggleOverview() } }
        api.onWindowOpened { window -> context.log.info("открыто ${window.appId}") }
    }
}
```

Соберите и скопируйте jar в папку. Он запустится; скопируйте поверх новый, и он перезагрузится. Что он получает:

- от newm: `barModule`, `launcherProvider`, `launcherPanel`, `powerMenuItem`, `showMenu`, `radialItem`, `keyHelp`, `theme`, `wallpaper`, `swipe` и `layout`, весь newm, как в `config.kts`;
- от Caulis ([список](https://github.com/AristarkhKenebas/caulis/blob/main/docs/plugins.md)): события окон, перехват ввода, клавиши, действия, команды, таймеры, рисунки, виджеты, эффекты, шейдеры, протоколы Wayland.

Для чего-то большего, чем чип на панели: `addWidget` со своим `compose { }`; Compose у него общий с newm.

То, что идёт через `api`, снимается при уходе плагина, а его исключения перехватываются. То, что вы делаете напрямую через
`api.caulis` или `api.layout`, нет: кладите каждый закрываемый объект в `context.scope`.

## Когда что-то идёт не так

- **Он бросил исключение**: выключается, карточка объясняет почему, всё добавленное исчезает. `newm cmd plugin enable <id>` или новый файл пробуют снова.
- **Новый файл не работает**: продолжает работать прежний, с карточкой.
- **Он задерживает newm**: через 2 секунды в журнале его стек, через 5 его потоку приходит прерывание, через 10 это записывается, и при
  следующем старте плагин останется выключенным. Когда вызов вернётся, плагин выключается, с карточкой. **Цикл, который никогда не
  возвращается, изнутри остановить нельзя**: рабочий стол будет стоять, пока newm не убьют, а в следующий раз запустится без этого плагина.
- **После выгрузки он остался в памяти**: через 30 секунд об этом скажет журнал. После восьми таких случаев горячая перезагрузка ждёт перезапуска.

Без плагинов в папке вся система стоит одного потока, ждущего в ядре: ничего на кадр, никаких таймеров.
