package eradication.pridelasers

import arc.files.Fi
import arc.util.Log
import arc.util.serialization.Jval
import arc.util.serialization.Jval.Jformat

internal class FlagDefinition(val id: String, val title: String, val colors: List<String>)

/**
 * The mod's generic configuration. It lives in the mod's config folder and is
 * deliberately independent of the game's settings file: settings are per-user
 * overrides, this file describes which units, flags and beams exist.
 */
internal class PrideConfig {
    var enabled: Boolean? = null
    var autoEnableInJune = true
    var flag = "random"
    var otherBeams = "rainbow"
    val unitFlags: MutableMap<String, String> = linkedMapOf("corvus" to "selected", "vela" to "selected")
    val flags: MutableMap<String, FlagDefinition> = linkedMapOf()

    companion object {
        fun defaults(): PrideConfig {
            val config = PrideConfig()
            for(flag in PrideFlags.builtIn) {
                config.flags[flag.id] = FlagDefinition(flag.id, flag.title, flag.hex.toList())
            }
            return config
        }

        fun load(file: Fi, fallback: PrideConfig = defaults()): PrideConfig {
            if(!file.exists()) {
                write(file, fallback)
                return fallback
            }

            return try {
                val root = Jval.read(file.readString())
                if(!root.isObject) throw IllegalArgumentException("config root must be a JSON object")
                parse(root)
            }catch(t: Throwable) {
                Log.err("Failed to read Pride Lasers config at @. Keeping the previous configuration.", file.absolutePath())
                Log.err(t)
                fallback
            }
        }

        private fun parse(root: Jval): PrideConfig {
            val result = defaults()

            val enabledValue = root.get("enabled")
            if(enabledValue != null) {
                result.enabled = when {
                    enabledValue.isNull -> null
                    enabledValue.isBoolean -> enabledValue.asBool()
                    enabledValue.isString -> when(enabledValue.asString().trim().lowercase()) {
                        "auto", "june" -> null
                        "true", "on", "yes" -> true
                        "false", "off", "no" -> false
                        else -> null
                    }
                    else -> null
                }
            }

            result.autoEnableInJune = root.getBool("autoEnableInJune", result.autoEnableInJune)
            result.flag = root.getString("flag", result.flag).ifBlank { "random" }
            result.otherBeams = root.getString("otherBeams", result.otherBeams).ifBlank { "rainbow" }

            val units = root.get("unitFlags")
            if(units != null && units.isObject) {
                result.unitFlags.clear()
                for(entry in units.asObject()) {
                    val name = entry.key
                    val value = entry.value
                    if(value != null && value.isString && name.isNotBlank()) {
                        result.unitFlags[name] = value.asString()
                    }else{
                        Log.warn("Pride Lasers: ignoring unitFlags entry '@' (expected a string policy).", name)
                    }
                }
            }

            val flags = root.get("flags")
            if(flags != null && flags.isArray) {
                for(entry in flags.asArray()) {
                    if(!entry.isObject) continue

                    val id = entry.getString("id", entry.getString("name", "")).trim()
                    if(id.isBlank()) {
                        Log.warn("Pride Lasers: ignoring a flag definition without an id.")
                        continue
                    }

                    val colorValue = entry.get("colors")
                    if(colorValue == null || !colorValue.isArray) {
                        Log.warn("Pride Lasers: flag '@' has no colors array; ignoring it.", id)
                        continue
                    }

                    val colors = mutableListOf<String>()
                    for(value in colorValue.asArray()) {
                        val normalized = if(value.isString) normalizeHex(value.asString()) else null
                        if(normalized != null) colors.add(normalized)
                    }

                    if(colors.isEmpty()) {
                        Log.warn("Pride Lasers: flag '@' has no valid colours; ignoring it.", id)
                        continue
                    }

                    result.flags[id] = FlagDefinition(id, entry.getString("title", id), colors)
                }
            }

            return result
        }

        private fun write(file: Fi, config: PrideConfig) {
            try {
                val root = Jval.newObject()
                root.put("enabled", if(config.enabled == null) Jval.NULL else if(config.enabled == true) Jval.TRUE else Jval.FALSE)
                root.put("autoEnableInJune", config.autoEnableInJune)
                root.put("flag", config.flag)
                root.put("otherBeams", config.otherBeams)

                val units = Jval.newObject()
                config.unitFlags.forEach { (name, policy) -> units.put(name, policy) }
                root.put("unitFlags", units)

                val flags = Jval.newArray()
                for(flag in config.flags.values) {
                    val entry = Jval.newObject()
                    entry.put("id", flag.id)
                    entry.put("title", flag.title)
                    val colors = Jval.newArray()
                    flag.colors.forEach { colors.add(it) }
                    entry.put("colors", colors)
                    flags.add(entry)
                }
                root.put("flags", flags)

                file.parent().mkdirs()
                file.writeString(root.toString(Jformat.formatted) + "\n")
            }catch(t: Throwable) {
                Log.err("Failed to write default Pride Lasers config to @.", file.absolutePath())
                Log.err(t)
            }
        }
    }
}
