<div align="center">

# Neogram

**A refined, high-refresh-rate Telegram client for Android built on exteraGram 13.2.2.**  
Machined AGSL Liquid Glass · 120Hz Spring Motion & Transition Blur · Native Privacy Suite · Adaptive Performance Engine

[![Latest Release](https://img.shields.io/github/v/release/MrZen1th/Neogram?style=for-the-badge&color=0ea5e9&label=Release)](https://github.com/MrZen1th/Neogram/releases/latest)
[![Download APK](https://img.shields.io/badge/Download-APK%20(arm64--v8a)-111827?style=for-the-badge&logo=android&logoColor=white)](https://github.com/MrZen1th/Neogram/releases/latest)
[![Android](https://img.shields.io/badge/Android-12%E2%80%9316-1f2937?style=for-the-badge)](https://github.com/MrZen1th/Neogram/releases/latest)
[![License: GPLv3](https://img.shields.io/badge/License-GPLv3-374151?style=for-the-badge)](https://www.gnu.org/licenses/gpl-3.0)

</div>

---

## Overview

**Neogram** combines the full feature set and Python plugin ecosystem of **exteraGram 13.2.2** with a custom-engineered visual, motion, and privacy layer designed for smooth everyday use — from 120Hz LTPO flagships down to budget Android devices.

## Installation

1. Open the [**Releases**](https://github.com/MrZen1th/Neogram/releases/latest) section on the right sidebar.
2. Download **`Neogram-13.2.2-full-arm64.apk`**.
3. Install on any `arm64-v8a` Android device (Android 12–16 recommended for full AGSL Liquid Glass and GPU motion blur).

---

## Key Features

### Visual Architecture & Liquid Glass
- **Pure AMOLED Default** — ships with clean true black out of the box for maximum contrast and battery efficiency.
- **Machined AGSL Liquid Glass** — hardware-accelerated `RuntimeShader` optical refraction with a crisp hairline Fresnel edge and zero foggy artifacts.
- **Floating Bottom Pill Dock** — compact centered glass navigation dock with free-drag swipe switching from any tab.
- **Curated Gradients & Custom Wallpapers** — 5 dark luxury gradients tuned for Liquid Glass, plus gallery photo import with automatic screen-resolution detection and center-crop scaling.

### 120Hz Fluidity & Adaptive Optimization
- **Spring Physics & Cinematic Transition Blur** — damped harmonic spring transitions with GPU `RenderEffect` motion blur when entering and leaving chats.
- **Native 120Hz Liquid Text Engine** — per-character spring materialization, optical de-blur, vaporizing deleted glyphs with crystal sparks, and a spring-driven liquid cursor aligned natively to Telegram's text layout.
- **Adaptive Device Performance Engine** — automatically profiles RAM, CPU cores, and refresh rate to deliver full 120Hz effects on flagships while scaling effects down cleanly on weaker hardware to prevent frame drops.

### Privacy & Utility
- **Ghost Mode** — MTProto-level suppression of read receipts, online presence, typing indicators, and story views.
- **Anti-Delete & Edit History Vault** — preserves deleted messages with configurable badges and logs message edit revisions locally in SQLite.
- **Quality-of-Life Defaults** — screenshot/forward restriction bypass, accidental call confirmation, channel ad-blocking, HD media uploads, and full **Python `.plugin` SDK** support.
- **Neogram Studio** — streamlined, beginner-friendly control center inside *Settings → Neogram Studio*.

---

## Build Architecture

Builds are compiled automatically via GitHub Actions on `ubuntu-latest` (JDK 17, Android SDK 37.0, NDK 29, CMake 4.1.2, Python 3.11) using a clean overlay and deterministic source patcher on top of `exteraSquad/exteraGram@v13.2.2`. Every successful build signs the APK and publishes it directly to GitHub Releases.

## Credits

Built on top of [exteraGram](https://github.com/exteraSquad/exteraGram) and [Telegram for Android](https://github.com/DrKLO/Telegram), licensed under GNU GPL v3.
