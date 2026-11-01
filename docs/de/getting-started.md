# newm: die ersten Schritte

**Deutsch** · [English](../en/README.md) · [Русский](../ru/README.md) · [Español](../es/getting-started.md)

> Dieser Text ist eine maschinelle Übersetzung. Korrekturen sind sehr willkommen!
> Die vollständige Dokumentation gibt es auf [Englisch](../en/README.md) und [Russisch](../ru/README.md).
> Die Menüs von newm sind derzeit Englisch oder Russisch; die Notizen in `config.kts` folgen der Sprache deines Systems.

newm ist ein Wayland-Compositor. Eine Ziffer wählt eine **Wand**. Eine Wand ist eine große Fläche aus
**Bildschirmen**, und ein Bildschirm ist genau das, was dein Monitor zeigt. Fenster ordnen sich selbst an, bis zu
vier pro Bildschirm; das nächste öffnet einen neuen Bildschirm.

## Installieren und starten

Die Anleitung für jede Distribution steht in [install.md](../en/install.md). Danach, in einer Textkonsole:

```sh
newm
```

## Die Tasten, die du zuerst brauchst

| Tasten | Was |
|---|---|
| Super kurz antippen | alle Fenster auf einmal |
| Super+/ | alle Tasten, mit Suche |
| Super+D | ein Programm finden und starten |
| Super+T oder Super+Return | Terminal |
| Super+Q, Alt+F4 | Fenster schließen |
| Super+Pfeile (oder H J K L) | zum Fenster in dieser Richtung; hinter dem letzten: ein leerer Bildschirm |
| Super+Shift+Pfeile | das Fenster mitnehmen |
| Super+Ctrl+Pfeile | seine Größe ändern; Super+Ctrl+= macht wieder alles gleich |
| Super+1 … 0 | Wand 1 bis 10; dieselbe Ziffer noch einmal: zurück |
| Super+Shift+Ziffer | das Fenster auf diese Wand, du kommst mit |
| Super+Ctrl+Ziffer | das Fenster auf diese Wand, du bleibst |
| Super+Tab, Alt+Tab | zurück zum Fenster davor |
| Super+Z | das Fenster auf dem ganzen Bildschirm, und zurück |
| Super+F | Vollbild |
| Super+S | das nächste Layout des Bildschirms |
| Super+Space | das nächste Tastaturlayout |
| Super+V | Verlauf der Zwischenablage |
| Super+Shift+S, Druck | Bildschirmfoto |
| Super+P | sperren |

Auf dem Touchpad: drei Finger bewegen über die Wand, vier zoomen (hoch und runter) und wechseln die Wand (seitlich), fünf öffnen den Starter.

## Deine Konfiguration

newm schreibt beim ersten Start `~/.config/newm/config.kts`, mit einer Notiz zu jeder Zeile in deiner Sprache.
Ändere etwas und speichere: es gilt sofort. Ein Fehler erscheint mit seiner Zeile auf dem Bildschirm.

Fertige Looks liegen daneben, je ein Ordner ([Übersicht](../en/templates.md)):

```sh
cd ~/.config/newm
mv config.kts config.kts.bak
cp harbor/config.kts config.kts
```

Wenn etwas nicht klappt: [troubleshooting.md](../en/troubleshooting.md), und `newm cmd report` schreibt einen Fehlerbericht ohne private Daten.
