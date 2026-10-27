package eradication.pridelasers

import arc.func.Cons
import arc.graphics.Color
import arc.graphics.g2d.Draw
import arc.graphics.g2d.Fill
import arc.graphics.g2d.Lines
import arc.math.Angles
import arc.math.Mathf
import arc.math.geom.Vec2
import arc.struct.Seq
import mindustry.content.Fx
import mindustry.entities.Effect.EffectContainer
import mindustry.gen.Unit
import mindustry.graphics.Drawf
import mindustry.graphics.Layer
import kotlin.math.max
import kotlin.math.min

/**
 * Wraps the vanilla lightning and green charge effects. Because these effects
 * are created by the base game with plain data (a line sequence or a unit), the
 * wrappers preserve the original renderer as a fallback for everything the mod
 * does not own.
 */
internal object PrideFx {
    private var installed = false

    fun install() {
        if(installed) return
        installed = true

        val lightning = Fx.lightning.renderer
        Fx.lightning.renderer = Cons { e -> renderLightning(e, lightning) }

        val greenCharge = Fx.greenLaserCharge.renderer
        Fx.greenLaserCharge.renderer = Cons { e -> renderGreenCharge(e, greenCharge) }

        val greenChargeSmall = Fx.greenLaserChargeSmall.renderer
        Fx.greenLaserChargeSmall.renderer = Cons { e -> renderGreenChargeSmall(e, greenChargeSmall) }
    }

    private fun renderLightning(e: EffectContainer, original: Cons<EffectContainer>) {
        if(!PrideLasers.enabled || e.data !is Seq<*>) {
            original.get(e)
            return
        }

        val palette = PrideLasers.arcFlag(e.data)
        if(palette == null) {
            original.get(e)
            return
        }

        val lines = e.data as Seq<*>
        if(lines.size == 0) {
            original.get(e)
            return
        }

        Draw.z(max(Draw.z(), Layer.effect + 0.03f))
        Lines.stroke(3f * e.fout())
        Draw.color(e.color, Color.white, e.fin())

        for(i in 0 until lines.size - 1) {
            val cur = lines[i] as? Vec2 ?: continue
            val next = lines[i + 1] as? Vec2 ?: continue

            Draw.color(palette.color(i), Color.white, e.fin())
            Lines.line(cur.x, cur.y, next.x, next.y, false)
        }

        for(i in 0 until lines.size) {
            val point = lines[i] as? Vec2 ?: continue
            Draw.color(palette.color(i), Color.white, e.fin())
            Fill.circle(point.x, point.y, Lines.getStroke() / 2f)
        }
    }

    private fun renderGreenCharge(e: EffectContainer, original: Cons<EffectContainer>) {
        val unit = e.data as? Unit
        val palette = if(unit != null) PrideLasers.unitFlag(unit) else null
        if(palette == null) {
            original.get(e)
            return
        }

        val colors = palette.colors
        Draw.z(max(Draw.z(), Layer.effect + 0.03f))
        Draw.color(colors[0])
        Lines.stroke(e.fin() * 2f)
        Lines.circle(e.x, e.y, 4f + e.fout() * 100f)

        Draw.color(colors[colors.size / 2])
        Fill.circle(e.x, e.y, e.fin() * 20f)

        Angles.randLenVectors(e.id.toLong(), 20, 40f * e.fout()) { x, y ->
            val index = (Mathf.mod(Mathf.angle(x, y), 360f) / 360f * colors.size)
                .toInt().coerceIn(0, colors.size - 1)
            val tint = colors[index]
            Draw.color(tint)
            Fill.circle(e.x + x, e.y + y, e.fin() * 5f)
            Drawf.light(e.x + x, e.y + y, e.fin() * 15f, tint, 0.7f)
        }

        Draw.color()
        Fill.circle(e.x, e.y, e.fin() * 10f)
        Drawf.light(e.x, e.y, e.fin() * 20f, colors[0], 0.7f)
    }

    private fun renderGreenChargeSmall(e: EffectContainer, original: Cons<EffectContainer>) {
        val unit = e.data as? Unit
        val palette = if(unit != null) PrideLasers.unitFlag(unit) else null
        if(palette == null) {
            original.get(e)
            return
        }

        val colors = palette.colors
        Draw.z(max(Draw.z(), Layer.effect + 0.03f))
        Draw.color(colors[min((e.fin() * colors.size).toInt(), colors.size - 1)])
        Lines.stroke(e.fin() * 2f)
        Lines.circle(e.x, e.y, e.fout() * 50f)
    }
}
