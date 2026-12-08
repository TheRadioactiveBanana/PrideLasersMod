package eradication.pridelasers

import mindustry.entities.bullet.BulletType
import mindustry.entities.bullet.ContinuousFlameBulletType
import mindustry.entities.bullet.ContinuousLaserBulletType
import mindustry.entities.bullet.LaserBulletType
import mindustry.gen.Bullet

internal enum class BeamType {
    laser,
    continuousLaser,
    continuousFlame;

    companion object {

        fun of(type: BulletType): BeamType? {
            val declaring = try {
                type.javaClass.getMethod("draw", Bullet::class.java).declaringClass
            }catch(_: Throwable){
                return null
            }

            return when(declaring){
                LaserBulletType::class.java -> laser
                ContinuousLaserBulletType::class.java -> continuousLaser
                ContinuousFlameBulletType::class.java -> continuousFlame
                else -> null
            }
        }
    }
}
