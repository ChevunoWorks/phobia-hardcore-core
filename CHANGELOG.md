# Changelog — Phobia Hardcore Core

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
