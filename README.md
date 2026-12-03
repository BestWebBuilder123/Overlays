# Astra Client — Flarial-inspired Android overlay

Astra is an independent Android companion overlay inspired by the clean floating-client style. It is not the official Flarial app, does not include Flarial's proprietary code, and does not inject into or patch Minecraft.

## Minecraft package support
- Checks the supplied Minecraft APK package ID `sdevtech.original` first.
- Falls back to the standard `com.mojang.minecraftpe` package.
- Discovers the launch activity through Android's package manager; no activity class name is hard-coded.
- Starts the overlay before launching Minecraft.

## Working overlay modules
- **Dynamic Crosshair** — draws a screen-centre marker. It is not connected to Minecraft aim data.
- **Session Timer** — displays elapsed time from when enabled.
- **Display Refresh HUD** — reports Android display refresh rate in Hz, not in-game FPS.
- **Battery HUD** — reports device battery percentage and charging status.
- **Movable floating button** — opens the module panel and can be dragged around the screen.

## Important limitations
This is an external Android overlay, not a native Minecraft mod. It cannot read Minecraft's private world state or provide game FPS, coordinates, X-ray/ESP, freecam, reach, auto-click, or other game-integrated features. The supplied Minecraft APK's old `com.modscraft.mcpepatch` overlay code remains inside that APK. The Astra bubble can be moved over its visible button, but this only covers it visually; it does not remove the old code.

## Build
GitHub Actions builds a debug APK when changes are pushed to `main`. Open **Actions** → **Build Astra Client APK** → the newest successful run → download `AstraClient-debug`.

## Install and use
1. Install the debug APK on Android.
2. Open Astra Client and grant **Display over other apps** permission.
3. Tap **Open Minecraft**. Astra checks `sdevtech.original` first, then `com.mojang.minecraftpe`.
4. Tap the floating Astra bubble to open modules. Drag it over the old badge if you want to cover the visible button.
