package eradication.pridelasers.config

import arc.Core
import arc.util.Log
import arc.util.serialization.Jval
import java.util.Calendar

internal object PrideSettings {
    const val enabledKey: String = "pride-lasers-enabled"
    const val flagKey: String = "pride-lasers-flag"
    const val shieldOpacityKey: String = "pride-lasers-shield-opacity"
    const val advancedKey: String = "pride-lasers-advanced"

    private val defaults: PrideConfig = PrideConfig.defaults()
    private var storedConfig: Any? = null
    private var parsedConfig: PrideConfig = defaults

    val defaultEnabled: Boolean
        get() = config.autoEnableInJune && Calendar.getInstance().get(Calendar.MONTH) == Calendar.JUNE

    const val defaultOpacity: Int = 25

    val enabled: Boolean
        get() = Core.settings.getBool(enabledKey)

    val shieldOpacity: Float
        get() = Core.settings.getInt(shieldOpacityKey, defaultOpacity).coerceIn(0, 100) / 100f

    val flagId: String
        get() = when(val stored = Core.settings.get(flagKey, null)){
            is String -> stored
            is ByteArray -> stored.toString(Charsets.UTF_8)
            else -> "random"
        }

    val config: PrideConfig
        get(){
            val stored = Core.settings.get(advancedKey, null)

            if(stored === storedConfig) return parsedConfig

            parsedConfig = try {
                when(stored){
                    null -> defaults
                    is ByteArray -> PrideConfig.parse(stored.toString(Charsets.UTF_8))
                    else -> throw IllegalArgumentException("Advanced settings must be UTF-8 JSON bytes")
                }
            }catch(e: RuntimeException){
                Log.err("Failed to read Pride Lasers advanced settings. Using defaults.", e)
                defaults
            }

            storedConfig = stored

            return parsedConfig
        }

    fun registerDefaults(){
        Core.settings.defaults(enabledKey, defaultEnabled, flagKey, "random", shieldOpacityKey, defaultOpacity)
    }

    fun selectFlag(id: String){
        Core.settings.put(flagKey, if(id.length <= 65535 / 3) id else id.toByteArray(Charsets.UTF_8))
    }

    fun editText(): String = PrideConfig.encode(config)

    fun saveAdvanced(text: String){
        require(text.isNotBlank()) { "Enter a JSON object" }

        val parsed = try {
            PrideConfig.parse(text)
        }catch(e: Jval.JsonParseException){
            throw IllegalArgumentException(e.message, e)
        }
        val stored = encode(parsed)

        Core.settings.put(advancedKey, stored)

        storedConfig = stored
        parsedConfig = parsed
    }

    private fun encode(config: PrideConfig): ByteArray = PrideConfig.encode(config).toByteArray(Charsets.UTF_8)
}
