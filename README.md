<div align="center">
  <img src="https://raw.githubusercontent.com/ChevunoWorks/phobia-hardcore-core/main/docs/images/hero.png" alt="Phobia Hardcore Core Banner" width="100%" />

  <h1>Phobia Hardcore Core</h1>
  <p><b>Cinematic Horror Engine, 3-Lives HUD, Original Audio Suite & Co-Op Hardcore Systems for Fabric 1.21.1</b></p>

  <p>
    <img src="https://img.shields.io/badge/Minecraft-1.21.1-E3B353?style=for-the-badge" alt="Minecraft 1.21.1" />
    <img src="https://img.shields.io/badge/Loader-Fabric-DBD0B4?style=for-the-badge" alt="Fabric" />
    <img src="https://img.shields.io/badge/Java-21-D1343C?style=for-the-badge" alt="Java 21" />
    <img src="https://img.shields.io/badge/License-MIT-3CD47A?style=for-the-badge" alt="MIT License" />
  </p>
</div>

---

## Overview

**Phobia Hardcore Core** is the custom Fabric `1.21.1` engine powering the **[Phobia Hardcore](https://github.com/ChevunoWorks/phobia-hardcore)** modpack by **Chevuno Works**. Built from scratch with Java 21 and Fabric Mixins, it transforms Minecraft into a streamer-grade co-op horror hardcore series with bespoke UI, original copyright-free orchestral/foley sound design, and carefully engineered survival mechanics.

### Key Features

- **Bespoke AAA Title Screen & Unified Menu Branding**
  - Rotating 360° Blood-Moon twilight panorama with drifting crimson & gold embers across **all** menus (`Title`, `Singleplayer`, `Multiplayer`, `Options`, `Pause`).
  - Carved pixel-art logo, non-blocking live server status ping card, and a real-time 3D adult player showcase tracking your cursor.
- **3-Lives Co-Op Hardcore HUD & Cinematic Queue**
  - Clean obsidian-and-gold scoreboard panel displaying attempt number, day counter, team record, player faces, death tally, and remaining hearts.
  - Priority FIFO cinematic banners (zero HUD overlap!) for **Boss Defeated**, **Life Lost**, **Final Death (0/3)**, **Angelic Revival**, **Episode/Class Intro**, **Dawn Survived**, **Horde Alert**, and **Dimension Entry**, plus a curved directional hit indicator.
- **17 Original Copyright-Free `.ogg` Audio Tracks**
  - Hand-synthesized orchestral stingers, boss themes, dimensional ambiences, tremors, cliff winds, and horror cues — 100% safe for YouTube & Twitch monetization.
- **Downed Crawling & Anti-Desync Revival (`Hardcore Revival` Integration)**
  - Knocked-out players crawl smoothly in prone `SWIMMING` pose toward teammates without rubberbanding, with hold-`[SPACE]` (3s) or `/rendirse` (`/giveup`) surrender and bulletproof standing-pose sync on respawn and chunk re-entry.
- **Tactical Horror & Fair Progression Systems**
  - **Universal Stalker Creepers (`0.90s` Fuse):** Creepers stalk silently behind you and ignite only when you turn to face them — giving skilled players a tense split-second window to react.
  - **Atmospheric Phobias (`/fobias`, `/aracnofobia`):** Optional Acrophobia cliff-wind vertigo, Seismophobia deep-cave tremors, and 2D inverse-kinematics arachnophobia overlays.
  - **Day-1 Threat Shield:** Prevents unfair endgame bosses and apex stalkers from ambushing fresh spawns on Day 1 (`dayTime < 24000`) while lifting automatically at Day 2 dawn.
  - **Sanity-Free Dark-Cave Mobs:** Optionally suppresses `Sanity: Renewed`'s screen HUD/drain while keeping `Rotting Stalker` and `Sneaking Terror` as rare, balanced nocturnal/cave predators from Day 2 onward.
  - **Safe Interdimensional Landings & `/hc_advance_dawn`:** Protects players entering new dimensions with slow falling + a safety platform if arriving over void, and advances sleep cleanly to the next dawn without resetting Day 1.
  - **Smooth Optical Zoom (`C` + Mouse Wheel)** & **`/hc_clear_trinkets`** reset utility.

---

## Screenshots

<p align="center">
  <img src="https://raw.githubusercontent.com/ChevunoWorks/phobia-hardcore-core/main/docs/images/01_title_screen_phobia_hardcore.png" alt="Bespoke Title Screen" width="49%" />
  <img src="https://raw.githubusercontent.com/ChevunoWorks/phobia-hardcore-core/main/docs/images/05_hud_bossbars_and_dawn.png" alt="HUD and Dawn Banner" width="49%" />
  <img src="https://raw.githubusercontent.com/ChevunoWorks/phobia-hardcore-core/main/docs/images/03_angel_revive_3lives.png" alt="Angelic Revival" width="49%" />
  <img src="https://raw.githubusercontent.com/ChevunoWorks/phobia-hardcore-core/main/docs/images/04_final_death_cinematic.png" alt="Final Death Cinematic" width="49%" />
</p>

---

## Commands & Keybinds

| Command / Key | Description |
| :--- | :--- |
| `C` + Scroll Wheel | Smooth optical zoom with dynamic sensitivity |
| `/rendirse` or `/giveup` | Accept fate while knocked out (or hold `SPACE` for 3s) |
| `/animaciones [on\|off\|test_*]` | Toggle or preview cinematic HUD banners & sounds |
| `/fobias [on\|off\|test_vertigo\|test_temblor]` | Configure atmospheric vertigo & deep-cave tremors |
| `/aracnofobia [on\|off\|normal\|intenso\|test]` | Configure 2D spider visual overlay |
| `/hc_advance_dawn` *(OP)* | Advance cleanly to the next day's dawn without resetting day count |
| `/hc_clear_trinkets <player>` *(OP)* | Clear Trinkets & backpack slots cleanly on hardcore world resets |

---

## Building from Source

```bash
# Requires JDK 21 and Gradle 8.10+
gradle build --no-daemon
# Output: build/libs/hardcore-chile-hud-4.1.0.jar
```

---

<details>
<summary><b>Español — Resumen de Phobia Hardcore Core</b></summary>

**Phobia Hardcore Core** es el motor propio para Fabric `1.21.1` creado por **Chevuno Works**. Incluye menú principal y menús globales propios de Luna de Sangre con personaje 3D vivo, HUD de 3 vidas y récords, **17 pistas de audio `.ogg` originales sin copyright**, arrastre derribado sin desync para *Hardcore Revival*, Stalker Creepers (`0.90s`), fobias atmosféricas (`/fobias`, `/aracnofobia`), Escudo de Día 1, aterrizaje seguro entre dimensiones, Zoom suave (`C`) y soporte limpio para progresión de días (`/hc_advance_dawn`).

</details>
