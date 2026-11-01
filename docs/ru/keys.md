# Клавиши

[English](../en/keys.md) · **Русский**

## Первая: закрывать окно по Super+Backspace

Добавьте эту строку в `~/.config/newm/config.kts` (куда угодно или внутрь `keys { }`) и сохраните:

```kotlin
bind("Super+Backspace", "close-window")
```

Всё: newm применит это сразу. Logo+/ покажет её среди других клавиш, а `newm cmd keys`
перечислит все назначенные клавиши.

## Как записывать клавиши

Клавиша записывается так, как вы её называете: модификаторы, потом клавиша, через `+`.

```kotlin
bind("Super+Return", "terminal")
bind("Super+Shift+Q", "close-window")
bind("Ctrl+Alt+T", "launch", "foot")
bind("Print", "screenshot")
bind("Super", "overview")              // одна нажатая Super
bind("Super+A Super+B", "launch", "firefox")   // последовательность: Super+A, потом Super+B
```

- **Модификаторы** (регистр не важен): `Super` (а также `Logo`, `Win`, `Mod`, `Meta`), `Ctrl`
  (а также `Control`), `Alt`, `Shift`. Порядок не важен.
- **Клавиши** (регистр не важен): буква или цифра, `Return` (`Enter`), `Space`, `Tab`,
  `Escape` (`Esc`), `Backspace`, `Delete`, `Insert`, `Home`, `End`, `PageUp`, `PageDown`,
  `Left`, `Right`, `Up`, `Down`, `F1` … `F35`, `Print`, `Minus` (`-`), `Equal` (`=`), `Plus`
  (`Super++`), `Comma`, `Period`, `Slash`, `Backslash`, `Grave`, `Semicolon`, `Apostrophe`,
  `BracketLeft`, `BracketRight`, `Menu` и клавиши ноутбука: `VolumeUp`, `VolumeDown`, `Mute`,
  `MicMute`, `BrightnessUp`, `BrightnessDown`, `Play`, `NextSong`, `PreviousSong`. Любое имя
  xkb, начинающееся с `XF86` (`XF86Calculator`), тоже работает.
- Клавиши не зависят от раскладки: Super+Q — это Super+Q и на русской раскладке.
- Клавиши ноутбука (`XF86...`) работают и на экране блокировки.

Клавиша, которую newm не может прочитать, показывается на экране со своей строкой и с тем,
что могло иметься в виду: `config.kts:42: "Super+Bakspace": no key is called "Bakspace" (did you mean BackSpace?)`.

Прежняя запись newm работает как раньше: `"L-q"` — Super+Q, `"L-S-h"` — Super+Shift+H,
`"L-"` — одна нажатая Super, `"C-A-t"` — Ctrl+Alt+T.

## Действия

`bind(клавиша, действие, аргументы...)`; слова для подсказки по клавишам (Logo+/) берутся из
действия или ваши: `bind("Super+B", "launch", "firefox", description = "Firefox")`.

| Действие | Принимает | Что делает |
|---|---|---|
| `close-window` |  | закрыть окно |
| `terminal` |  | открыть терминал |
| `launch` | `command` | запустить программу (команду) |
| `launcher` |  | найти и запустить программу (лаунчер) |
| `focus-left` |  | окно слева |
| `focus-right` |  | окно справа |
| `focus-up` |  | окно выше |
| `focus-down` |  | окно ниже |
| `recent-window` |  | назад к прежнему окну, где бы оно ни было; ещё раз с зажатым модификатором: дальше назад |
| `next-window` |  | следующее окно |
| `previous-window` |  | предыдущее окно |
| `go-to-window` | `number` | окно номер n (по порядку) |
| `next-in-stack` |  | следующее окно стопки |
| `overview` |  | все окна (обзор) |
| `zoom-out` |  | отдалить (видеть больше) |
| `zoom-in` |  | приблизить (видеть меньше) |
| `go-to-digit` | `number` | Wall number n (or screen, as walls { digits } says) |
| `window-to-digit` | `number` | Window onto wall number n (or screen) |
| `go-to-wall` | `number` | Wall number n |
| `window-to-wall` | `number` | Window onto wall number n, the wall along |
| `window-to-wall-silent` | `number` | Window onto wall number n, staying here |
| `wall-here` | `number` | Wall number n onto this monitor |
| `next-wall` |  | Next wall |
| `previous-wall` |  | Previous wall |
| `go-to-screen` | `number` | Screen number n of this wall |
| `window-to-screen` | `number` | Window onto screen number n of this wall |
| `focus-column-left` |  | Column to the left |
| `focus-column-right` |  | Column to the right |
| `focus-column-first` |  | First column |
| `focus-column-last` |  | Last column |
| `focus-window-up` |  | Window above in the column |
| `focus-window-down` |  | Window below in the column |
| `move-column-left` |  | Move the column left |
| `move-column-right` |  | Move the column right |
| `move-column-to-first` |  | Move the column to the start |
| `move-column-to-last` |  | Move the column to the end |
| `move-window-in-column-up` |  | Move the window up in its column |
| `move-window-in-column-down` |  | Move the window down in its column |
| `consume-into-column` |  | The next column's window into this column |
| `expel-from-column` |  | The column's last window into a column of its own |
| `consume-or-expel-left` |  | The window into the column to the left, or out of its column |
| `consume-or-expel-right` |  | The window into the column to the right, or out of its column |
| `next-column-width` |  | Next width of the column |
| `previous-column-width` |  | Previous width of the column |
| `next-window-height` |  | Next height of the window |
| `reset-window-height` |  | The window's usual height |
| `column-width` | `-10%` | Change the column's width |
| `window-height` | `-10%` | Change the window's height |
| `maximize-column` |  | The column on the whole width, and back |
| `expand-column` |  | The column takes the free room |
| `center-column` |  | The column in the middle |
| `center-visible-columns` |  | The columns in view in the middle |
| `column-to-wall-down` |  | The window onto the wall below |
| `column-to-wall-up` |  | The window onto the wall above |
| `move-wall-down` |  | This wall further down |
| `move-wall-up` |  | This wall further up |
| `fit-window` |  | окно во весь экран (масштаб) |
| `maximize-window` |  | окно на весь свой экран, панель видна, и обратно |
| `side-by-side` |  | два окна рядом и обратно |
| `move-window-left` |  | сдвинуть окно влево |
| `move-window-right` |  | сдвинуть окно вправо |
| `move-window-up` |  | сдвинуть окно вверх |
| `move-window-down` |  | сдвинуть окно вниз |
| `next-screen` |  | следующий экран |
| `previous-screen` |  | предыдущий экран |
| `window-to-next-screen` |  | окно на следующий экран |
| `window-to-previous-screen` |  | окно на предыдущий экран |
| `swap-on-screen` |  | окно меняется местами со следующим на своём экране |
| `promote-to-master` |  | окно становится главным на экране |
| `next-layout` | `[name]` | следующая раскладка экрана |
| `even-windows` |  | окна экрана ровными долями |
| `window-narrower` |  | окно уже |
| `window-wider` |  | окно шире |
| `window-shorter` |  | окно ниже ростом |
| `window-taller` |  | окно выше ростом |
| `fullscreen` |  | полный экран и обратно |
| `float` |  | плавающее и обратно |
| `swallow` |  | спрятать терминал в фокусе за запущенную из него программу |
| `next-monitor` |  | следующий монитор |
| `previous-monitor` |  | предыдущий монитор |
| `window-to-next-monitor` |  | окно на следующий монитор |
| `window-to-previous-monitor` |  | окно на предыдущий монитор |
| `focus-monitor-left` |  | монитор слева |
| `focus-monitor-right` |  | монитор справа |
| `focus-monitor-up` |  | монитор сверху |
| `focus-monitor-down` |  | монитор снизу |
| `window-to-monitor-left` |  | окно на монитор слева (размер сохраняется) |
| `window-to-monitor-right` |  | окно на монитор справа |
| `window-to-monitor-up` |  | окно на монитор сверху |
| `window-to-monitor-down` |  | окно на монитор снизу |
| `special-workspace` | `[name]` | особое рабочее пространство и обратно |
| `to-special-workspace` | `[name]` | окно в особое рабочее пространство |
| `from-special-workspace` |  | окно обратно на стену |
| `clipboard` |  | история буфера обмена |
| `screenshot` |  | снимок экрана: выбрать |
| `screenshot-screen` |  | снимок экрана целиком |
| `screenshot-window` |  | снимок окна |
| `next-keyboard-layout` |  | следующая раскладка клавиатуры |
| `key-help` |  | подсказка по клавишам |
| `radial-menu` |  | круговое меню у указателя ([страница о мыши](mouse.md)) |
| `lock` |  | заблокировать экран |
| `task-manager` |  | диспетчер задач |
| `focus-timer` |  | таймер фокуса: запустить или остановить |
| `reload` |  | перечитать конфигурацию |
| `logout` |  | выйти |
| `caulis` | `action` | действие Caulis (volume +5, brightness -5, mic-mute) |

`unbind("Super+S")` убирает клавишу (из шаблона, если она вам не нужна); новое назначение
клавиши заменяет прежнее.

## Клавиши по пальцам

Super зажат; добавка говорит, *что* делаем, клавиша говорит, *куда*:

| С Super | Что |
|---|---|
| только направление | идти |
| + Shift | нести окно с собой |
| + Ctrl | менять его размер (с цифрой: отправить окно туда, самому остаться) |
| + Alt | монитор (стрелки) или стена на этот монитор (цифра) |
| + Shift + Ctrl | нести окно на монитор |

Одна левая рука, правая на мыши:

| Клавиши | Что |
|---|---|
| Super коротко | все окна сразу |
| Super+1..5, с Shift, с Ctrl | стена; туда с окном; окно туда, вы остаётесь |
| Super+Tab, Alt+Tab | назад к прежнему окну, где бы оно ни было; держите модификатор и нажмите ещё, чтобы дальше |
| Super+Shift+Tab | окна по очереди, назад |
| Super+Q, Alt+F4 | закрыть |
| Super+T (или Return) | терминал |
| Super+D, Super+E, Super+B | найти программу, файлы, браузер |
| Super+F | полный экран |
| Super+Z | окно на весь свой экран, панель видна |
| Super+S | следующая раскладка экрана |
| Super+V, Super+Shift+V | история буфера; плавающее |
| Super+Space | следующая раскладка клавиатуры |
| Super+Shift+S, Print | снимок экрана |

Обе руки:

| Клавиши | Что |
|---|---|
| Super+H J K L или стрелки | окно в ту сторону; за последним пустой экран (новое окно откроется там) |
| то же с Shift | окно меняется местами на своём экране; на краю переходит на экран в ту сторону |
| то же с Ctrl | уже, выше, ниже, шире, в пределах экрана |
| Super+Ctrl+Equal | окна экрана снова ровными долями |
| Super+Alt+стрелки, Super+Shift+Ctrl+стрелки | монитор в ту сторону; окно на него |
| Super+BracketLeft, BracketRight, с Shift | прежняя и следующая стена; окно туда |
| Super+6..0 | стены с 6 по 10 |
| Super+Alt+цифра | та стена на этот монитор |
| Super+PageUp, PageDown, с Shift | экраны по порядку чтения; окно туда |
| Super+Ctrl+Return | окно становится главным на экране |
| Super+Minus, Equal (U, N) | видно больше, видно меньше |
| Super+Shift+F | вид ровно на экран окна |
| Super+Slash | все клавиши |
| Super+Grave, с Shift, с Ctrl | особое пространство; окно туда; окно обратно |

Почему нет клавиш с Alt и Shift вместе: эта пара по умолчанию переключает раскладку клавиатуры. Если у вас
`keyboard { options = "grp:win_space_toggle" }`, снимите `next-keyboard-layout` с Super+Space
(`unbind("Super+Space")`), иначе раскладка переключится дважды.

Клавиши экранов вне этих таблиц: `swap-on-screen` без клавиши (то же делают Super+Shift+стрелки).

Несколько мониторов (у каждого своя стена): Super+Alt+стрелки `focus-monitor-left` ...
(фокус получает монитор в этом направлении: окно, которое там было в фокусе последним; на
пустом — клавиши никому, новое окно откроется там), Super+Shift+Ctrl+стрелки
`window-to-monitor-left` ... (окно переходит на монитор в этом направлении и сохраняет размер:
на стене newm — свои клетки, на экранах — место на экране рядом с окном, бывшим там в фокусе
последним; полноэкранное окно сначала выходит из полноэкранного режима; его диалоги идут
следом). С одним монитором ничего не делают.

Особые столы по имени — музыкальный плеер живёт в "music", Super+M показывает и прячет его:

```kotlin
windowRule { appId("spotify"); specialWorkspace = "music" }   // Spotify всегда открывается там, скрытым
bind("Super+M", "special-workspace", "music")                 // показать "music" и спрятать снова
bind("Super+Shift+M", "to-special-workspace", "music")        // окно в фокусе — в "music"
bind("Super+Ctrl+M", "from-special-workspace")                // окно в фокусе — обратно на стену
```

(Подробнее — в [Все настройки](settings.md#specialworkspace-).)

## Со своим кодом

Всё, что умеет newm, как раньше — клавиша, её слова для подсказки и Kotlin внутри `{ }`:

```kotlin
keys {
    "Super+Shift+Return"("Терминал в моих проектах") { launch("foot -D ~/projects") }
    "Super+Z" { basicScale(1); toggleOverview() }
}
```

Все функции: [Все настройки](settings.md#всё-что-может-клавиша).

## Готовые наборы

В стартовом `config.kts` клавиши newm записаны по одной в строке, а под ними — набор как в
Hyprland (Super+C или Super+Backspace закрывают окно, Super+R — лаунчер, Super+1 … Super+9 —
окна по порядку): уберите `//` перед нужными строками.

## config.json и config.lua

Те же клавиши и имена действий; действие и его аргументы одной строкой; `false` убирает клавишу:

```json
"keys": {
  "Super+Backspace": "close-window",
  "Super+Return": "launch foot",
  "Super+1": "go-to-window 1",
  "XF86AudioMute": "volume mute",
  "Super+S": false
}
```

```lua
keys = {
  ["Super+Backspace"] = "close-window",
  ["Super+Return"] = "launch foot",
}
```

Кроме этих имён, как раньше работают методы раскладки newm (`"move -1 0"`, `"toggle_overview"`)
и действия Caulis (`"volume +5"`, `"brightness -5"`).
