# Rock 'N Roll Racing Mobile

A dedicated Android launcher and SNES frontend for **Rock 'N Roll Racing**.

## Implemented
- Android landscape/fullscreen launcher.
- User-selected .sfc / .smc ROM; no game ROM is included.
- Snes9x Libretro core is downloaded by the APK workflow for arm64-v8a and armeabi-v7a.
- LibretroDroid frontend with OpenGL rendering, audio, save directory, and sharp pixel scaling.
- On-screen multi-touch controls: D-pad, L/R, B, A, X, Start.
- Drag-and-drop control editor with per-control size and opacity settings.
- Pause dialog and persistent ROM selection.

## Multiplayer status
- The Snes9x core supports the game's native two-controller mode. The current touch overlay is connected to controller port 1 only; a complete second on-screen controller is still being built.
- Bluetooth and Wi-Fi play require a peer input-sync layer and device-to-device testing. They are not implemented yet and are not advertised as working.

## Build
GitHub Actions downloads the official Snes9x Android core binaries and packages them into the APK for arm64-v8a and armeabi-v7a. The game ROM remains user-provided.

## Legal
This repository does not distribute Rock 'N Roll Racing ROM data. Users must provide their own ROM. The Android frontend and Snes9x core are third-party components; their upstream licenses and notices must be retained with redistributed builds.