# Astra Client

Astra Client is an Android companion overlay for Minecraft Bedrock. It is not a native Minecraft client or an injected game mod.

## Available overlay modules
- **Dynamic Crosshair** — draws a screen-centre marker. It is not connected to Minecraft aim data.
- **Session Timer** — displays elapsed time from when enabled.
- **Display Refresh HUD** — reports Android display refresh rate in Hz, not in-game FPS.
- **Battery HUD** — reports device battery percentage and charging status.
- **Movable floating button** — opens the module panel and can be dragged around the screen.

## Minecraft launch
The main screen checks for the Minecraft Bedrock package `com.mojang.minecraftpe` and provides an **Open Minecraft** button. If Android's overlay permission has not been granted, Astra asks for it and then launches Minecraft when you return to Astra.

## Not included
Game FPS, coordinates, X-ray/ESP, freecam, reach, auto-click, and other game-state modules are not implemented. Those require integration with the Minecraft game itself; Astra does not read private game state or modify the game APK. The old `com.modscraft.mcpepatch` component remains inside the supplied Minecraft APK and is not removed by this app.

## Build
GitHub Actions builds a debug APK when changes are pushed to `main`. Open **Actions** → **Build Astra Client APK** → the successful run → download `AstraClient-debug`.

## Install
1. Install the debug APK on Android.
2. Open Astra Client and grant **Display over other apps** permission.
3. Tap **Open Minecraft** to start the game with Astra's overlay running.
4. Tap the floating Astra bubble to open the module panel.
