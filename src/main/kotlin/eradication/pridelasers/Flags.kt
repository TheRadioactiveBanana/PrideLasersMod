package eradication.pridelasers

import arc.graphics.Color

/**
 * A named palette of stripes. Colours are stored as hex strings so the exact
 * configuration can be written back to disk without losing precision.
 */
internal class PrideFlag(val id: String, val title: String, val hex: List<String>) {
    val colors: Array<Color> = Array(hex.size) { Color.valueOf(hex[it]) }

    init {
        require(hex.isNotEmpty()) { "Flag '$id' must have at least one colour." }
    }

    fun color(index: Int): Color = colors[Math.floorMod(index, colors.size)]
}

/** The flags that existed in Eradication Client. */
internal object PrideFlags {
    val builtIn: List<PrideFlag> = listOf(
        PrideFlag("rainbow", "Rainbow", listOf("e40303", "ff8c00", "ffed00", "008026", "004dff", "750787")),
        PrideFlag("trans", "Trans", listOf("5bcefa", "f5a9b8", "ffffff", "f5a9b8", "5bcefa")),
        PrideFlag("lesbian", "Lesbian", listOf("d52d00", "ff9a56", "ffffff", "d362a4", "a30262")),
        PrideFlag("gay", "Gay men", listOf("078d70", "26ceaa", "98e8c1", "ffffff", "7bade2", "5049cc", "3d1a78")),
        PrideFlag("bisexual", "Bisexual", listOf("d60270", "d60270", "9b4f96", "0038a8", "0038a8")),
        PrideFlag("pansexual", "Pansexual", listOf("ff218c", "ffd800", "21b1ff")),
        PrideFlag("asexual", "Asexual", listOf("000000", "a3a3a3", "ffffff", "800080")),
        PrideFlag("aromantic", "Aromantic", listOf("3da542", "a7d379", "ffffff", "a9a9a9", "000000")),
        PrideFlag("nonBinary", "Non-binary", listOf("fff430", "ffffff", "9c59d1", "000000")),
        PrideFlag("genderfluid", "Genderfluid", listOf("ff75a2", "ffffff", "be18d6", "000000", "333ebd")),
        PrideFlag("genderqueer", "Genderqueer", listOf("b57edc", "ffffff", "4a8123")),
        PrideFlag("agender", "Agender", listOf("000000", "b9b9b9", "ffffff", "b8f483", "ffffff", "b9b9b9", "000000"))
    )

    val rainbow: PrideFlag get() = builtIn.first { it.id == "rainbow" }
}

/** Returns a 6- or 8-digit lowercase hex colour, or null if the input is invalid. */
internal fun normalizeHex(value: String): String? {
    val cleaned = value.trim().removePrefix("#").lowercase()
    if(cleaned.length != 6 && cleaned.length != 8) return null
    if(cleaned.any { it !in "0123456789abcdef" }) return null
    return cleaned
}
