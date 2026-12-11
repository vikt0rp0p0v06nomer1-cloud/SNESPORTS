# Rock 'N Roll Racing Mobile

A single-game Android port/launcher for **Rock 'N Roll Racing (SNES)**, using a dedicated SNES emulator core.

## Scope
- One game only: Rock 'N Roll Racing.
- Landscape, fullscreen, SOCOM-style launcher and in-game touch editor.
- One-player and two-player modes.
- Two-player local split-screen (the SNES game's native two-player mode).
- Multiplayer transport targets: Bluetooth and Wi-Fi. These require synchronized emulator input/state; they are separate from the game's native split-screen mode.
- Touch layout: L/R steering, D-pad, B throttle, A fire, X nitro, Start pause.
- User selects their own legally obtained .sfc/.smc ROM. No game ROM is distributed.

## Emulator
The Android frontend will use a Snes9x-compatible Libretro core. The app will bundle the emulator core and frontend code only; it will not bundle game data.

## Multiplayer notes
- 1P: one local player.
- 2P split-screen: both SNES controllers on the same device.
- Bluetooth/Wi-Fi: planned peer-to-peer input synchronization. This requires testing latency, disconnect recovery, and deterministic frame pacing before being marked complete.

## Build
Android APK builds are produced by GitHub Actions.
