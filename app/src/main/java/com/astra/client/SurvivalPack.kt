package com.astra.client

import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Builds a self-contained Bedrock behavior pack using the stable @minecraft/server API.
 * The pack is exported through Android's document picker; Astra does not need broad storage access.
 */
object SurvivalPack {
    private val manifest = """
        {
          "format_version": 2,
          "header": {
            "name": "Astra Survival HUD",
            "description": "Survival information HUD: coordinates, chunk coordinates, nearby entity count, biome, dimension, time and light.",
            "uuid": "7e51a4c6-94f3-4a3e-b8d9-8a6d0f4a2c11",
            "version": [1, 0, 0],
            "min_engine_version": [1, 26, 0]
          },
          "modules": [
            {
              "type": "data",
              "uuid": "ab2195f4-0f13-42e6-aee0-7c4bfa2e65d1",
              "version": [1, 0, 0]
            },
            {
              "type": "script",
              "language": "javascript",
              "uuid": "c2e9f740-7b2a-4f6d-a019-6ef33b4b9d20",
              "version": [1, 0, 0],
              "entry": "scripts/main.js"
            }
          ],
          "dependencies": [
            {
              "module_name": "@minecraft/server",
              "version": "2.10.0"
            }
          ]
        }
    """.trimIndent()

    private val script = """
        import { world, system } from "@minecraft/server";

        function safeRead(read, fallback = "?") {
          try {
            const value = read();
            return value === undefined || value === null ? fallback : String(value);
          } catch {
            return fallback;
          }
        }

        system.runInterval(() => {
          for (const player of world.getAllPlayers()) {
            try {
              const loc = player.location;
              const dim = player.dimension;
              const x = Math.floor(loc.x);
              const y = Math.floor(loc.y);
              const z = Math.floor(loc.z);
              const chunkX = Math.floor(x / 16);
              const chunkZ = Math.floor(z / 16);
              const entities = dim.getEntities({
                location: loc,
                maxDistance: 64
              }).length;
              const biome = safeRead(() => dim.getBiome(loc), "unknown");
              const light = safeRead(() => dim.getLightLevel(loc), "?");
              const time = world.getTimeOfDay();
              const clock = String(Math.floor((time % 24000) / 1000)).padStart(2, "0")
                + ":" + String(Math.floor(((time % 24000) % 1000) * 60 / 1000)).padStart(2, "0");
              const dimension = dim.id.replace("minecraft:", "");
              const line1 = "§bXYZ §f" + x + " " + y + " " + z
                + " §8| §bCHUNK §f" + chunkX + " " + chunkZ
                + " §8| §bENTITIES §f" + entities;
              const line2 = "§b" + biome + " §8| §f" + dimension
                + " §8| §bTIME §f" + clock + " §8| §bLIGHT §f" + light;
              player.onScreenDisplay.setActionBar(line1 + "\n" + line2);
            } catch {
              // A player may change dimensions or leave while this tick is running.
            }
          }
        }, 20);
    """.trimIndent()

    fun writeTo(output: OutputStream) {
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json"))
            zip.write(manifest.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("scripts/main.js"))
            zip.write(script.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
    }
}
