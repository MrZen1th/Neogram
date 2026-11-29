# Neogram

Open-source Telegram client suite for **Android**, **Windows 10/11**, and **Linux Mint** featuring a machined Liquid Glass interface, Pure AMOLED Black default theme, bold geometric Ukrainian typography (`Exo 2`), adaptive laptop/mobile performance optimization, Ghost Mode, and Anti-Delete protection.

---

## Downloads

Pre-built binaries are published in the **[Releases](https://github.com/MrZen1th/Neogram/releases)** section on the right sidebar:

| Platform | Package | Architecture / Notes |
| --- | --- | --- |
| **Android (9+)** | `Neogram-13.2.2-full-arm64.apk` | `arm64-v8a`, Full build with Python `.plugin` SDK, installs side-by-side (`com.neogram.messenger`) |
| **Windows 10 & 11** | `Neogram-Desktop-Windows-x64.zip` | Portable `Neogram.exe` with native Win32 RAM Trimmer, EcoQoS Battery Mode & Boss Key (`Ctrl+Alt+H`) |
| **Linux Mint 21/22** | `Neogram-Desktop-LinuxMint-amd64.deb` | Native `.deb` package (double-click to install in Mint), GTK3 Cinnamon integration, system `Exo 2` font |
| **Linux (Portable)** | `Neogram-Desktop-Linux-x64.tar.gz` | Standalone x64 archive with `MALLOC_ARENA_MAX=2` low-RAM launcher |

---

## Android Features (Core 13.2.2)

### Design & Liquid Glass
- **Pure AMOLED Black Default** — Clean pure black background out of the box, 5 curated dark gradients, or custom gallery wallpapers with automatic screen-resolution detection and full-screen coverage behind Stories.
- **Machined AGSL Liquid Glass** — Tight hairline optical rim lighting across navigation bars, top search & folder bars, circular action buttons, cards, and chat bubbles.
- **Global Bold Geometric Font (`Exo 2`)** — Crisp, slightly squared typography with full Ukrainian Cyrillic (`І, Ї, Є, Ґ`), toggleable in Neogram Studio.
- **Floating Bottom Dock** — Compact Liquid Glass dock with smooth swipe-from-any-tab navigation.
- **Obsidian-White Adaptive Icon** — High-contrast monochrome-ready launcher icon with clean adaptive framing.

### Motion & Performance
- **120Hz Spring Physics & GPU Motion Blur** — Smooth spring transitions with optional `RenderEffect` depth blur during chat open/close (Android 12+).
- **Zero-Flicker 120Hz Liquid Text & Mercury Cursor** — Optical arrival bloom on typed characters, pixel-exact spring mercury cursor, and Ghost-Glyph crystal shatter on deletion.
- **Adaptive Performance Engine** — Automatic device tier detection (`Auto / Max 120Hz / Eco`) keeps animations fluid on both 120Hz flagships and budget phones.

### Privacy, Plugins & Utility
- **Ghost Mode** — Read messages and Stories without receipts, hide typing indicators and online status.
- **Anti-Delete & Edit History Vault** — Preserves deleted messages and edit history locally with customizable badges.
- **Python `.plugin` SDK** — Full compatibility with exteraGram `.plugin` extensions.
- **Built-in Essentials** — Channel AdBlock, accidental call confirmation, HD media, and screenshot/forward restriction bypass.

---

## Desktop Features (Windows 10/11 & Linux Mint)

Built on native **C++ / Qt6** cores (zero Electron bloat) paired with custom native C/C++ laptop guardians:

- **Automatic RAM Saver**
  - *Windows 10/11:* Calls Win32 `EmptyWorkingSet` when minimized or idle, reducing working-set RAM by 50–70%.
  - *Linux Mint:* Configures `MALLOC_ARENA_MAX=2` and `MALLOC_MMAP_THRESHOLD_` before launch, cutting glibc arena bloat by 25–40%, plus automatic stale cache cleanup.
- **Laptop Battery Eco Mode**
  - Automatically detects AC vs battery (`GetSystemPowerStatus` on Windows / `/sys/class/power_supply` on Linux Mint) and applies Windows EcoQoS efficiency-core throttling or Linux gentle `nice` priority when running on battery.
- **Laptop Hotkeys (Windows)**
  - `Ctrl + Alt + H` — Boss Key (instant hide/restore + immediate RAM flush).
  - `Ctrl + Alt + R` — Manual RAM flush on demand.
- **Unified Visual Identity**
  - Bundled `Neogram-Liquid-Glass.tdesktop-theme` (Pure AMOLED Black + cool cyan-silver Liquid Glass accents) and `Exo 2` geometric Ukrainian font (auto-loaded without admin rights on Windows; installed system-wide via `.deb` on Linux Mint).
- **Privacy & Power Tools**
  - Ghost Mode, Anti-Delete & Edit History, AdBlock, Streamer Mode, and full Telegram feature parity.

---

## Architecture & Automated Builds

All releases are built reproducibly via GitHub Actions:
- [`.github/workflows/build_neogram.yml`](.github/workflows/build_neogram.yml) — Clones `exteraSquad/exteraGram` `v13.2.2`, applies `overlay/`, `scripts/apply_neogram.py`, and `scripts/gen_neogram_icons.py`, builds signed ARM64 APK, and publishes to Releases.
- [`.github/workflows/build_neogram_desktop.yml`](.github/workflows/build_neogram_desktop.yml) — Compiles native Win32 (`Neogram.exe`) and Linux (`neogram-desktop`) laptop guardians, generates desktop icons, packages Windows portable `.zip` and Linux Mint `.deb` / `.tar.gz`, and publishes to Releases.

## License

Based on [exteraGram](https://github.com/exteraSquad/exteraGram), [AyuGramDesktop](https://github.com/AyuGram/AyuGramDesktop), and [64Gram](https://github.com/TDesktop-x64/tdesktop), distributed under the **GNU General Public License v3.0**.
