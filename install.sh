#!/bin/sh
# Builds newm and installs it, so that `newm` starts it from a text console and the login
# screen (ly, SDDM, GDM) lists it:
#
#   ./install.sh            for everyone: /usr/local/lib/newm, /usr/local/bin/newm (asks for sudo)
#   ./install.sh --user     for you alone: ~/.local/lib/newm, ~/.local/bin/newm
#   ./install.sh --deps     the exact packages newm needs on this system (and how to install them)
#   ./install.sh --deps fedora   the same for another: arch, debian, fedora, opensuse, void, alpine, gentoo
#   ./install.sh --deps-check    which needed programs and libraries are missing here (changes nothing)
#
# The login screen's session starts newm inside dbus-run-session by itself where no systemd user
# session starts a D-Bus bus (Void, Gentoo with OpenRC, Alpine, ...). To decide that yourself, add
# --dbus-run-session (always) or --no-dbus-run-session (never); both are passed on to
# `newm install-session`.
#
# Then: `newm` on a text console, or "newm" in the login screen. Your configuration is
# ~/.config/newm/config.kts (newm writes it the first time; saved changes apply at once).
set -eu
cd "$(dirname "$0")"

# The packages per system, as docs/en/install/<system>.md lists them (a test keeps the two together):
# what newm needs, then what is good to add: a terminal, fonts, sound, the bar's helpers, the portals.
needed() {
    case "$1" in
        arch) echo "git jdk-openjdk mesa libglvnd libdrm libinput systemd-libs seatd libxkbcommon xkeyboard-config xorg-xwayland libxcb libx11 pam fontconfig freetype2 ttf-dejavu" ;;
        debian) echo "git curl libegl1 libgles2 libgl1 libegl-mesa0 libgl1-mesa-dri libgbm1 libdrm2 libinput10 libudev1 libseat1 libxkbcommon0 xkb-data xwayland libxcb1 libxcb-composite0 libxcb-xfixes0 libxcb-render0 libx11-6 libpam0g libfontconfig1 libfreetype6 fonts-dejavu-core" ;;
        fedora) echo "git curl java-latest-openjdk-devel mesa-dri-drivers mesa-libEGL mesa-libgbm libglvnd-egl libglvnd-gles libglvnd-glx libdrm libinput systemd-libs libseat libxkbcommon xkeyboard-config xorg-x11-server-Xwayland libxcb libX11 pam fontconfig freetype dejavu-sans-fonts" ;;
        opensuse) echo "git-core curl java-26-openjdk-devel Mesa Mesa-dri Mesa-libEGL1 libgbm1 libglvnd libdrm2 libinput10 libudev1 libseat1 libxkbcommon0 xkeyboard-config xwayland libxcb1 libxcb-composite0 libxcb-xfixes0 libxcb-render0 libX11-6 pam libfontconfig1 libfreetype6 dejavu-fonts" ;;
        void) echo "git curl mesa-dri libglvnd libgbm libdrm libinput eudev-libudev libseat libxkbcommon xkeyboard-config xorg-server-xwayland libxcb libX11 pam-libs fontconfig freetype dejavu-fonts-ttf dbus elogind" ;;
        alpine) echo "git curl coreutils gcompat libstdc++ mesa-dri-gallium mesa-egl mesa-gles mesa-gbm mesa-gl libdrm libinput-libs eudev-libs libseat libxkbcommon xkeyboard-config xwayland libxcb libx11 linux-pam fontconfig freetype font-dejavu dbus" ;;
        gentoo) echo "dev-vcs/git net-misc/curl media-libs/mesa media-libs/libglvnd x11-libs/libdrm dev-libs/libinput virtual/libudev sys-auth/seatd x11-libs/libxkbcommon x11-misc/xkeyboard-config x11-base/xwayland x11-libs/libxcb x11-libs/libX11 sys-libs/pam media-libs/fontconfig media-libs/freetype media-fonts/dejavu" ;;
    esac
}
good_to_add() {
    case "$1" in
        arch) echo "foot wireplumber libpulse brightnessctl playerctl networkmanager bluez power-profiles-daemon xdg-desktop-portal xdg-desktop-portal-gtk xdg-desktop-portal-wlr" ;;
        debian) echo "foot wireplumber pulseaudio-utils brightnessctl playerctl network-manager bluez power-profiles-daemon xdg-desktop-portal xdg-desktop-portal-gtk xdg-desktop-portal-wlr" ;;
        fedora) echo "foot wireplumber pulseaudio-utils brightnessctl playerctl NetworkManager bluez xdg-desktop-portal xdg-desktop-portal-gtk xdg-desktop-portal-wlr" ;;
        opensuse) echo "foot wireplumber pulseaudio-utils brightnessctl playerctl NetworkManager bluez power-profiles-daemon xdg-desktop-portal xdg-desktop-portal-gtk xdg-desktop-portal-wlr" ;;
        void) echo "foot pipewire wireplumber pulseaudio-utils brightnessctl playerctl NetworkManager bluez power-profiles-daemon xdg-desktop-portal xdg-desktop-portal-gtk xdg-desktop-portal-wlr" ;;
        alpine) echo "foot pipewire pipewire-pulse wireplumber pulseaudio-utils brightnessctl playerctl networkmanager bluez power-profiles-daemon xdg-desktop-portal xdg-desktop-portal-gtk xdg-desktop-portal-wlr" ;;
        gentoo) echo "gui-apps/foot media-video/wireplumber media-libs/libpulse media-sound/playerctl net-misc/networkmanager net-wireless/bluez sys-power/power-profiles-daemon sys-apps/xdg-desktop-portal sys-apps/xdg-desktop-portal-gtk gui-libs/xdg-desktop-portal-wlr" ;;
    esac
}
install_command() {
    case "$1" in
        arch) echo "sudo pacman -S --needed" ;;
        debian) echo "sudo apt install" ;;
        fedora) echo "sudo dnf install" ;;
        opensuse) echo "sudo zypper install" ;;
        void) echo "sudo xbps-install -S" ;;
        alpine) echo "doas apk add" ;;
        gentoo) echo "sudo emerge --ask --noreplace" ;;
    esac
}
# This system's name in the lists above, from /etc/os-release ("" when it is none of them).
this_system() {
    id=""; like=""
    if [ -r /etc/os-release ]; then
        # shellcheck disable=SC1091
        id=$(. /etc/os-release; echo "${ID:-}"); like=$(. /etc/os-release; echo "${ID_LIKE:-}")
    fi
    for word in $id $like; do
        case "$word" in
            arch|endeavouros|manjaro|cachyos) echo arch; return ;;
            debian|ubuntu|linuxmint|pop) echo debian; return ;;
            fedora|nobara) echo fedora; return ;;
            opensuse*|suse) echo opensuse; return ;;
            void) echo void; return ;;
            alpine) echo alpine; return ;;
            gentoo) echo gentoo; return ;;
        esac
    done
}
print_deps() {
    system=${1:-$(this_system)}
    if [ -z "$(needed "$system")" ]; then
        echo "install.sh: no list for \"${system:-this system}\": see docs/en/install/other.md (the files newm opens)." >&2
        echo "Lists: arch debian fedora opensuse void alpine gentoo. NixOS: docs/en/install/nixos.md (the flake brings everything)." >&2
        exit 2
    fi
    echo "# What newm needs on $system (docs/en/install/):"
    echo "$(install_command "$system") $(needed "$system")"
    echo
    echo "# Good to add: a terminal, sound, brightness, media keys, Wi-Fi, Bluetooth, power modes, portals (file pickers, screen sharing):"
    echo "$(install_command "$system") $(good_to_add "$system")"
    case "$system" in
        debian|opensuse|void|alpine) echo; echo "# Java: see docs/en/install/$system.md (or debian-ubuntu.md): a package where there is one, else Temurin's." ;;
        gentoo) echo; echo "# Java and USE flags: see docs/en/install/gentoo.md. brightnessctl is in the GURU overlay." ;;
    esac
}
deps_check() {
    missing=0
    for program in java; do
        command -v "$program" >/dev/null 2>&1 || { echo "MISSING  $program (Java 26 or newer)"; missing=1; }
    done
    for file in libEGL.so.1 libGLESv2.so.2 libgbm.so.1 libdrm.so.2 libinput.so.10 libudev.so.1 libseat.so.1 libxkbcommon.so.0 \
                libGL.so.1 libX11.so.6 libfontconfig.so.1 libpam.so.0 libxcb.so.1 libxcb-composite.so.0 libxcb-xfixes.so.0 libxcb-render.so.0; do
        ldconfig -p 2>/dev/null | grep -q "$file" || { echo "MISSING  $file"; missing=1; }
    done
    for program in foot wpctl pactl brightnessctl playerctl Xwayland; do
        command -v "$program" >/dev/null 2>&1 || echo "optional $program is not installed"
    done
    [ -d /usr/lib/xdg-desktop-portal ] || command -v xdg-desktop-portal >/dev/null 2>&1 || [ -x /usr/lib/xdg-desktop-portal ] || echo "optional xdg-desktop-portal is not installed"
    [ "$missing" = 0 ] && echo "Everything newm needs is here." || { echo "Packages: ./install.sh --deps"; exit 1; }
}
case "${1:-}" in
    --deps) print_deps "${2:-}"; exit 0 ;;
    --deps-check) deps_check; exit 0 ;;
esac

user=""; session_options=""
for arg in "$@"; do
    case "$arg" in
        --user) user=1 ;;
        --dbus-run-session|--no-dbus-run-session) session_options="$session_options $arg" ;;
        *) echo "install.sh: unknown option $arg (--user, --deps, --deps-check, --dbus-run-session, --no-dbus-run-session)" >&2; exit 2 ;;
    esac
done

# Built against Caulis's sources when they are next to this folder (until the Caulis it needs is released).
local_caulis=""
[ -d ../caulis/caulis-core ] && local_caulis="-Pcaulis.local=true"
# (Warnings do not stop a build here: a newer Kotlin or JDK on your system may add some.)
./gradlew installDist -Pnewm.strictWarnings=false -Pcaulis.strictWarnings=false $local_caulis

if [ -n "$user" ]; then
    lib="$HOME/.local/lib/newm"; bin="$HOME/.local/bin"; as=""
else
    lib="/usr/local/lib/newm"; bin="/usr/local/bin"; as="sudo"
fi

echo "Installing into $lib (the newm command: $bin/newm)"
$as rm -rf "$lib"
$as mkdir -p "$lib" "$bin"
$as cp -r build/install/newm/. "$lib/"
$as ln -sf "$lib/bin/newm" "$bin/newm"

case ":$PATH:" in
    *":$bin:"*) ;;
    *) echo "Note: $bin is not on your PATH yet (add it in your shell's profile)." ;;
esac

# The login screen's session entry and /etc/newm/config.kts.
# (Its Exec= is worked out anew each time: with dbus-run-session only where it is needed.)
# shellcheck disable=SC2086
"$bin/newm" install-session $session_options
