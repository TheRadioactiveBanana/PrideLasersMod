package eradication.pridelasers

import arc.graphics.Color
import mindustry.Vars
import mindustry.entities.bullet.BulletType
import mindustry.entities.bullet.ContinuousFlameBulletType
import mindustry.entities.bullet.ContinuousLaserBulletType
import mindustry.entities.bullet.LaserBulletType

internal object BeamTypes {
    private val supported: MutableMap<BulletType, BeamType> = LinkedHashMap()
    private val originalColors: MutableMap<BulletType, Array<Color>> = HashMap()
    private val hiddenColors: MutableMap<BulletType, Array<Color>> = HashMap()
    private val originalLight: MutableMap<BulletType, Color> = HashMap()
    private val originalFlare: MutableMap<BulletType, Color> = HashMap()
    private val hiddenLight: MutableMap<BulletType, Color> = HashMap()
    private val hiddenFlare: MutableMap<BulletType, Color> = HashMap()

    val size: Int
        get() = supported.size

    fun discover(){
        supported.clear()

        for(type in Vars.content.bullets()){
            if(type == null || type.removed) continue

            val kind = BeamType.of(type) ?: continue

            supported[type] = kind
        }
    }

    fun kindOf(type: BulletType): BeamType? = supported[type]

    fun applyHiding(enabled: Boolean, policyFor: (BulletType) -> FlagPolicy){
        for((type, kind) in supported){
            var original = originalColors[type]

            if(original == null){
                val current = colorsOf(type, kind) ?: continue

                if(current.isEmpty()) continue

                original = current
                originalColors[type] = original
            }

            val policy = policyFor(type)
            val hide = enabled && policy != FlagPolicy.Off
            val colors = if(hide){
                hiddenColors.getOrPut(type) { Array(original.size) { Color(0f, 0f, 0f, 0f) } }
            }else{
                original
            }

            setColors(type, kind, colors)

            if(kind == BeamType.continuousLaser || kind == BeamType.continuousFlame){
                val light = originalLight.getOrPut(type) { type.lightColor.cpy() }

                type.lightColor = if(hide) hiddenLight.getOrPut(type) { Color(0f, 0f, 0f, 0f) } else light
            }

            if(kind == BeamType.continuousFlame){
                val flame = type as ContinuousFlameBulletType
                val flare = originalFlare.getOrPut(type) { flame.flareColor.cpy() }

                flame.flareColor = if(hide) hiddenFlare.getOrPut(type) { Color(0f, 0f, 0f, 0f) } else flare
            }
        }
    }

    fun lightColor(type: BulletType): Color = originalLight[type] ?: type.lightColor

    fun flareColor(type: ContinuousFlameBulletType): Color = originalFlare[type] ?: type.flareColor

    private fun colorsOf(type: BulletType, kind: BeamType): Array<Color>? = when(kind){
        BeamType.laser -> (type as LaserBulletType).colors
        BeamType.continuousLaser -> (type as ContinuousLaserBulletType).colors
        BeamType.continuousFlame -> (type as ContinuousFlameBulletType).colors
    }

    private fun setColors(type: BulletType, kind: BeamType, colors: Array<Color>){
        when(kind){
            BeamType.laser -> (type as LaserBulletType).colors = colors
            BeamType.continuousLaser -> (type as ContinuousLaserBulletType).colors = colors
            BeamType.continuousFlame -> (type as ContinuousFlameBulletType).colors = colors
        }
    }
}
