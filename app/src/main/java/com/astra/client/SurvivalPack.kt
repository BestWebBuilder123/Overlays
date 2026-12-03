package com.astra.client

import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Exports a configurable Bedrock behavior pack. The pack runs in Minecraft itself;
 * this Android app never attempts to inject into the game process.
 */
object SurvivalPack {
    private val manifest = """
        {
          "format_version": 2,
          "header": {
            "name": "Astra Survival HUD",
            "description": "Configurable survival information HUD for Bedrock.",
            "uuid": "7e51a4c6-94f3-4a3e-b8d9-8a6d0f4a2c11",
            "version": [1, 1, 0],
            "min_engine_version": [1, 26, 0]
          },
          "modules": [
            {
              "type": "data",
              "uuid": "ab2195f4-0f13-42e6-aee0-7c4bfa2e65d1",
              "version": [1, 1, 0]
            },
            {
              "type": "script",
              "language": "javascript",
              "uuid": "c2e9f740-7b2a-4f6d-a019-6ef33b4b9d20",
              "version": [1, 1, 0],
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

    fun writeTo(output: OutputStream, enabled: Set<String>) {
        val script = createScript(enabled)
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json"))
            zip.write(manifest.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("scripts/main.js"))
            zip.write(script.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
    }

    private fun createScript(enabled: Set<String>): String {
        val lines = mutableListOf<String>()
        if ("xyz" in enabled) lines.add("""top.push("§bXYZ §f" + x + " " + y + " " + z);""")
        if ("chunk" in enabled) lines.add("""top.push("§bCHUNK §f" + Math.floor(x / 16) + " " + Math.floor(z / 16));""")
        if ("entities" in enabled) lines.add("""top.push("§bENTITIES §f" + dim.getEntities({ location: loc, maxDistance: 64 }).length);""")
        if ("biome" in enabled) lines.add("""bottom.push("§bBIOME §f" + safeRead(() => dim.getBiome(loc).id, "unknown"));""")
        if ("dimension" in enabled) lines.add("""bottom.push("§bDIM §f" + dim.id.replace("minecraft:", ""));""")
        if ("time" in enabled) lines.add("""const t = world.getTimeOfDay(); const h = String(Math.floor((t % 24000) / 1000)).padStart(2, "0"); const m = String(Math.floor(((t % 24000) % 1000) * 60 / 1000)).padStart(2, "0"); bottom.push("§bTIME §f" + h + ":" + m);""")
        if ("light" in enabled) lines.add("""bottom.push("§bLIGHT §f" + safeRead(() => dim.getLightLevel(loc), "?"));""")
        val borderCode = if ("chunk_borders" in enabled) "if (tick % 40 === 0) drawChunkBorder(player, x, y, z);" else ""
        val featureCode = lines.joinToString("\n              ")
        return """
            import { world, system } from "@minecraft/server";

            function safeRead(read, fallback = "?") {
              try {
                const value = read();
                return value === undefined || value === null ? fallback : String(value);
              } catch {
                return fallback;
              }
            }

            function drawChunkBorder(player, x, y, z) {
              const baseX = Math.floor(x / 16) * 16;
              const baseZ = Math.floor(z / 16) * 16;
              const baseY = Math.floor(y);
              const points = [];
              for (let i = 0; i <= 16; i += 2) {
                points.push({ x: baseX + i, y: baseY + 0.15, z: baseZ });
                points.push({ x: baseX + i, y: baseY + 0.15, z: baseZ + 16 });
                points.push({ x: baseX, y: baseY + 0.15, z: baseZ + i });
                points.push({ x: baseX + 16, y: baseY + 0.15, z: baseZ + i });
              }
              for (const cx of [baseX, baseX + 16]) {
                for (const cz of [baseZ, baseZ + 16]) {
                  for (let dy = -4; dy <= 4; dy += 2) {
                    points.push({ x: cx + 0.15, y: baseY + dy, z: cz + 0.15 });
                  }
                }
              }
              for (const point of points) {
                try { player.spawnParticle("minecraft:basic_flame_particle", point); } catch { }
              }
            }

            let tick = 0;
            system.runInterval(() => {
              tick++;
              for (const player of world.getAllPlayers()) {
                try {
                  const loc = player.location;
                  const dim = player.dimension;
                  const x = Math.floor(loc.x);
                  const y = Math.floor(loc.y);
                  const z = Math.floor(loc.z);
                  const top = [];
                  const bottom = [];
                  ${featureCode}
                  ${borderCode}
                  const actionBar = [top.join(" §8| "), bottom.join(" §8| ")]
                    .filter(line => line.length > 0).join("\\n");
                  if (actionBar.length > 0) player.onScreenDisplay.setActionBar(actionBar);
                } catch {
                  // The player can change dimensions or leave while the HUD updates.
                }
              }
            }, 20);
        """.trimIndent()
    }
}
