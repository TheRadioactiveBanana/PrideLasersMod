package eradication.pridelasers

import arc.Core
import arc.Events
import arc.files.Fi
import arc.graphics.Color
import arc.math.Mathf
import arc.math.Rand
import arc.math.geom.Vec2
import arc.scene.ui.Dialog
import arc.scene.ui.TextButton
import arc.struct.Seq
import arc.util.Log
import mindustry.Vars
import mindustry.entities.bullet.BulletType
import mindustry.entities.bullet.ContinuousFlameBulletType
import mindustry.entities.bullet.ContinuousLaserBulletType
import mindustry.entities.bullet.LaserBulletType
import mindustry.entities.units.WeaponMount
import mindustry.game.EventType.Trigger
import mindustry.game.EventType.WorldLoadEvent
import mindustry.gen.Bullet
import mindustry.gen.Groups
import mindustry.gen.Unit
import mindustry.mod.Mod
import mindustry.type.UnitType
import mindustry.ui.Styles
import mindustry.ui.dialogs.SettingsMenuDialog.SettingsTable
import java.util.Calendar
import kotlin.math.abs

/**
 * Client-side pride beam recolouring. Nothing here changes gameplay values; the
 * mod only replaces how the vanilla beam bullet types are drawn.
 */
internal object PrideLasers {
    const val enabledKey = "pride-lasers-enabled"
    const val flagKey = "pride-lasers-flag"

    private val random = Rand()

    internal var enabled = false
        private set

    private var configFile: Fi? = null
    private var config = PrideConfig.defaults()
    private var defaultEnabled = false
    private var initialized = false

    private var flagsById: Map<String, PrideFlag> = emptyMap()
    internal var flagList: List<PrideFlag> = emptyList()
        private set

    private val unitPolicies = LinkedHashMap<UnitType, FlagPolicy>()
    private val typePolicies = LinkedHashMap<BulletType, FlagPolicy>()
    private var otherPolicy: FlagPolicy = FlagPolicy.Rainbow

    private val supportedTypes = LinkedHashMap<BulletType, BeamKind>()
    private val originalColors = LinkedHashMap<BulletType, Array<Color>>()
    private val hiddenColors = LinkedHashMap<BulletType, Array<Color>>()
    private val originalLightColors = LinkedHashMap<BulletType, Color>()
    private val originalFlareColors = LinkedHashMap<BulletType, Color>()
    private val hiddenLightColors = LinkedHashMap<BulletType, Color>()
    private val hiddenFlareColors = LinkedHashMap<BulletType, Color>()

    fun init(mod: Mod) {
        if(initialized) return
        initialized = true

        configFile = mod.getConfig()
        config = PrideConfig.load(configFile!!)
        discoverTypes()
        applyConfig()

        if(!Vars.headless) {
            Events.run(Trigger.draw) { PrideRenderer.draw() }
            Events.on(WorldLoadEvent::class.java) { applyHiding() }
            PrideFx.install()
            installSettings()
        }

        Log.info(
            "Pride Lasers initialized: @ configured unit(s), @ supported beam type(s), fallback '@'.",
            unitPolicies.size, supportedTypes.size, config.otherBeams
        )
    }

    /** Re-reads config.json while the game is running. */
    fun reloadConfig(): Boolean {
        val file = configFile ?: return false
        return try {
            config = PrideConfig.load(file, config)
            discoverTypes()
            applyConfig()
            true
        }catch(t: Throwable) {
            Log.err("Failed to reload Pride Lasers config.", t)
            false
        }
    }

    fun setEnabled(value: Boolean) {
        enabled = value
        applyHiding()
    }

    private fun discoverTypes() {
        supportedTypes.clear()
        for(type in Vars.content.bullets()) {
            if(type == null || type.removed) continue
            val kind = BeamKind.of(type) ?: continue
            supportedTypes[type] = kind
        }
    }

    private fun applyConfig() {
        val parsedFlags = LinkedHashMap<String, PrideFlag>()
        for(flag in PrideFlags.builtIn) parsedFlags[flag.id] = flag

        for(definition in config.flags.values) {
            val colors = definition.colors.mapNotNull(::normalizeHex)
            if(colors.isEmpty()) {
                Log.warn("Pride Lasers: flag '@' has no valid colours; ignoring it.", definition.id)
                continue
            }

            try {
                parsedFlags[definition.id] = PrideFlag(definition.id, definition.title, colors)
            }catch(t: Throwable) {
                Log.warn("Pride Lasers: failed to parse flag '@'; ignoring it.", definition.id)
            }
        }

        if(parsedFlags.isEmpty()) {
            parsedFlags["rainbow"] = PrideFlags.rainbow
        }

        flagsById = parsedFlags
        flagList = parsedFlags.values.toList()

        unitPolicies.clear()
        typePolicies.clear()

        for((unitName, rawPolicy) in config.unitFlags) {
            val unit = Vars.content.unit(unitName)
            if(unit == null) {
                Log.warn("Pride Lasers: unit '@' does not exist; skipping it.", unitName)
                continue
            }

            val policy = parsePolicy(rawPolicy, FlagPolicy.Selected)
            var found = false
            for(weapon in unit.weapons) {
                val type = weapon.bullet ?: continue
                if(supportedTypes.containsKey(type)) {
                    typePolicies[type] = policy
                    found = true
                }
            }

            if(found) {
                unitPolicies[unit] = policy
            }else{
                Log.warn("Pride Lasers: unit '@' has no supported laser/flame weapon.", unitName)
            }
        }

        otherPolicy = parsePolicy(config.otherBeams, FlagPolicy.Rainbow)

        val june = Calendar.getInstance().get(Calendar.MONTH) == Calendar.JUNE
        defaultEnabled = config.enabled ?: (config.autoEnableInJune && june)

        Core.settings.defaults(enabledKey, defaultEnabled, flagKey, config.flag)
        enabled = Core.settings.getBool(enabledKey, defaultEnabled)

        applyHiding()
    }

    private fun parsePolicy(raw: String, fallback: FlagPolicy): FlagPolicy {
        val value = raw.trim()
        if(value.isEmpty()) return fallback

        return when(value.lowercase()) {
            "off", "none", "disabled" -> FlagPolicy.Off
            "selected" -> FlagPolicy.Selected
            "random" -> FlagPolicy.Random
            "rainbow" -> FlagPolicy.Rainbow
            else -> {
                val flag = flagById(value)
                if(flag != null) {
                    FlagPolicy.Fixed(flag.id)
                }else{
                    Log.warn("Pride Lasers: unknown flag or policy '@'; using the fallback.", raw)
                    fallback
                }
            }
        }
    }

    private fun flagById(id: String): PrideFlag? {
        val value = id.trim()
        if(value.isEmpty()) return null
        flagsById[value]?.let { return it }

        val lower = value.lowercase()
        return flagsById.values.firstOrNull { it.id.lowercase() == lower }
    }

    private fun rainbowFlag(): PrideFlag? = flagById("rainbow") ?: flagList.firstOrNull()

    /** The flag selected in the settings menu, or null when random-per-shot is selected. */
    private fun selectedFlagOrNull(): PrideFlag? {
        val value = Core.settings.getString(flagKey, config.flag)
        if(value.equals("random", ignoreCase = true)) return null
        return flagById(value)
    }

    private fun randomFlag(seed: Long): PrideFlag? {
        if(flagList.isEmpty()) return null
        if(flagList.size == 1) return flagList[0]
        random.setSeed(seed)
        return flagList[random.nextInt(flagList.size)]
    }

    private fun randomBulletFlag(bullet: Bullet): PrideFlag? {
        val unit = bullet.owner as? Unit
        val mount = if(unit != null) mountFor(unit, bullet) else null
        val seed = if(unit != null) {
            (unit.id.toLong() shl 32) xor ((mount?.totalShots?.toLong() ?: 1L) - 1L)
        }else{
            (bullet.id.toLong() shl 32) xor ((bullet.type?.id ?: 0).toLong())
        }
        return randomFlag(seed)
    }

    private fun randomUnitFlag(unit: Unit): PrideFlag? {
        val shots = configuredMount(unit)?.totalShots?.toLong() ?: 0L
        return randomFlag((unit.id.toLong() shl 32) xor shots)
    }

    private fun resolve(policy: FlagPolicy, bullet: Bullet): PrideFlag? = when(policy) {
        FlagPolicy.Off -> null
        FlagPolicy.Rainbow -> rainbowFlag()
        FlagPolicy.Selected -> selectedFlagOrNull() ?: randomBulletFlag(bullet)
        FlagPolicy.Random -> randomBulletFlag(bullet)
        is FlagPolicy.Fixed -> flagById(policy.flagId) ?: rainbowFlag()
    }

    private fun resolveUnit(policy: FlagPolicy, unit: Unit): PrideFlag? = when(policy) {
        FlagPolicy.Off -> null
        FlagPolicy.Rainbow -> rainbowFlag()
        FlagPolicy.Selected -> selectedFlagOrNull() ?: randomUnitFlag(unit)
        FlagPolicy.Random -> randomUnitFlag(unit)
        is FlagPolicy.Fixed -> flagById(policy.flagId) ?: rainbowFlag()
    }

    private fun mountFor(unit: Unit, bullet: Bullet): WeaponMount? {
        val mounts = unit.mounts ?: return null
        for(mount in mounts) {
            if(mount.bullet === bullet) return mount
        }
        val type = bullet.type ?: return null
        for(mount in mounts) {
            if(mount.weapon.bullet === type) return mount
        }
        return null
    }

    private fun configuredMount(unit: Unit): WeaponMount? {
        val mounts = unit.mounts ?: return null
        for(mount in mounts) {
            if(typePolicies.containsKey(mount.weapon.bullet)) return mount
        }
        return null
    }

    private fun effectivePolicy(type: BulletType): FlagPolicy = typePolicies[type] ?: otherPolicy

    internal fun kindOf(type: BulletType): BeamKind? = supportedTypes[type]

    internal fun flagFor(bullet: Bullet): PrideFlag? {
        if(!enabled) return null
        val type = bullet.type ?: return null
        return resolve(effectivePolicy(type), bullet)
    }

    internal fun raisesLayer(type: BulletType): Boolean {
        val policy = typePolicies[type] ?: return otherPolicy !is FlagPolicy.Rainbow && otherPolicy !is FlagPolicy.Off
        return policy !is FlagPolicy.Off
    }

    /** Used by the green charge effects, which are created with the firing unit as their data. */
    internal fun unitFlag(unit: Unit): PrideFlag? {
        if(!enabled) return null
        val policy = unitPolicies[unit.type] ?: return null
        return resolveUnit(policy, unit)
    }

    /** Finds the active configured laser whose beam produced a lightning arc. */
    internal fun arcFlag(data: Any?): PrideFlag? {
        if(!enabled || data !is Seq<*>) return null
        val lines = data
        if(lines.size == 0) return null
        val first = lines[0] as? Vec2 ?: return null

        var best: Bullet? = null
        var bestDistance = 16f

        for(bullet in Groups.bullet) {
            val type = bullet.type ?: continue
            val policy = typePolicies[type] ?: continue
            if(policy is FlagPolicy.Off) continue
            if(supportedTypes[type] != BeamKind.laser) continue

            val cos = Mathf.cosDeg(bullet.rotation())
            val sin = Mathf.sinDeg(bullet.rotation())
            val dx = first.x - bullet.x
            val dy = first.y - bullet.y
            val along = dx * cos + dy * sin
            if(along < -8f || along > bullet.fdata + 8f) continue

            val perpendicular = abs(dx * sin - dy * cos)
            if(perpendicular < bestDistance) {
                bestDistance = perpendicular
                best = bullet
            }
        }

        val bullet = best ?: return null
        val policy = typePolicies[bullet.type] ?: return null
        return resolve(policy, bullet)
    }

    private fun applyHiding() {
        for((type, _) in supportedTypes) {
            var original = originalColors[type]
            if(original == null) {
                val current = colorsOf(type)
                if(current == null || current.isEmpty()) continue
                original = current
                originalColors[type] = original
            }

            val policy = effectivePolicy(type)
            val hide = enabled && policy !is FlagPolicy.Off
            setColors(type, if(hide) {
                hiddenColors.getOrPut(type) { Array(original.size) { Color(0f, 0f, 0f, 0f) } }
            }else{
                original
            })

            val kind = kindOf(type)
            if(kind == BeamKind.continuousLaser || kind == BeamKind.continuousFlame) {
                val originalLight = originalLightColors.getOrPut(type) { type.lightColor.cpy() }
                type.lightColor = if(hide) hiddenLightColors.getOrPut(type) { Color(0f, 0f, 0f, 0f) } else originalLight
            }

            if(kind == BeamKind.continuousFlame) {
                val flame = type as ContinuousFlameBulletType
                val originalFlare = originalFlareColors.getOrPut(type) { flame.flareColor.cpy() }
                flame.flareColor = if(hide) hiddenFlareColors.getOrPut(type) { Color(0f, 0f, 0f, 0f) } else originalFlare
            }
        }
    }

    internal fun lightColor(type: BulletType): Color = originalLightColors[type] ?: type.lightColor

    internal fun flareColor(type: BulletType): Color = originalFlareColors[type] ?: (type as ContinuousFlameBulletType).flareColor

    private fun colorsOf(type: BulletType): Array<Color>? = when(kindOf(type)) {
        BeamKind.laser -> (type as LaserBulletType).colors
        BeamKind.continuousLaser -> (type as ContinuousLaserBulletType).colors
        BeamKind.continuousFlame -> (type as ContinuousFlameBulletType).colors
        null -> null
    }

    private fun setColors(type: BulletType, colors: Array<Color>) {
        when(kindOf(type)) {
            BeamKind.laser -> (type as LaserBulletType).colors = colors
            BeamKind.continuousLaser -> (type as ContinuousLaserBulletType).colors = colors
            BeamKind.continuousFlame -> (type as ContinuousFlameBulletType).colors = colors
            null -> {}
        }
    }

    internal fun currentFlagId(): String {
        val value = Core.settings.getString(flagKey, config.flag)
        return if(value.isBlank()) "random" else value
    }

    internal fun currentFlagTitle(): String {
        val value = currentFlagId()
        if(value.equals("random", ignoreCase = true)) return bundle("pridelasers.flag.random", "Random per shot")
        return flagById(value)?.title ?: bundle("pridelasers.flag.random", "Random per shot")
    }

    private fun bundle(key: String, fallback: String): String = Core.bundle.get(key, fallback)

    private fun installSettings() {
        Vars.ui.settings.addCategory("Pride Lasers") { table: SettingsTable ->
            installSettingsInto(table)
        }
    }

    private fun installSettingsInto(table: SettingsTable) {
        table.checkPref(enabledKey, defaultEnabled) { value: Boolean -> setEnabled(value) }

        table.pref(object : SettingsTable.Setting(flagKey) {
            override fun add(t: SettingsTable) {
                lateinit var button: TextButton
                button = t.button(bundle("pridelasers.flag.title", "Pride Flag") + ": " + currentFlagTitle(), Styles.flatt) {
                    showFlagMenu { button.setText(bundle("pridelasers.flag.title", "Pride Flag") + ": " + currentFlagTitle()) }
                }.width(600f).height(50f).left().get()
                t.row()
            }
        }.apply {
            title = bundle("pridelasers.flag.title", "Pride Flag")
            description = bundle("pridelasers.flag.message", "")
        })

        table.pref(object : SettingsTable.Setting("pridelasers-config") {
            override fun add(t: SettingsTable) {
                val path = configFile?.absolutePath() ?: ""
                t.add(bundle("pridelasers.config", "Config file: {0}").replace("{0}", path))
                    .left().wrap().padTop(8f).row()

                t.button(bundle("pridelasers.reload", "Reload config"), Styles.flatt) {
                    if(reloadConfig()) {
                        Vars.ui.showInfoFade(bundle("pridelasers.reloaded", "Pride Lasers config reloaded."))
                        Core.app.post { t.rebuild() }
                    }else{
                        Vars.ui.showInfoFade(bundle("pridelasers.reload.failed", "Could not reload the Pride Lasers config; see the log."))
                    }
                }.width(260f).height(50f).left().padTop(4f).row()

                t.add(bundle("pridelasers.note", "Visual only. Units, fallback beam behaviour and custom flags are in the config file."))
                    .left().wrap().padTop(4f).row()
            }
        }.apply {
            title = bundle("pridelasers.config.title", "Configuration")
            description = bundle("pridelasers.config.description", "")
        })
    }

    private fun showFlagMenu(onSelected: Runnable) {
        val dialog = Dialog(bundle("pridelasers.flag.title", "Pride Flag"), Styles.defaultDialog)
        fun select(value: String) {
            Core.settings.put(flagKey, value)
            onSelected.run()
            dialog.hide()
        }

        dialog.cont.pane { pane ->
            pane.button(bundle("pridelasers.flag.random", "Random per shot"), Styles.flatt) {
                select("random")
            }.growX().height(50f).row()

            for(flag in flagList) {
                pane.button(flag.title, Styles.flatt) {
                    select(flag.id)
                }.growX().height(50f).padTop(4f).row()
            }
        }.width(620f).height(560f).row()

        dialog.addCloseButton()
        dialog.show()
    }
}
