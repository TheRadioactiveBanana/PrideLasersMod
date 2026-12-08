package eradication.pridelasers

import arc.math.Rand
import arc.util.Log
import eradication.pridelasers.config.PrideConfig
import eradication.pridelasers.config.PrideSettings

internal object PridePalettes {
    private val rand: Rand = Rand()
    private var byId: Map<String, PrideFlag> = emptyMap()
    private var byLowerId: Map<String, PrideFlag> = emptyMap()

    var flags: List<PrideFlag> = emptyList()
        private set

    fun load(config: PrideConfig){
        val parsed = LinkedHashMap<String, PrideFlag>()

        for(flag in PrideFlags.builtIn) parsed[flag.id] = flag

        for(def in config.flags.values){
            val colors = def.colors.mapNotNull(::normalizeHex)

            if(colors.isEmpty()){
                Log.warn("Pride Lasers: flag '@' has no valid colours; ignoring it.", def.id)
                continue
            }

            try {
                parsed[def.id] = PrideFlag(def.id, def.title, colors)
            }catch(_: IllegalArgumentException){
                Log.warn("Pride Lasers: failed to parse flag '@'; ignoring it.", def.id)
            }
        }

        if(parsed.isEmpty()) parsed["rainbow"] = PrideFlags.rainbow

        val lowerIds = HashMap<String, PrideFlag>()

        for(flag in parsed.values) lowerIds.getOrPut(flag.id.lowercase()){ flag }

        byId = parsed
        byLowerId = lowerIds
        flags = parsed.values.toList()
    }

    fun parse(raw: String, fallback: FlagPolicy): FlagPolicy {
        val value = raw.trim()

        return when(value.lowercase()){
            "" -> fallback
            "off", "none", "disabled" -> FlagPolicy.Off
            "selected" -> FlagPolicy.Selected
            "random" -> FlagPolicy.Random
            "rainbow" -> FlagPolicy.Rainbow
            else -> {
                val flag = find(value)

                if(flag == null){
                    Log.warn("Pride Lasers: unknown flag or policy '@'; using the fallback.", raw)
                    fallback
                }else{
                    FlagPolicy.Fixed(flag.id)
                }
            }
        }
    }

    private fun find(id: String): PrideFlag? {
        val value = id.trim()

        if(value.isEmpty()) return null

        return byId[value] ?: byLowerId[value.lowercase()]
    }

    fun selected(): PrideFlag? {
        val id = PrideSettings.flagId

        if(id.equals("random", ignoreCase = true)) return null

        return find(id)
    }

    private fun rainbow(): PrideFlag? = byId["rainbow"] ?: flags.firstOrNull()

    private fun random(seed: Long): PrideFlag? {
        if(flags.isEmpty()) return null
        if(flags.size == 1) return flags[0]

        rand.setSeed(seed)

        return flags[rand.nextInt(flags.size)]
    }

    inline fun resolve(policy: FlagPolicy, seed: () -> Long): PrideFlag? {
        return when(policy){
            FlagPolicy.Off -> null
            FlagPolicy.Rainbow -> rainbow()
            FlagPolicy.Selected -> selected() ?: random(seed())
            FlagPolicy.Random -> random(seed())
            is FlagPolicy.Fixed -> find(policy.flagId) ?: rainbow()
        }
    }
}
