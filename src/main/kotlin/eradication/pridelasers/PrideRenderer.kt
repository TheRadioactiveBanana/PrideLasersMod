package eradication.pridelasers

import arc.graphics.Color
import arc.graphics.g2d.Draw
import arc.graphics.g2d.Fill
import arc.graphics.g2d.Lines
import arc.math.Mathf
import arc.util.Time
import arc.util.Tmp
import mindustry.Vars
import mindustry.entities.Damage
import mindustry.entities.bullet.ContinuousFlameBulletType
import mindustry.entities.bullet.ContinuousLaserBulletType
import mindustry.entities.bullet.LaserBulletType
import mindustry.gen.Bullet
import mindustry.gen.Groups
import mindustry.graphics.Drawf
import mindustry.graphics.Layer
import kotlin.math.max
import kotlin.math.min

/**
 * Draws replacement beams. Vanilla beam colours are made transparent while the
 * mod is active, so the original geometry stays in place and only the colours
 * (and per-shot palettes) are replaced.
 */
internal object PrideRenderer {
    fun draw() {
        if(Vars.headless || !PrideLasers.enabled) return

        for(bullet in Groups.bullet) {
            val type = bullet.type ?: continue
            val kind = PrideLasers.kindOf(type) ?: continue
            val palette = PrideLasers.flagFor(bullet) ?: continue

            val oldZ = Draw.z()
            // Draw just above the hidden vanilla pass so its remaining base line cannot cover us.
            Draw.z(if(PrideLasers.raisesLayer(type)) max(type.layer, Layer.effect + 0.03f) else type.layer + 0.0001f)

            when(kind) {
                BeamKind.laser -> drawLaser(bullet, type as LaserBulletType, palette.colors)
                BeamKind.continuousLaser -> drawContinuousLaser(bullet, type as ContinuousLaserBulletType, palette.colors, PrideLasers.raisesLayer(type))
                BeamKind.continuousFlame -> drawContinuousFlame(bullet, type as ContinuousFlameBulletType, palette.colors)
            }

            Draw.z(oldZ)
        }

        Draw.reset()
    }

    private fun drawLaser(b: Bullet, type: LaserBulletType, colors: Array<Color>) {
        val z = Draw.z()
        val originalCount = max(type.colors.size, 1)
        val falloff = if(colors.size <= 1) {
            type.lengthFalloff
        }else{
            Mathf.pow(type.lengthFalloff, (originalCount - 1f) / (colors.size - 1f))
        }

        val realLength = b.fdata
        val f = Mathf.curve(b.fin(), 0f, 0.2f)
        val baseLen = realLength * f
        var cwidth = type.width
        var compound = 1f

        Draw.color()
        Lines.lineAngle(b.x, b.y, b.rotation(), baseLen)
        for(c in colors.indices) {
            Draw.color(colors[c])
            cwidth *= if(c == 0) type.lengthFalloff else falloff
            Lines.stroke(cwidth * b.fout())
            Lines.lineAngle(b.x, b.y, b.rotation(), baseLen, false)

            Tmp.v1.trns(b.rotation(), baseLen)
            Drawf.tri(b.x + Tmp.v1.x, b.y + Tmp.v1.y, Lines.getStroke(), cwidth * 2f + type.width / 2f, b.rotation())

            Fill.circle(b.x, b.y, cwidth * b.fout())
            for(i in Mathf.signs) {
                Drawf.tri(b.x, b.y, type.sideWidth * b.fout() * cwidth, type.sideLength * compound, b.rotation() + type.sideAngle * i.toFloat())
            }

            compound *= falloff
        }

        Draw.reset()

        Tmp.v1.trns(b.rotation(), baseLen * 1.1f)
        Drawf.light(b.x, b.y, b.x + Tmp.v1.x, b.y + Tmp.v1.y, type.width * 1.4f * b.fout(), colors[0], 0.6f)
        Draw.z(z)
    }

    private fun drawContinuousLaser(b: Bullet, type: ContinuousLaserBulletType, colors: Array<Color>, flagBeam: Boolean) {
        val z = Draw.z()
        val fadeTime = type.fadeTime
        val fout = Mathf.clamp(
            if(b.time > type.lifetime - fadeTime) 1f - (b.time - (type.lifetime - fadeTime)) / fadeTime else 1f
        )
        val realLength = Damage.findLength(b, type.length * fout, type.laserAbsorb, type.pierceCap)
        val rot = b.rotation()
        val originalCount = max(type.colors.size, 1)

        for(i in colors.indices) {
            Tmp.c1.set(colors[i])
            if(!flagBeam) Tmp.c1.value(1f)
            Draw.color(Tmp.c1.mul(1f + Mathf.absin(Time.time, 1f, 0.1f)))

            val colorFin = if(colors.size <= 1) 0f else i / (colors.size - 1f)
            val baseStroke = Mathf.lerp(type.strokeFrom, type.strokeTo, colorFin)
            val stroke = (type.width + Mathf.absin(Time.time, type.oscScl, type.oscMag)) * fout * baseStroke
            val ellipseLenScl = Mathf.lerp(1f - colorFin * (originalCount - 1f) / originalCount, 1f, type.pointyScaling)

            Lines.stroke(stroke)
            Lines.lineAngle(b.x, b.y, rot, max(0f, realLength - type.frontLength), false)

            Drawf.flameFront(b.x, b.y, type.divisions, rot + 180f, type.backLength, stroke / 2f)

            Tmp.v1.trnsExact(rot, max(0f, realLength - type.frontLength))
            Drawf.flameFront(b.x + Tmp.v1.x, b.y + Tmp.v1.y, type.divisions, rot, type.frontLength * ellipseLenScl, stroke / 2f)
        }

        Tmp.v1.trns(rot, realLength * 1.1f)
        Drawf.light(b.x, b.y, b.x + Tmp.v1.x, b.y + Tmp.v1.y, type.lightStroke, PrideLasers.lightColor(type), type.lightOpacity)
        Draw.reset()
        Draw.z(z)
    }

    private fun drawContinuousFlame(b: Bullet, type: ContinuousFlameBulletType, colors: Array<Color>) {
        val z = Draw.z()
        val mult = b.fin(type.lengthInterp)
        val realLength = Damage.findLength(b, type.length * mult, type.laserAbsorb, type.pierceCap)
        val sin = Mathf.sin(Time.time, type.oscScl, type.oscMag)
        val originalCount = max(type.colors.size, 1)
        val pans = type.lengthWidthPans

        for(i in colors.indices) {
            val layer = if(colors.size <= 1) 0f else i * (originalCount - 1f) / (colors.size - 1f)
            val base = layer.toInt() * 3
            val to = min(base + 3, pans.size - 3)
            if(pans.size < 6 || base < 0 || to < 0 || to + 2 >= pans.size) continue

            val frac = layer - layer.toInt()

            Draw.color(Tmp.c1.set(colors[i]).mul(0.9f).mul(1f + Mathf.absin(Time.time, 1f, 0.1f)))
            Drawf.flame(
                b.x, b.y, type.divisions, b.rotation(),
                realLength * Mathf.lerp(pans[base], pans[to], frac) * (1f - sin),
                type.width * Mathf.lerp(pans[base + 1], pans[to + 1], frac) * mult * (1f + sin),
                Mathf.lerp(pans[base + 2], pans[to + 2], frac)
            )
        }

        if(type.drawFlare) {
            Draw.color(PrideLasers.flareColor(type))
            Draw.z(type.flareLayer)

            val angle = Time.time * type.flareRotSpeed + (if(type.rotateFlare) b.rotation() else 0f)

            for(i in 0..3) {
                Drawf.tri(b.x, b.y, type.flareWidth, type.flareLength * (mult + sin), i * 90 + 45 + angle)
            }

            Draw.color()
            for(i in 0..3) {
                Drawf.tri(b.x, b.y, type.flareWidth * type.flareInnerScl, type.flareLength * type.flareInnerLenScl * (mult + sin), i * 90 + 45 + angle)
            }
        }

        Tmp.v1.trns(b.rotation(), realLength * 1.1f)
        Drawf.light(b.x, b.y, b.x + Tmp.v1.x, b.y + Tmp.v1.y, type.lightStroke, PrideLasers.lightColor(type), type.lightOpacity)
        Draw.reset()
        Draw.z(z)
    }
}
