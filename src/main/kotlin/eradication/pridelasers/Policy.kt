package eradication.pridelasers

import mindustry.entities.bullet.BulletType
import mindustry.entities.bullet.ContinuousFlameBulletType
import mindustry.entities.bullet.ContinuousLaserBulletType
import mindustry.entities.bullet.LaserBulletType
import mindustry.gen.Bullet

internal enum class BeamKind {
    laser,
    continuousLaser,
    continuousFlame;

    companion object {
        /**
         * Only accept types whose draw method is the vanilla implementation. A
         * subclass is fine as long as it does not override draw, but replacing
         * custom rendering with our own would be wrong.
         */
        fun of(type: BulletType): BeamKind? {
            val declaring = try {
                type.javaClass.getMethod("draw", Bullet::class.java).declaringClass
            }catch(t: Throwable) {
                return null
            }

            return when(declaring) {
                LaserBulletType::class.java -> laser
                ContinuousLaserBulletType::class.java -> continuousLaser
                ContinuousFlameBulletType::class.java -> continuousFlame
                else -> null
            }
        }
    }
}

internal sealed class FlagPolicy {
    data object Off : FlagPolicy()
    data object Selected : FlagPolicy()
    data object Random : FlagPolicy()
    data object Rainbow : FlagPolicy()
    data class Fixed(val flagId: String) : FlagPolicy()
}
