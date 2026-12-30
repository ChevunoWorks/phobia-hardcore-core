<div align="center">
  <img src="https://raw.githubusercontent.com/ChevunoWorks/phobia-hardcore-core/main/docs/images/hero.png" alt="Phobia Hardcore Core Banner" width="100%" />

  <h1>Phobia Hardcore Core</h1>
  <p><b>Cinematic Horror Engine, 3-Lives HUD, Original Audio Suite, Anti-Cheat Hardcore Guards &amp; Co-Op Systems for Fabric 1.21.1</b></p>

  <p>
    <img src="https://img.shields.io/badge/Minecraft-1.21.1-E3B353?style=for-the-badge" alt="Minecraft 1.21.1" />
    <img src="https://img.shields.io/badge/Loader-Fabric-DBD0B4?style=for-the-badge" alt="Fabric" />
    <img src="https://img.shields.io/badge/Java-21%2B-D1343C?style=for-the-badge" alt="Java 21+" />
    <img src="https://img.shields.io/badge/License-All_Rights_Reserved-8A1C1C?style=for-the-badge" alt="All Rights Reserved" />
  </p>
</div>

---

## Overview

**Phobia Hardcore Core** is the custom Fabric `1.21.1` engine powering the **[Phobia Hardcore](https://github.com/ChevunoWorks/phobia-hardcore)** modpack by **Chevuno Works**. Built from scratch with Java 21 and Fabric Mixins, it transforms Minecraft into a streamer-grade co-op horror hardcore series with bespoke UI, original copyright-free orchestral/foley sound design, fair anti-cheat hardcore guards, and stream-safe horror systems.

### Key Features

- **Bespoke AAA Title Screen &amp; Unified Menu Branding**
  - Rotating 360° Blood-Moon twilight panorama with drifting crimson &amp; gold embers across **all** menus (`Title`, `Singleplayer`, `Multiplayer`, `Options`, `Pause`).
  - Carved pixel-art logo, non-blocking live server status ping card, and a real-time 3D adult player showcase tracking your cursor.
- **3-Lives Co-Op Hardcore HUD &amp; Cinematic Queue**
  - Clean obsidian-and-gold scoreboard panel displaying attempt number, day counter, team record, player faces, death tally, and remaining hearts.
  - Priority FIFO cinematic banners (zero HUD overlap!) for **Boss Defeated**, **Life Lost**, **Final Death (0/3)**, **Angelic Revival**, **Episode/Class Intro**, **Dawn Survived**, **Horde Alert**, and **Dimension Entry**, plus a curved directional hit indicator.
- **17 Original Copyright-Free `.ogg` Audio Tracks**
  - Hand-synthesized orchestral stingers, boss themes, dimensional ambiences, tremors, cliff winds, and horror cues — 100% safe for YouTube, Twitch &amp; Kick monetization.
- **Guaranteed Large-Continent Spawn Finder (`ContinentalSpawnFinder`)**
  - Pure-math golden-angle spiral over biome noise up to 6,400 blocks with 200×200 + 320×320 anti-small-island verification so new Singleplayer and Server worlds always start on a genuine large continent (zero oceans, zero tiny islands), plus `/hc_relocate_continent`.
- **Stream-Safe Isolated Horror (`CosmicHorrorCameraGuard`)**
  - Routes `Cosmic Horror`'s camera scare strictly per-player via S2C at `5×` rarer frequency (`25m` cooldown, `10m` login grace) — never fires on the host or menu.
  - Replaces `Cosmic Horror`'s host-IP sign with a **per-player approximate regional city + guaranteed-FAKE regional IP** (`A.B.rand.rand != realIP`) — keeps the psychological scare while **never leaking real IPs on live streams** (fully configurable via `config/phobia_hardcore_core.json`).
- **Hardcore Anti-Cheat Teleport Guard (`ServerTpGuard`)**
  - Blocks `/tpa`, `/tpaccept`, `/tpahere`, `/tpaall`, `/tpask`, `/back` (and non-OP `/tp`) whenever the sender or target is knocked out, dead, or in Spectator mode — plus enforces a **4-minute Post-Death Cooldown** after losing a life so players cannot instantly teleport back to their grave.
- **Downed Crawling &amp; Anti-Desync Revival (`Hardcore Revival` Integration)**
  - Knocked-out players crawl smoothly in prone `SWIMMING` pose toward teammates without rubberbanding, with hold-`[SPACE]` (3s) or `/rendirse` (`/giveup`) surrender and bulletproof standing-pose sync on respawn and chunk re-entry.
- **Tactical Horror &amp; Fair Progression Systems**
  - **Universal Stalker Creepers (`0.90s` Fuse):** Creepers stalk silently behind you and ignite only when you turn to face them.
  - **Atmospheric Phobias (`/fobias`):** Optional Acrophobia cliff-wind vertigo and Seismophobia deep-cave tremors.
  - **Day-1 Threat Shield:** Prevents unfair endgame bosses and apex stalkers from ambushing fresh spawns on Day 1 (`dayTime < 24000`) while lifting automatically at Day 2 dawn.
  - **Sanity-Free Dark-Cave Mobs:** Suppresses `Sanity: Renewed`'s HUD/drain while preserving `Rotting Stalker` and `Sneaking Terror` as rare, balanced nocturnal/cave predators from Day 2 onward.
  - **Safe Interdimensional Landings**, **`/hc_advance_dawn`**, **`/hc_clear_trinkets`**, and **Smooth Optical Zoom (`C` + Scroll)**.

---

## Screenshots

<p align="center">
  <img src="https://raw.githubusercontent.com/ChevunoWorks/phobia-hardcore-core/main/docs/images/01_title_screen_phobia_hardcore.png" alt="Bespoke Title Screen" width="49%" />
  <img src="https://raw.githubusercontent.com/ChevunoWorks/phobia-hardcore-core/main/docs/images/05_hud_bossbars_and_dawn.png" alt="HUD and Dawn Banner" width="49%" />
  <img src="https://raw.githubusercontent.com/ChevunoWorks/phobia-hardcore-core/main/docs/images/03_angel_revive_3lives.png" alt="Angelic Revival" width="49%" />
  <img src="https://raw.githubusercontent.com/ChevunoWorks/phobia-hardcore-core/main/docs/images/04_final_death_cinematic.png" alt="Final Death Cinematic" width="49%" />
</p>

---

## Commands &amp; Keybinds

| Command / Key | Description |
| :--- | :--- |
| `C` + Scroll Wheel | Smooth optical zoom with dynamic sensitivity |
| `/rendirse` or `/giveup` | Accept fate while knocked out (or hold `SPACE` for 3s) |
| `/animaciones [on\|off\|test_*]` | Toggle or preview cinematic HUD banners &amp; sounds |
| `/fobias [on\|off\|test_vertigo\|test_temblor]` | Configure atmospheric vertigo &amp; deep-cave tremors |
| `/hc_relocate_continent [true\|false]` *(OP)* | Relocate current world spawn to a verified large continent |
| `/hc_test_geosign` *(OP)* | Test the stream-safe regional city + fake regional IP sign |
| `/hc_advance_dawn` *(OP)* | Advance cleanly to the next day's dawn without resetting day count |
| `/hc_clear_trinkets <player>` *(OP)* | Clear Trinkets &amp; backpack slots cleanly on hardcore world resets |

---

## License &amp; Content Creators (Streamers / YouTubers)

**Copyright © 2026 ChevunoWorks — All Rights Reserved.**

- **You ARE explicitly permitted and welcomed** to play, stream, record, and monetize gameplay videos, shorts, and series on YouTube, Twitch, Kick, TikTok, or any platform — all 17 custom audio tracks are 100% DMCA-free. Please link back to the official **ChevunoWorks** CurseForge/Modrinth pages in your description.
- **You are NOT permitted** to re-upload, clone, redistribute, modify, or sell this mod, its original audio/art assets, or bundled configs as your own project or inside third-party modpacks without explicit written permission from **ChevunoWorks**.

---

<details>
<summary><b>Español — Resumen de Phobia Hardcore Core</b></summary>

**Phobia Hardcore Core** es el motor oficial para Fabric `1.21.1` creado por **ChevunoWorks** (`All Rights Reserved`). Incluye menú Luna de Sangre con personaje 3D, HUD de 3 vidas y récords, **17 pistas `.ogg` originales sin copyright**, **Spawn Garantizado en Continente Grande**, **Bloqueo Anti-Cheat de `/tpa`** (derribado, muerto/espectador y 4 minutos post-muerte), susto regional **100% seguro para streams** (ciudad aproximada + IP regional falsa), arrastre derribado sin desync, Stalker Creepers (`0.90s`), Escudo de Día 1 y Zoom suave (`C`). **100% libre y bienvenido para streamers y creadores de contenido.**

</details>
