package eradication.pridelasers

import arc.Events
import arc.math.Mathf
import arc.math.geom.Vec2
import arc.struct.Seq
import arc.util.Log
import eradication.pridelasers.config.PrideConfig
import eradication.pridelasers.config.PrideSettings
import mindustry.Vars
import mindustry.entities.bullet.BulletType
import mindustry.entities.units.WeaponMount
import mindustry.game.EventType.Trigger
import mindustry.game.EventType.WorldLoadEvent
import mindustry.gen.Bullet
import mindustry.gen.Groups
import mindustry.gen.Unit
import mindustry.mod.Mod
import mindustry.type.UnitType
import mindustry.world.blocks.defense.ForceProjector.ForceBuild
import kotlin.math.abs

@Suppress("unused")
class PrideLasersMod : Mod(){
    private var initialized: Boolean = false
    private var activeConfig: PrideConfig? = null

    internal var enabled: Boolean = false
        private set

    private val unitPolicies: MutableMap<UnitType, FlagPolicy> = LinkedHashMap()
    private val typePolicies: MutableMap<BulletType, FlagPolicy> = LinkedHashMap()
    private var otherPolicy: FlagPolicy = FlagPolicy.Rainbow
    private var projectorPolicy: FlagPolicy = FlagPolicy.Selected

    override fun init(){
        if(initialized || Vars.headless) return

        initialized = true

        refresh()

        Events.run(Trigger.draw){ PrideRenderer.draw(this) }
        Events.on(WorldLoadEvent::class.java){ applyHiding() }
        PrideFx.install(this)
        PrideSettingsMenu(this).install()

        Log.info(
            "Pride Lasers initialised: @ configured unit(s), @ supported beam type(s), fallback '@'.",
            unitPolicies.size, BeamTypes.size, PrideSettings.config.otherBeams
        )
    }

    internal fun refresh(){
        val config = PrideSettings.config

        if(config === activeConfig){
            syncEnabled()
            return
        }

        BeamTypes.discover()
        PridePalettes.load(config)
        loadPolicies(config)
        PrideSettings.registerDefaults()

        activeConfig = config
        enabled = PrideSettings.enabled

        applyHiding()
    }

    internal fun syncEnabled(){
        val value = PrideSettings.enabled

        if(enabled == value) return

        enabled = value

        applyHiding()
    }

    private fun loadPolicies(config: PrideConfig){
        unitPolicies.clear()
        typePolicies.clear()

        for((name, raw) in config.unitFlags){
            val unit = Vars.content.unit(name)

            if(unit == null){
                Log.warn("Pride Lasers: unit '@' does not exist; skipping it.", name)
                continue
            }

            val policy = PridePalettes.parse(raw, FlagPolicy.Selected)
            var found = false

            for(weapon in unit.weapons){
                val type = weapon.bullet ?: continue

                if(BeamTypes.kindOf(type) == null) continue

                typePolicies[type] = policy
                found = true
            }

            if(!found){
                Log.warn("Pride Lasers: unit '@' has no supported laser/flame weapon.", name)
                continue
            }

            unitPolicies[unit] = policy
        }

        otherPolicy = PridePalettes.parse(config.otherBeams, FlagPolicy.Rainbow)
        projectorPolicy = PridePalettes.parse(config.forceProjectors, FlagPolicy.Selected)
    }

    private fun effectivePolicy(type: BulletType): FlagPolicy = typePolicies[type] ?: otherPolicy

    private fun applyHiding(){
        BeamTypes.applyHiding(enabled, ::effectivePolicy)
    }

    internal fun raisesLayer(type: BulletType): Boolean {
        val policy = typePolicies[type] ?: return otherPolicy != FlagPolicy.Rainbow && otherPolicy != FlagPolicy.Off

        return policy != FlagPolicy.Off
    }

    internal fun flagFor(bullet: Bullet): PrideFlag? {
        if(!enabled) return null

        val type = bullet.type ?: return null

        return beamFlag(effectivePolicy(type), bullet)
    }

    internal fun unitFlag(unit: Unit): PrideFlag? {
        if(!enabled) return null

        val policy = unitPolicies[unit.type] ?: return null

        return PridePalettes.resolve(policy){
            val shots = configuredMount(unit)?.totalShots?.toLong() ?: 0L

            (unit.id.toLong() shl 32) xor shots
        }
    }

    internal fun projectorFlag(build: ForceBuild): PrideFlag? {
        if(!enabled) return null

        return PridePalettes.resolve(projectorPolicy){
            (build.tileX().toLong() shl 32) xor build.tileY().toLong()
        }
    }

    internal fun arcFlag(data: Any?): PrideFlag? {
        if(!enabled || data !is Seq<*> || data.isEmpty) return null

        val first = data[0] as? Vec2 ?: return null
        var best: Bullet? = null
        var distance = 16f

        for(bullet in Groups.bullet){
            val type = bullet.type ?: continue
            val policy = typePolicies[type] ?: continue

            if(policy == FlagPolicy.Off || BeamTypes.kindOf(type) != BeamType.laser) continue

            val cos = Mathf.cosDeg(bullet.rotation())
            val sin = Mathf.sinDeg(bullet.rotation())
            val dx = first.x - bullet.x
            val dy = first.y - bullet.y
            val along = dx * cos + dy * sin

            if(along < -8f || along > bullet.fdata + 8f) continue

            val across = abs(dx * sin - dy * cos)

            if(across < distance){
                distance = across
                best = bullet
            }
        }

        val bullet = best ?: return null
        val policy = typePolicies[bullet.type] ?: return null

        return beamFlag(policy, bullet)
    }

    private fun beamFlag(policy: FlagPolicy, bullet: Bullet): PrideFlag? {
        return PridePalettes.resolve(policy){
            val unit = bullet.owner as? Unit
            val mount = if(unit != null) mountFor(unit, bullet) else null

            if(unit != null){
                (unit.id.toLong() shl 32) xor ((mount?.totalShots?.toLong() ?: 1L) - 1L)
            }else{
                (bullet.id.toLong() shl 32) xor (bullet.type?.id ?: 0).toLong()
            }
        }
    }

    private fun mountFor(unit: Unit, bullet: Bullet): WeaponMount? {
        val mounts = unit.mounts ?: return null

        for(mount in mounts){
            if(mount.bullet === bullet) return mount
        }

        val type = bullet.type ?: return null

        for(mount in mounts){
            if(mount.weapon.bullet === type) return mount
        }

        return null
    }

    private fun configuredMount(unit: Unit): WeaponMount? {
        val mounts = unit.mounts ?: return null

        for(mount in mounts){
            if(typePolicies.containsKey(mount.weapon.bullet)) return mount
        }

        return null
    }
}
