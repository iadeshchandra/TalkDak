package app.talkdak.dialer.preset

import android.content.Context

/** Loads bundled preset packs. Assets come straight from repo data/providers/
 *  via sourceSets (app/build.gradle.kts) — one source of truth, no drift.
 *  Signed-bundle updates replace this loader later (docs/PRESET-SYSTEM.md). */
class PresetRepository(private val context: Context) {
    fun loadPacks(): List<CountryPack> =
        listOf("bd.json", "in.json", "global.json").mapNotNull { file ->
            runCatching {
                context.assets.open(file).bufferedReader().use { it.readText() }
            }.getOrNull()?.let { PresetParser.parseCountryPack(it) }
        }
}
