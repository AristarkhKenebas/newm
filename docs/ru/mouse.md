# Мышь

[English](../en/mouse.md) · **Русский**

Каждая кнопка и каждое колесо могут что-то делать, сами или с зажатыми клавишами: назад и вперёд,
кнопка жестов, нажатие колеса, боковое колесо, вообще любая кнопка.

## Какая кнопка какая

```
newm cmd input watch
```

Нажмите кнопку или покрутите колесо, и команда скажет, что видит newm: `MouseSide (BTN_SIDE, 275):
pressed, not bound here`. Ctrl+C завершает. Ничего не появилось? Значит, кнопка не шлёт ничего, что
newm может услышать; см. [ниже](#кнопка-которая-ничего-не-шлёт). Клавиши набора никогда не называются,
только сам факт нажатия, в журнал ничего не идёт, а на заблокированном экране команда ничего не слушает.

## Имена

| Имя | Или | Что это обычно |
|---|---|---|
| `MouseLeft`, `MouseRight` | `BTN_LEFT`, `BTN_RIGHT` | основные кнопки |
| `WheelClick` | `MouseMiddle`, `BTN_MIDDLE` | нажатие колеса |
| `ThumbBack` | `MouseSide`, `BTN_SIDE`, `Button8` | кнопка «назад» у большинства мышей |
| `ThumbForward` | `MouseExtra`, `BTN_EXTRA`, `Button9` | кнопка «вперёд» у большинства мышей |
| `MouseForward`, `MouseBack`, `MouseTask` | `BTN_FORWARD`, `BTN_BACK`, `BTN_TASK` | ещё кнопки, у каждой мыши свои |
| `WheelUp`, `WheelDown` | | колесо |
| `WheelLeft`, `WheelRight` | | боковое колесо или наклон колеса |
| `mouse:275`, `mouse:0x113` | | любая кнопка по коду |

С клавишами: `Super+ThumbBack`, `Ctrl+Alt+MouseTask`. Совпадать должно точно: `Super+Shift+...` это не
`Super+...`. Кнопка «назад» у большинства мышей это `BTN_SIDE`, а не `BTN_BACK`; `input watch` подскажет.

## Привязки

```kotlin
mouse {
    bind("Super+WheelClick", "overview")                       // любое действие со страницы о клавишах
    bind("ThumbBack", "launch", "foot", pass = true)           // программа тоже получает нажатие
    bind("Super+WheelDown", "zoom-out", cooldownMillis = 150)  // не чаще раза в 150 мс
    on("Alt+MouseTask", "Привет") { launch("notify-send привет") }   // свой код
    click("MouseTask", "overview")                             // нажали и отпустили, не двигая
    longPress("MouseTask", "launcher", millis = 500)           // держали полсекунды
    release("MouseForward", "key-help")                        // при отпускании
    gesture("Super+MouseTask") {                               // удержать и повести
        left("previous-screen"); right("next-screen"); up("overview"); down("key-help")
        click("radial-menu")                                   // не двигали
        threshold = 40.0                                       // сколько пройти, чтобы сторона засчиталась
        repeatEvery = 0.0                                      // снова через столько единиц (0: один раз)
        freezePointer = true                                   // указатель стоит на месте
    }
    unbind("Super+ThumbBack")                                  // обычная привязка, которая не нужна
    defaults = false                                           // без обычных привязок
}
```

**Забрать или передать.** По умолчанию нажатие принадлежит newm, и программа под указателем о нём не
узнаёт, как и об отпускании. С `pass = true` действие выполняется, а программа тоже получает нажатие
и отпускание. Всё, что не привязано, идёт программе как обычно.

Привязка сильнее `moveButton` и `resizeButton`, а также панели. За экраном блокировки привязок мыши
нет, как и во время наложений (окно двигается, открыт лаунчер).

Обычные привязки, без единой строки:

| Сочетание | Что |
|---|---|
| Super + `WheelUp` / `WheelDown` | предыдущий и следующий экран (с промежутком 150 мс) |
| Super+Shift + `WheelUp` / `WheelDown` | окно на предыдущий или следующий экран |
| Super+Ctrl + `WheelUp` / `WheelDown` | вид ближе и дальше |
| Super + `WheelClick` | окно на весь свой экран, и обратно |
| Super + `WheelLeft` / `WheelRight` | предыдущий и следующий экран (раз в 150 мс: свободно крутящееся колесо не проскочит всё) |
| Super+Shift + `WheelLeft` / `WheelRight` | окно на предыдущий или следующий экран |
| Super+Ctrl + `WheelLeft` / `WheelRight` | окно уже или шире |
| Super + `ThumbBack` / `ThumbForward` | предыдущая и следующая стена |

Само по себе боковое колесо прокручивает программу, а кнопки под большим пальцем идут в ней назад и вперёд.

В config.json и config.lua то же под `mouse.bindings`: действие или таблица.

```json
{ "mouse": { "defaults": true, "bindings": {
    "Super+WheelClick": "overview",
    "ThumbBack": { "press": "launch foot", "pass": true },
    "Super+MouseTask": { "left": "previous-screen", "right": "next-screen", "click": "overview", "threshold": 40 },
    "MouseTask": { "click": "overview", "long_press": "launcher", "long_press_ms": 500 },
    "Super+ThumbForward": false
} } }
```

Слова таблицы: `press` (или `action`), `release`, `click`, `long_press`, `left`, `right`, `up`,
`down`; `pass`, `cooldown_ms`, `long_press_ms`, `threshold`, `repeat_every`, `freeze_pointer`,
`while_locked`, `description`. В config.lua действие может быть функцией.

## Круговое меню

Круг из 4–8 пунктов, открывается у указателя. Поведите к пункту и отпустите.

```kotlin
mouse { bind("MouseTask", "radial-menu") }   // любая кнопка; пока не привязано, меню нет

radial {
    item("Терминал", "terminal", icon = "terminal")          // первый сверху, дальше по часовой
    item("Снимок", "screenshot", icon = "camera")
    item("Заметки", icon = "file") { launch("gnote") }       // свой код
    forApp("firefox") {                                      // другие пункты для этой программы
        item("Новая вкладка", "launch", "firefox --new-tab about:blank")
    }
    radius = 130.0                                           // размер круга
    deadZone = 24.0                                          // середина, где ничего не выбрано
    showDelayMillis = 90                                     // быстрый взмах выбирает, не рисуя меню
    stayOpen = true                                          // отпустили в середине: меню остаётся
    keepSeconds = 60                                         // сколько закрытое меню держит память
}
```

- **Выбирает направление, а не место:** пока меню открыто, указатель стоит на месте, поэтому один и
  тот же взмах всегда делает одно и то же, и у края экрана тоже (круг сдвигается внутрь монитора).
- **Отпускание** кнопки выполняет выбранное. Отпустили в середине: меню остаётся, колесо и стрелки
  идут по пунктам, щелчок или Return выполняет, правая кнопка или Escape закрывает.
- **С клавиши** (`keys { bind("Super+grave", "radial-menu") }`) открывается сразу и ждёт щелчка.
- **Пункты:** если своих нет, восемь обычных. `icon` это картинка newm маленькими буквами:
  `terminal`, `camera`, `search`, `grid`, `clipboard`, `close`, `monitor`, `pin`, ...
- **Плагины** добавляют пункты через `RadialItems.add(RadialItem("Слова", Glyph.PLAY) { ... })` и закрывают полученное, уходя.
- **Вид** берётся из темы и дизайн-токенов, движение из анимаций `radialIn`, `radialOut` и
  `radialSelect`. Над экраном блокировки меню не открывается.
- Закрытое ничего не рисует; неиспользованное даже не создаётся.

В config.json и config.lua:

```json
{ "mouse": { "bindings": { "MouseTask": "radial-menu" } },
  "radial": { "radius": 130, "items": [ { "label": "Терминал", "action": "terminal", "icon": "terminal" } ],
              "apps": { "firefox": [ { "label": "Новая вкладка", "action": "launch firefox --new-tab about:blank" } ] } } }
```

## Кнопка, которая ничего не шлёт

Некоторые кнопки мыши никуда не доходят, пока их не попросит собственная программа мыши. Возможно, так и с
**тактильной кнопкой Logitech MX Master 4**: на момент написания неизвестно, что она шлёт в Linux, а
драйвер HID++ в ядре для этой мыши работает только по Bluetooth, не через приёмник Bolt. Своего
драйвера HID++ в newm нет.

1. Запустите `newm cmd input watch` и нажмите кнопку. Появилась строка: привяжите это имя.
2. Если нет, пусть [Solaar](https://pwr-solaar.github.io/Solaar/) превратит её в клавишу: в редакторе
   правил создайте правило для этой кнопки, которое шлёт клавишу, какой нет на клавиатуре, например
   `F20`. Имя кнопки покажет сам Solaar; для этой мыши нужна свежая версия.
3. `input watch` теперь скажет `the key F20: pressed`. Привяжите: `keys { bind("F20", "radial-menu") }`.

На самой мыши этот путь не проверялся.
