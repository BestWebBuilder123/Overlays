# Astra Client

A lightweight Android floating module overlay for Minecraft Bedrock.

## Modules
- **Dynamic Crosshair** — draws a centered crosshair over the game. Crosshair color can be cycled in the module menu.
- **Session Timer** — displays elapsed session time.
- **Screen Refresh HUD** — shows Android display refresh rate in Hz. This is not the game's FPS.
- **Movable floating button** — opens the module panel and can be dragged over the old badge in the supplied Minecraft APK.

## Build
A GitHub Actions workflow builds the debug APK automatically when changes are pushed to `main`. Open the repository's **Actions** tab, choose **Build Astra Client APK**, and download the `AstraClient-debug` artifact from the successful run.

## Install
1. Install the debug APK on Android.
2. Grant **Display over other apps** permission when prompted.
3. Tap **Start Floating Client**.
4. Open Minecraft Bedrock.
5. Drag the Astra `A` bubble over the old floating badge if you want to cover it visually; tap Astra to open modules.

## Compatibility boundary
This is an external overlay companion, not a native Minecraft engine mod. It does not read private game state and cannot provide native modules such as X-ray, reach, freecam, coordinates, auto-click, or true game-FPS measurement. The supplied Minecraft APK's old `com.modscraft.mcpepatch` button remains embedded in that APK; Astra can cover it visually, but does not remove or alter Minecraft's embedded code.
