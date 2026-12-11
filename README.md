# Rock 'N Roll Racing Mobile

Dedicated Android launcher and SNES frontend for Rock 'N Roll Racing.

## Included in the current build
- Landscape, immersive Android launcher.
- User selects their own `.sfc` / `.smc` ROM; no copyrighted ROM is bundled.
- Snes9x Libretro core for arm64-v8a and armeabi-v7a is downloaded during CI build.
- LibretroDroid OpenGL frontend, sound, save directory and sharp scaling.
- Multi-touch overlay with D-pad, L/R steering, B gas, A fire, X nitro and Start.
- Drag-and-drop control editor with per-button size and opacity.
- Local two-player layout routes touch input to separate SNES controller ports.
- Wi-Fi host/join input relay and Bluetooth RFCOMM host/join input relay.

## Multiplayer setup
- Local 2P uses the game's native two-controller mode; select the two-player mode in the launcher.
- Wi-Fi: both devices must be on the same LAN and load the exact same ROM. Host creates a match and shares the shown IP; client enters that IP.
- Bluetooth: pair both Android devices in system Bluetooth settings first. Host starts a server; client selects the paired host device.
- Network play relays controller events. It is not rollback netcode; latency and compatibility need testing on actual devices and may depend on the network and matching ROM revision.

## Build
GitHub Actions downloads the Snes9x Android core for both supported ABIs and packages the APK. Build artifacts are attached to each successful Actions run.

## Legal
No game ROM is distributed. Users must supply a legally obtained ROM. Keep upstream notices and licenses for LibretroDroid and Snes9x with redistributed builds.