package eradication.pridelasers.config

import arc.util.serialization.Jval
import arc.util.serialization.Jval.Jformat
import eradication.pridelasers.PrideFlags
import eradication.pridelasers.normalizeHex

internal class FlagDefinition(val id: String, val title: String, val colors: List<String>)

internal class PrideConfig {
    var autoEnableInJune: Boolean = true
    var otherBeams: String = "rainbow"
    var forceProjectors: String = "selected"
    val unitFlags: MutableMap<String, String> = linkedMapOf("corvus" to "selected", "vela" to "selected")
    val flags: MutableMap<String, FlagDefinition> = linkedMapOf()

    companion object {
        fun parse(text: String): PrideConfig {
            val root = Jval.read(text)

            require(root.isObject) { "Configuration must be a JSON object" }

            for(entry in root.asObject()){
                when(entry.key){
                    "autoEnableInJune", "otherBeams", "forceProjectors", "unitFlags", "flags" -> {}
                    else -> throw IllegalArgumentException("Unknown advanced setting '${entry.key}'")
                }
            }

            val config = defaults()
            val june = root.get("autoEnableInJune")

            if(june != null){
                require(june.isBoolean) { "autoEnableInJune must be a boolean" }

                config.autoEnableInJune = june.asBool()
            }

            config.otherBeams = string(root, "otherBeams", config.otherBeams).ifBlank { "rainbow" }
            config.forceProjectors = string(root, "forceProjectors", config.forceProjectors).ifBlank { "selected" }

            root.get("unitFlags")?.let { t -> readUnits(t, config) }
            root.get("flags")?.let { t -> readFlags(t, config) }

            return config
        }

        fun defaults(): PrideConfig {
            val config = PrideConfig()

            for(flag in PrideFlags.builtIn){
                config.flags[flag.id] = FlagDefinition(flag.id, flag.title, flag.hex)
            }

            return config
        }

        private fun readUnits(units: Jval, config: PrideConfig){
            require(units.isObject) { "unitFlags must be an object" }

            config.unitFlags.clear()

            for(entry in units.asObject()){
                val value = entry.value

                require(entry.key.isNotBlank() && value != null && value.isString){
                    "Invalid unit policy '${entry.key}': expected a name and a string policy"
                }

                config.unitFlags[entry.key] = value.asString()
            }
        }

        private fun readFlags(flags: Jval, config: PrideConfig){
            require(flags.isArray) { "flags must be an array" }

            for(entry in flags.asArray()){
                require(entry.isObject) { "Flag definitions must be objects" }

                val id = string(entry, "id", "").trim()
                val values = entry.get("colors")

                require(id.isNotBlank() && values != null && values.isArray) { "Flag definitions require an id and a colors array" }

                val array = values.asArray()
                val colors = ArrayList<String>(array.size)

                require(!array.isEmpty) { "Flag '$id' must have at least one colour" }

                for(value in array){
                    val hex = if(value.isString) normalizeHex(value.asString()) else null

                    colors.add(requireNotNull(hex) { "Flag '$id' contains an invalid hex colour" })
                }

                config.flags[id] = FlagDefinition(id, string(entry, "title", id), colors)
            }
        }

        fun encode(config: PrideConfig): String {
            val root = Jval.newObject()

            root.put("autoEnableInJune", config.autoEnableInJune)
            root.put("otherBeams", config.otherBeams)
            root.put("forceProjectors", config.forceProjectors)

            val units = Jval.newObject()

            for((name, policy) in config.unitFlags) units.put(name, policy)

            root.put("unitFlags", units)

            val flags = Jval.newArray()

            for(flag in config.flags.values){
                val entry = Jval.newObject()
                val colors = Jval.newArray()

                entry.put("id", flag.id)
                entry.put("title", flag.title)

                for(color in flag.colors) colors.add(color)

                entry.put("colors", colors)
                flags.add(entry)
            }

            root.put("flags", flags)

            return root.toString(Jformat.formatted)
        }

        private fun string(root: Jval, key: String, fallback: String): String {
            val value = root.get(key) ?: return fallback

            require(value.isString) { "$key must be a string" }

            return value.asString()
        }
    }
}
