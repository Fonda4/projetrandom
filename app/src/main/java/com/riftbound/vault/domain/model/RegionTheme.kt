package com.riftbound.vault.domain.model

/**
 * 10 selectable app-wide Runeterra regional themes (selected exclusively in SettingsScreen).
 * Domain semantic colors ([com.riftbound.vault.ui.theme.ArcaneDomainPalette]) remain invariant.
 */
enum class RegionTheme(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val isLight: Boolean,
    val catalogRegionKeys: List<String>,
    val crestUrl: String
) {
    HEXTECH(
        id = "hextech",
        displayName = "Hextech",
        subtitle = "Piltover & Zaun (Défaut)",
        isLight = false,
        catalogRegionKeys = listOf("Piltover", "Zaun"),
        crestUrl = "https://universe.leagueoflegends.com/images/piltover_crest_icon.png"
    ),
    IXTAL(
        id = "ixtal",
        displayName = "Ixtal",
        subtitle = "Émeraude & Jade élémentaire",
        isLight = false,
        catalogRegionKeys = listOf("Ixtal"),
        crestUrl = "https://universe.leagueoflegends.com/images/ixtal_crest_icon.png"
    ),
    IONIA(
        id = "ionia",
        displayName = "Ionia",
        subtitle = "Cerisier & Sarcelle spirituelle",
        isLight = false,
        catalogRegionKeys = listOf("Ionia"),
        crestUrl = "https://universe.leagueoflegends.com/images/iona_crest_icon.png"
    ),
    FRELJORD(
        id = "freljord",
        displayName = "Freljord",
        subtitle = "Glacier & Givre boréal",
        isLight = false,
        catalogRegionKeys = listOf("Freljord"),
        crestUrl = "https://universe.leagueoflegends.com/images/freljord_crest_icon.png"
    ),
    DEMACIA(
        id = "demacia",
        displayName = "Demacia",
        subtitle = "Marbre Pétricite, Bleu Roi & Or",
        isLight = true,
        catalogRegionKeys = listOf("Demacia"),
        crestUrl = "https://universe.leagueoflegends.com/images/demacia_crest_icon.png"
    ),
    SHADOW_ISLES(
        id = "shadow_isles",
        displayName = "Îles Obscures",
        subtitle = "Brume spectrale & Obsidienne",
        isLight = false,
        catalogRegionKeys = listOf("Shadow Isles"),
        crestUrl = "https://universe.leagueoflegends.com/images/shadow_isles_crest_icon.png"
    ),
    NOXUS(
        id = "noxus",
        displayName = "Noxus",
        subtitle = "Pourpre impérial & Acier",
        isLight = false,
        catalogRegionKeys = listOf("Noxus"),
        crestUrl = "https://universe.leagueoflegends.com/images/noxus_crest_icon.png"
    ),
    SHURIMA(
        id = "shurima",
        displayName = "Shurima",
        subtitle = "Disque Solaire & Sable d'or",
        isLight = false,
        catalogRegionKeys = listOf("Shurima"),
        crestUrl = "https://universe.leagueoflegends.com/images/shurima_crest_icon.png"
    ),
    THE_VOID(
        id = "the_void",
        displayName = "Néant",
        subtitle = "Abysse violet & Magenta",
        isLight = false,
        catalogRegionKeys = listOf("The Void"),
        crestUrl = "https://universe.leagueoflegends.com/images/void_crest_icon.png"
    ),
    TARGON(
        id = "targon",
        displayName = "Targon",
        subtitle = "Indigo céleste & Argent astral",
        isLight = false,
        catalogRegionKeys = listOf("Mount Targon"),
        crestUrl = "https://universe.leagueoflegends.com/images/mt_targon_crest_icon.png"
    );

    companion object {
        fun fromId(id: String?): RegionTheme =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: HEXTECH
    }
}

data class RuneterraRegionInfo(
    val key: String,
    val displayName: String,
    val crestUrl: String
)

/**
 * All 13 Runeterra regions present in the Riftbound catalog tags, used for Catalog exploration,
 * CardDetail region badges, SQL primaryRegion detection, and offline crest caching.
 */
object RuneterraRegionCatalog {

    val allRegions: List<RuneterraRegionInfo> = listOf(
        RuneterraRegionInfo("Ionia", "Ionia", "https://universe.leagueoflegends.com/images/iona_crest_icon.png"),
        RuneterraRegionInfo("Noxus", "Noxus", "https://universe.leagueoflegends.com/images/noxus_crest_icon.png"),
        RuneterraRegionInfo("Demacia", "Demacia", "https://universe.leagueoflegends.com/images/demacia_crest_icon.png"),
        RuneterraRegionInfo("Piltover", "Piltover", "https://universe.leagueoflegends.com/images/piltover_crest_icon.png"),
        RuneterraRegionInfo("Zaun", "Zaun", "https://universe.leagueoflegends.com/images/zaun_crest_icon.png"),
        RuneterraRegionInfo("Bilgewater", "Bilgewater", "https://universe.leagueoflegends.com/images/bilgewater_crest_icon.png"),
        RuneterraRegionInfo("Shurima", "Shurima", "https://universe.leagueoflegends.com/images/shurima_crest_icon.png"),
        RuneterraRegionInfo("Freljord", "Freljord", "https://universe.leagueoflegends.com/images/freljord_crest_icon.png"),
        RuneterraRegionInfo("Bandle City", "Bandle City", "https://universe.leagueoflegends.com/images/bandle_city_crest_icon.png"),
        RuneterraRegionInfo("Mount Targon", "Targon", "https://universe.leagueoflegends.com/images/mt_targon_crest_icon.png"),
        RuneterraRegionInfo("Shadow Isles", "Îles Obscures", "https://universe.leagueoflegends.com/images/shadow_isles_crest_icon.png"),
        RuneterraRegionInfo("The Void", "Néant", "https://universe.leagueoflegends.com/images/void_crest_icon.png"),
        RuneterraRegionInfo("Ixtal", "Ixtal", "https://universe.leagueoflegends.com/images/ixtal_crest_icon.png")
    )

    // Ordered so multi-word regions match before shorter tokens, matching MIGRATION_5_6 SQL CASE
    private val detectionOrder: List<String> = listOf(
        "Shadow Isles",
        "Mount Targon",
        "The Void",
        "Bandle City",
        "Bilgewater",
        "Freljord",
        "Demacia",
        "Shurima",
        "Piltover",
        "Noxus",
        "Ionia",
        "Ixtal",
        "Zaun"
    )

    private val byKeyLower: Map<String, RuneterraRegionInfo> =
        allRegions.associateBy { it.key.lowercase() }

    val allCrestUrls: List<String> =
        (allRegions.map { it.crestUrl } + RegionTheme.entries.map { it.crestUrl }).distinct()

    fun findByKey(key: String?): RuneterraRegionInfo? =
        key?.trim()?.lowercase()?.let { byKeyLower[it] }

    fun detectPrimaryRegion(tags: List<String>): String? {
        if (tags.isEmpty()) return null
        val lowerTags = tags.map { it.trim().lowercase() }
        for (regionKey in detectionOrder) {
            val target = regionKey.lowercase()
            if (lowerTags.any { it == target || it.contains(target) }) {
                return regionKey
            }
        }
        return null
    }
}
