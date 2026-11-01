<div align="center">

<img src="docs/assets/brand/banner.png" alt="newm — ваши окна на большом холсте, в одной цифре от вас" width="100%">

# <img src="docs/assets/brand/logo.svg" alt="" height="40" align="center"> newm

**Окна раскладываются сами. Вы просто ходите между ними.**

[English](README.md) · **Русский** · [Deutsch](docs/de/getting-started.md) · [Español](docs/es/getting-started.md)

[![License: MIT](https://img.shields.io/badge/license-MIT-3ddc97.svg?labelColor=111a15)](LICENSE)
[![Wayland compositor](https://img.shields.io/badge/Wayland-compositor-13995f.svg?labelColor=111a15)](https://wayland.freedesktop.org/)
[![On Caulis](https://img.shields.io/badge/on-Caulis%20%C2%B7%20Kotlin%2FJVM-f2b33d.svg?labelColor=111a15)](https://github.com/AristarkhKenebas/caulis)
[![Look: Jadefire](https://img.shields.io/badge/look-Jadefire-e8552d.svg?labelColor=111a15)](docs/ru/brand.md)

</div>

Большинство оконных менеджеров делают из вас чемпиона по пятнашкам. newm, композитор Wayland, решает эту головоломку за вас:

- **Цифра выбирает стену.** Работа на 1, почта на 2, та самая игра на 7.
- **Стена это большой холст из экранов.** Открывайте окна, они устроятся сами: одно на весь экран, потом половины, потом четверти. Пятое начнёт новый экран по соседству.
- **Super со стрелкой ходит по холсту, как по карте.** С Shift окно идёт с вами, с Ctrl меняет размер. Коротко нажмите одну Super, и видно всё сразу.

Это вся модель. Она помещается в один твит, а к обеду будет уже в пальцах.

<p align="center"><img src="docs/assets/shots/default.jpg" alt="newm в исходном виде: неподвижная картинка, три терминала на экране, островки панели сверху"><br>
<sub><b>Как есть.</b> Неподвижная картинка, без размытия, пока вы ничего не делаете, ничего не рисуется. Вентилятор ноутбука про него забудет.</sub></p>

## Установка в три строки

```sh
git clone https://github.com/AristarkhKenebas/newm
cd newm
./install.sh
```

Потом войдите в текстовой консоли и наберите `newm` или выберите его на экране входа. Нужны Java 27 и несколько библиотек: [точные команды для каждого дистрибутива](docs/ru/install.md). На NixOS это флейк: [NixOS](docs/ru/install/nixos.md).

Заблудились? **Super+/** показывает все клавиши, по ним есть поиск. **Super+T** это терминал, **Super+D** находит что угодно.

## Посмотрим вокруг

<p align="center"><img src="docs/assets/shots/jadefire.jpg" alt="Облик Jadefire: глаз дракона как живые обои, текущая рамка фокуса"><br>
<sub><b>Jadefire</b> (<code>showcase/</code>): собственный облик newm. Узкий зрачок дракона следит за указателем, а сам дракон моргает. Перерисовывается только глаз, остальная картинка хранится готовой.</sub></p>

<p align="center"><img src="docs/assets/wallpapers/dragon-eye.webp" alt="Глаз дракона в движении: зрачок следит за указателем" width="560"><br>
<sub><b>Это не фотография и не видео.</b> Каждая чешуйка, веко и крапинка радужки это настоящий шейдер на GLSL, около 450 строк, который считает ваш GPU под размер вашего экрана. Только математика, никаких файлов с картинками за ним. <a href="src/main/resources/newm/wallpapers/dragon-eye.glsl">Загляните в код</a> или напишите свои обои одним файлом.</sub></p>

<table>
<tr><td width="50%" align="center"><img src="docs/assets/templates/glacier.jpg" alt="glacier"><br><sub><b>glacier</b>: решётка ледяных кристаллов, которые просыпаются рядом с указателем</sub></td>
<td width="50%" align="center"><img src="docs/assets/templates/harbor.jpg" alt="harbor"><br><sub><b>harbor</b>: строка меню и Dock, для тех, кто их любит</sub></td></tr>
<tr><td align="center"><img src="docs/assets/templates/plain.jpg" alt="plain"><br><sub><b>plain</b>: никакой картинки, только перетекающие цвета</sub></td>
<td align="center"><img src="docs/assets/templates/ribbon.jpg" alt="ribbon"><br><sub><b>ribbon</b>: одна панель от края до края</sub></td></tr>
<tr><td align="center"><img src="docs/assets/shots/launcher.jpg" alt="Лаунчер"><br><sub><b>Лаунчер</b> (Super+D): программы, файлы, вычисления, графики, эмодзи и даже настройки самого newm. Опечатки прощаются</sub></td>
<td align="center"><img src="docs/assets/shots/keys.jpg" alt="Справка по клавишам"><br><sub><b>Справка по клавишам</b> (Super+/): с поиском и всеми вашими клавишами</sub></td></tr>
<tr><td align="center"><img src="docs/assets/shots/overview.jpg" alt="Обзор"><br><sub><b>Обзор</b> (короткая Super): всё сразу, показали на окно и вы там</sub></td>
<td align="center"><img src="docs/assets/shots/lock.jpg" alt="Четыре экрана блокировки"><br><sub><b>Экран блокировки</b>: устройте его как нравится. Он ещё и скажет про Caps Lock и раскладку</sub></td></tr>
</table>

### Все готовые облики

Их семнадцать, каждый один файл с заметкой на каждой строке и одними и теми же клавишами. Положите любой вместо своего `config.kts`, сохраните, и всё: выходить из сеанса не надо.

<table>
<tr><td width="33%" align="center"><a href="docs/ru/templates.md"><img src="docs/assets/templates/dawn.jpg" alt="dawn"></a><br><sub><b>dawn</b>: горные гряды на заре, неподвижная картинка</sub></td><td width="33%" align="center"><a href="docs/ru/templates.md"><img src="docs/assets/templates/drift.jpg" alt="drift"></a><br><sub><b>drift</b>: движущиеся обои, которые стоят дёшево</sub></td><td width="33%" align="center"><a href="docs/ru/templates.md"><img src="docs/assets/templates/calm.jpg" alt="calm"></a><br><sub><b>calm</b>: тихие цвета, медленное движение</sub></td></tr>
<tr><td width="33%" align="center"><a href="docs/ru/templates.md"><img src="docs/assets/templates/classic.jpg" alt="classic"></a><br><sub><b>classic</b>: как рабочий стол выглядел всегда</sub></td><td width="33%" align="center"><a href="docs/ru/templates.md"><img src="docs/assets/templates/light.jpg" alt="light"></a><br><sub><b>light</b>: слабые машины, долгая батарея</sub></td><td width="33%" align="center"><a href="docs/ru/templates.md"><img src="docs/assets/templates/bare.jpg" alt="bare"></a><br><sub><b>bare</b>: без панели, только окна</sub></td></tr>
<tr><td width="33%" align="center"><a href="docs/ru/templates.md"><img src="docs/assets/templates/niri.jpg" alt="niri"></a><br><sub><b>niri</b>: прокручиваемые столбцы и клавиши niri</sub></td><td width="33%" align="center"><a href="docs/ru/templates.md"><img src="docs/assets/templates/monk.jpg" alt="monk"></a><br><sub><b>monk</b>: только клавиатура</sub></td><td width="33%" align="center"><a href="docs/ru/templates.md"><img src="docs/assets/templates/voyage.jpg" alt="voyage"></a><br><sub><b>voyage</b>: бережёт батарею</sub></td></tr>
<tr><td width="33%" align="center"><a href="docs/ru/templates.md"><img src="docs/assets/templates/vista.jpg" alt="vista"></a><br><sub><b>vista</b>: большие и сверхширокие мониторы</sub></td><td width="33%" align="center"><a href="docs/ru/templates.md"><img src="docs/assets/templates/carnival.jpg" alt="carnival"></a><br><sub><b>carnival</b>: громкие цвета, живые обои</sub></td></tr>
<tr><td width="33%" align="center"><a href="docs/ru/templates.md"><img src="docs/assets/templates/orrery.jpg" alt="orrery"></a><br><sub><b>orrery</b>: ночное небо, каждый раз другое</sub></td></tr>
</table>

```sh
cd ~/.config/newm && mv config.kts config.kts.bak && cp carnival/config.kts config.kts
```

## Чем он отличается

- **Окна встают сами и предсказуемо.** Никаких окон-щепок и двоичного дерева в голове. Четыре на экран, потом следующий экран.
- **Сохранили, и работает.** Поменяли `config.kts`, сохранили, видите результат. Ошибка покажется на экране со своей строкой, а рабочий стол продолжит работать.
- **Написан для людей.** В стартовом конфиге заметка на каждой строке на вашем языке: русском, английском, немецком или испанском ([добавить язык](docs/README.md) можно одним файлом).
- **Всё встроено, ничего не обязательно**: панель с Wi-Fi, Bluetooth, звуком и быстрыми настройками, уведомления, лаунчер, экран блокировки, история буфера, снимки экрана, диспетчер задач, Dock. Любите waybar, mako и fuzzel? Они работают.
- **Сначала тачпад.** Три пальца двигают, четыре меняют масштаб и стены, пять открывают лаунчер, и всё идёт за пальцами.
- **Тихий по умолчанию.** Живые обои и размытие в одной строке от вас, а не в счёте за батарею.
- **Берите свои привычки.** `preset = "niri"` даёт прокручиваемые столбцы и клавиши niri. Анимации, кривые, правила и разрешения Hyprland [называются так же](docs/ru/hyprland.md). Читаются и JSON, Lua и `config.py` старого newm.
- **Плагины**: [Lua](docs/ru/plugins.md) (просто, в песочнице) или jar (весь API, перезагрузка на ходу).
- **Скучное тоже есть**: X11-программы через Xwayland, показ экрана через порталы, флейк и модуль NixOS, `newm cmd report` для отчёта об ошибке без ваших личных данных.

## Установка в вашей системе

| Система | Страница |
|---|---|
| NixOS | [NixOS](docs/ru/install/nixos.md) |
| Arch, EndeavourOS, Manjaro, CachyOS | [Arch](docs/ru/install/arch.md) |
| Debian 13+, Ubuntu 24.04+, Mint, Pop!_OS | [Debian и Ubuntu](docs/ru/install/debian-ubuntu.md) |
| Fedora, Nobara | [Fedora](docs/ru/install/fedora.md) |
| openSUSE Tumbleweed | [openSUSE](docs/ru/install/opensuse.md) |
| Void Linux | [Void](docs/ru/install/void.md) |
| Gentoo | [Gentoo](docs/ru/install/gentoo.md) |
| Alpine (musl, не проверено) | [Alpine](docs/ru/install/alpine.md) |
| Что-то другое | [Другие системы](docs/ru/install/other.md) |

## Документация

На [других языках](docs/README.md): [English](docs/en/README.md), [Deutsch](docs/de/getting-started.md), [Español](docs/es/getting-started.md).

- [Установка](docs/ru/install.md): что нужно newm, и все системы
- [Каждый день](docs/ru/using.md): клавиши, жесты, обзор, снимки экрана, буфер обмена
- [Ваша конфигурация](docs/ru/configuration.md)
- [Все настройки](docs/ru/settings.md) и `newm cmd`
- [Если что-то пошло не так](docs/ru/troubleshooting.md)
- [Вся документация](docs/ru/README.md)
- [Что изменилось](CHANGELOG.md) (на английском)

Нашли проблему? Пожалуйста, [создайте issue](https://github.com/AristarkhKenebas/newm/issues)
([что в него написать](docs/ru/testing.md#как-сообщить-о-проблеме)).

## Благодарности

newm написал на Python Йонас Бухер ([jbuchermn/newm](https://github.com/jbuchermn/newm)),
на pywm и wlroots; там он больше не поддерживается. Этот newm продолжает его: перенесён на
Kotlin один в один по поведению и построен на библиотеке композиторов
[Caulis](https://github.com/AristarkhKenebas/caulis). Исходный код на Python лежит в
[`legacy/`](legacy) для справки.

## Лицензия

MIT, как у исходного newm. См. [LICENSE](LICENSE).
