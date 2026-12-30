# Changelog — Phobia Hardcore Core

## [4.2.0] - 2026-12-30
### Added
- **Guaranteed Large-Continent Spawn Finder (`ContinentalSpawnFinder`):** Pure-math golden-angle spiral over biome noise up to 6,400 blocks with a 200x200 + 320x320 anti-small-island continental footprint check (8/8 inner ring at 48b, >=15/17 at 96b, >=3/4 cardinal at 160b), physical natural-ground & anti-floating-island verification, and `/hc_relocate_continent [movePlayers]` with persistent offline-player arrival relocation.
- **Isolated Per-Player Cosmic Horror Guard (`CosmicHorrorHauntingMixin` + `CosmicHorrorCameraGuard`):** Prevents Cosmic Horror's camera scare from ever executing on the server/host OS for another player; lowers frequency 10x with 15-minute login grace and 45-minute per-player cooldown, routing strictly via targeted S2C packet only to the rolled player's client while in-world. Neutralizes `triggerIpSign()` / `ip-api` host IP leaks and suppresses the obsolete IP warning modal (`CosmicHorrorWarningSuppressMixin`).
- **`PhobiaMixinPlugin`:** Optional third-party mixins (`sanity_renewed`, `cosmichorror`, `hardcorerevival`) only load when the target mod is present, ensuring clean standalone execution.

### Changed / Removed
- **Removed 2D Screen Spiders (`ArachnophobiaOverlay`):** Removed crawling 2D screen/menu spiders and their Pause Menu toggle button (leaving 2 centered toggles: `Animaciones` & `Fobias`).
- Updated Title Screen version badge to `PHOBIA HARDCORE v15.1`.

## [4.1.0] - 2026-12-29
### Added
- Sanity-free Mixins (`SanityHudDisableMixin`, `SanityPostChainDisableMixin`, `SanityInnerEntityFreeMixin`, `SanityProcessorTargetMixin`, `SanityTargetGoalMixin`) keeping `Rotting Stalker` and `Sneaking Terror` as rare, balanced nocturnal/dark-cave predators from Day 2 onward without sanity HUD clutter.
- `/hc_advance_dawn` server command to advance sleep cleanly to the next dawn without resetting Day 1.
- Updated `PhobiaTitleScreen` footer to `v15.0` and polished splash texts.

## [4.0.4] - 2026-12-27
### Added
- Hardened Day-1 Threat Shield (`ServerEntityEvents.ENTITY_LOAD`) suppressing early endgame bosses & extreme stalkers during Day 1 (`dayTime < 24000`) while lifting cleanly at Day 2.
- Bulletproof `Hardcore Revival` standing-pose sync across respawns and chunk re-tracking (`AFTER_RESPAWN` + `START_TRACKING`).
- Unified Blood-Moon global panorama across all menus, adult 3D player showcase, and 17 original copyright-free `.ogg` audio tracks.
