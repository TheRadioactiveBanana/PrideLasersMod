package eradication.pridelasers

import arc.graphics.g2d.Draw
import arc.graphics.g2d.Fill
import arc.math.Angles
import arc.struct.FloatSeq
import eradication.pridelasers.config.PrideSettings
import mindustry.Vars
import mindustry.gen.Groups
import mindustry.graphics.Layer
import mindustry.world.blocks.defense.ForceProjector
import mindustry.world.blocks.defense.ForceProjector.ForceBuild
import kotlin.math.max
import kotlin.math.min

internal object PrideShields {
    private val polygon: FloatSeq = FloatSeq()
    private val clipped: FloatSeq = FloatSeq()
    private val band: FloatSeq = FloatSeq()

    fun draw(mod: PrideLasersMod){
        val team = Vars.player?.team() ?: return
        val opacity = PrideSettings.shieldOpacity

        for(build in Groups.build){
            if(build !is ForceBuild || build.broken) continue
            if(build.inFogTo(team) && !build.wasVisible) continue

            val radius = build.realRadius()

            if(radius <= 0.001f) continue

            val palette = mod.projectorFlag(build) ?: continue

            drawShield(build, palette, radius, opacity)
        }
    }

    private fun drawShield(build: ForceBuild, flag: PrideFlag, radius: Float, opacity: Float){
        val block = build.block as ForceProjector
        val sides = max(block.sides, 3)
        val step = 360f / sides
        val rotation = block.shieldRotation
        val x = build.x
        val y = build.y

        polygon.clear()

        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE

        for(i in 0 until sides){
            val angle = rotation + step * i
            val px = x + Angles.trnsx(angle, radius)
            val py = y + Angles.trnsy(angle, radius)

            polygon.add(px, py)

            minY = min(minY, py)
            maxY = max(maxY, py)
        }

        val bandHeight = (maxY - minY) / flag.colors.size

        if(bandHeight <= 0.001f) return

        Draw.z(Layer.shields + 0.0005f)

        for(i in flag.colors.indices){
            val top = maxY - bandHeight * i
            val bottom = top - bandHeight

            clip(polygon, top, false, clipped)

            if(clipped.size < 6) continue

            clip(clipped, bottom, true, band)

            if(band.size < 6) continue

            Draw.color(flag.colors[i], opacity)
            fillBand()
        }

        Draw.reset()
    }

    private fun clip(source: FloatSeq, limit: Float, minimum: Boolean, output: FloatSeq){
        output.clear()

        val count = source.size / 2

        if(count == 0) return

        var px = source[(count - 1) * 2]
        var py = source[(count - 1) * 2 + 1]
        var previousInside = if(minimum) py >= limit else py <= limit

        for(i in 0 until count){
            val cx = source[i * 2]
            val cy = source[i * 2 + 1]
            val inside = if(minimum) cy >= limit else cy <= limit

            if(inside != previousInside){
                val f = (limit - py) / (cy - py)
                output.add(px + (cx - px) * f, limit)
            }

            if(inside) output.add(cx, cy)

            px = cx
            py = cy
            previousInside = inside
        }
    }

    private fun fillBand(){
        val count = band.size / 2

        if(count < 3) return

        var cx = 0f
        var cy = 0f

        for(i in 0 until count){
            cx += band[i * 2]
            cy += band[i * 2 + 1]
        }

        cx /= count
        cy /= count

        for(i in 0 until count){
            val next = if(i == count - 1) 0 else i + 1

            Fill.tri(
                cx, cy,
                band[i * 2], band[i * 2 + 1],
                band[next * 2], band[next * 2 + 1]
            )
        }
    }
}
