package com.ds4cc.cluckhorizon.ui

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import com.ds4cc.cluckhorizon.render.Ink
import com.ds4cc.cluckhorizon.render.SectorLook
import com.ds4cc.cluckhorizon.render.Type
import com.ds4cc.cluckhorizon.render.withAlpha
import com.ds4cc.cluckhorizon.sim.BossState
import com.ds4cc.cluckhorizon.sim.Content
import com.ds4cc.cluckhorizon.sim.GameSim
import com.ds4cc.cluckhorizon.sim.SimMode
import com.ds4cc.cluckhorizon.sim.Special
import com.ds4cc.cluckhorizon.sim.Tuning
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Everything drawn over the playfield during a flight. All strings are prepared per encounter. */
class Hud(private val kit: Kit) {
    private val vp = kit.vp
    private val type = kit.type
    private val sprites = kit.sprites
    private val cx = vp.centreX
    private val path = Path()

    /** Darkens the sky behind the top row so the readouts stay legible with birds flying through. */
    private val scrimBottom = vp.safeTop + 104f
    private val scrim = Paint().apply {
        shader = LinearGradient(0f, vp.top, 0f, scrimBottom, 0x9902090B.toInt(), 0x0002090B, Shader.TileMode.CLAMP)
    }

    private var sectorLine = ""
    private var bannerTop = ""
    private var bannerName = ""
    private var bannerNote = ""
    private var bannerT = 9f
    private var bannerLength = 1.8f
    private var accent = Ink.TEAL
    private var commander = false

    private var toast = ""
    private var toastT = 9f
    private var toastColor = Ink.WHITE
    private var scorePulse = 0f
    private var shownScore = 0
    private var hpShown = 1f

    private val attackNames = Special.entries.map {
        when (it) {
            Special.RADIAL -> "EGG BURST"
            Special.SWEEP -> "SWEEPING FIRE"
            Special.SPIRAL -> "SPIRAL"
            Special.CHARGE -> "CHARGE! CLEAR THE LANE"
            Special.SUMMON -> "CALLING BACKUP"
        }
    }

    fun onEncounter(sim: GameSim) {
        accent = SectorLook.all[sim.sector].accent
        commander = sim.onCommander
        sectorLine = "${sim.sector + 1} · ${sim.sectorDef.name}"
        val first = sim.wave == 0
        bannerTop = when {
            commander -> "SECTOR COMMANDER"
            first -> "SECTOR ${sim.sector + 1}"
            else -> "WAVE ${sim.wave + 1} OF ${sim.waveCount}"
        }
        bannerName = if (first) sim.sectorDef.name else sim.encounterName
        bannerNote = if (first) sim.sectorDef.subtitle else ""
        bannerLength = if (first) Tuning.SECTOR_INTRO_S + 0.2f else 1.9f
        bannerT = 0f
        hpShown = 1f
    }

    fun toast(text: String, color: Int) {
        toast = text
        toastColor = color
        toastT = 0f
    }

    fun update(dt: Float, sim: GameSim) {
        bannerT += dt
        toastT += dt
        scorePulse = max(0f, scorePulse - dt * 4f)
        if (sim.score != shownScore) {
            shownScore = sim.score
            scorePulse = 1f
        }
        if (sim.boss.active) {
            val hp = sim.boss.hp.toFloat() / sim.boss.maxHp
            hpShown += (hp - hpShown) * min(1f, dt * 5f)
        }
    }

    fun draw(c: Canvas, sim: GameSim, best: Int, controls: Controls, t: Float, reducedMotion: Boolean = false) {
        c.drawRect(vp.left, vp.top, vp.right, scrimBottom, scrim)
        drawScore(c, sim, best)
        drawRoute(c, sim, t, reducedMotion)
        drawWeapon(c, sim, controls)
        if (sim.mode == SimMode.PLAY) drawControls(c, sim, controls, t)
        drawToast(c)
        if (bannerT < bannerLength) drawBanner(c, reducedMotion)
    }

    private fun drawScore(c: Canvas, sim: GameSim, best: Int) {
        val x = vp.safeLeft + 18f
        val y = vp.safeTop
        type.number(c, sim.score, x, y + 34f, 28f + scorePulse * 2f, Ink.WHITE, outline = Ink.NIGHT, pad = 6)
        type.text(c, "BEST", x, y + 54f, 15f, Ink.TEAL_LIGHT, outline = Ink.NIGHT)
        type.number(c, max(best, sim.score), x + 37f, y + 54f, 15f, Ink.TEAL_LIGHT, face = Type.Face.LABEL, outline = Ink.NIGHT, pad = 6)
        // Spare couriers, then missiles in stock.
        var lx = x + 9f
        for (i in 0 until sim.lives) {
            sprites.draw(c, sprites.courier[3], lx, y + 74f, 0.4f)
            lx += 23f
        }
        lx = max(lx, x + 78f) + 4f
        sprites.draw(c, sprites.missile, lx, y + 74f, 0.62f)
        type.number(c, sim.missileCount, lx + 9f, y + 80f, 17f, Ink.CREAM, outline = Ink.NIGHT, face = Type.Face.LABEL)
    }

    private fun drawRoute(c: Canvas, sim: GameSim, t: Float, reducedMotion: Boolean = false) {
        val y = vp.safeTop
        if (sim.boss.active) {
            drawBossBar(c, sim, y, t, reducedMotion)
            return
        }
        type.text(c, sectorLine, cx, y + 24f, 19f, accent, Paint.Align.CENTER, outline = Ink.NIGHT, spacing = 0.05f)
        // One pip per formation and a diamond for the commander.
        val n = sim.waveCount + 1
        val step = 25f
        val x0 = cx - (n - 1) * step / 2f
        for (i in 0 until n) {
            val px = x0 + i * step
            val done = i < sim.wave
            val here = i == sim.wave
            kit.fill.color = if (done) accent else if (here) Ink.WHITE else 0x66FFFFFF
            if (i == n - 1) {
                val s = if (here) 8f else 6.5f
                path.rewind()
                path.moveTo(px, y + 38f - s); path.lineTo(px + s, y + 38f); path.lineTo(px, y + 38f + s); path.lineTo(px - s, y + 38f)
                path.close()
                c.drawPath(path, kit.fill)
            } else {
                c.drawRoundRect(px - 8.5f, y + 35.5f, px + 8.5f, y + 40.5f, 2.5f, 2.5f, kit.fill)
            }
        }
        type.text(c, sim.encounterName, cx, y + 60f, 16f, Ink.CREAM, Paint.Align.CENTER, outline = Ink.NIGHT)
    }

    private fun drawBossBar(c: Canvas, sim: GameSim, y: Float, t: Float, reducedMotion: Boolean = false) {
        val b = sim.boss
        val w = 380f
        val l = cx - w / 2f
        val warning = b.state == BossState.WARN
        type.text(c, sim.encounterName, cx, y + 23f, 20f, if (b.enraged) 0xFFFF8A65.toInt() else Ink.CREAM, Paint.Align.CENTER, outline = Ink.NIGHT, spacing = 0.06f)
        kit.fill.color = 0xCC02090B.toInt()
        c.drawRoundRect(l - 3f, y + 30f, l + w + 3f, y + 45f, 5f, 5f, kit.fill)
        kit.fill.color = 0x99FFFFFF.toInt()
        c.drawRoundRect(l, y + 33f, l + w * hpShown, y + 42f, 3f, 3f, kit.fill)
        val hp = b.hp.toFloat() / b.maxHp
        kit.fill.color = if (b.enraged) 0xFFFF5A36.toInt() else accent
        if (hp > 0f) c.drawRoundRect(l, y + 33f, l + w * hp, y + 42f, 3f, 3f, kit.fill)
        kit.fill.color = 0xCC02090B.toInt()
        c.drawRect(cx - 1f, y + 33f, cx + 1f, y + 42f, kit.fill)
        if (warning && (reducedMotion || sin(t * 30f) > -0.4f)) {
            type.text(c, attackNames[b.pending.ordinal], cx, y + 63f, 17f, Ink.YELLOW, Paint.Align.CENTER, outline = 0xFF5C1200.toInt(), spacing = 0.05f)
        }
    }

    private fun drawWeapon(c: Canvas, sim: GameSim, controls: Controls) {
        val right = controls.pause.x - controls.pause.r - 14f
        val y = vp.safeTop
        type.text(c, Content.weapons[sim.weapon], right, y + 26f, 17f, Ink.TEAL_LIGHT, Paint.Align.RIGHT, outline = Ink.NIGHT)
        for (i in Content.weapons.indices) {
            val l = right - 88f + i * 23f
            kit.fill.color = 0xCC02090B.toInt()
            c.drawRoundRect(l - 1.5f, y + 33.5f, l + 20.5f, y + 42.5f, 3f, 3f, kit.fill)
            kit.fill.color = if (i <= sim.weapon) Ink.TEAL else 0x44FFFFFF
            c.drawRoundRect(l, y + 35f, l + 19f, y + 41f, 2f, 2f, kit.fill)
        }
    }

    private fun drawControls(c: Canvas, sim: GameSim, k: Controls, t: Float) {
        // Pause.
        disc(c, k.pause, 0x99061A1E.toInt(), Ink.TEAL_LIGHT.withAlpha(0.7f))
        kit.fill.color = Ink.CREAM
        val p = k.pause
        val bar = p.r * 0.16f
        c.drawRoundRect(p.x - p.r * 0.32f - bar, p.y - p.r * 0.38f, p.x - p.r * 0.32f + bar, p.y + p.r * 0.38f, 2f, 2f, kit.fill)
        c.drawRoundRect(p.x + p.r * 0.32f - bar, p.y - p.r * 0.38f, p.x + p.r * 0.32f + bar, p.y + p.r * 0.38f, 2f, 2f, kit.fill)

        // Missile button with the count inside.
        val m = k.missile
        val ready = sim.missileCount > 0 && sim.ship.alive
        val nudge = ready && sim.boss.active && sin(t * 5f) > 0.3f
        disc(c, m, if (ready) 0x88B93F06.toInt() else 0x66222222, if (nudge) Ink.YELLOW else if (ready) Ink.ORANGE.withAlpha(0.9f) else 0x66FFFFFF)
        sprites.draw(c, sprites.missile, m.x - m.r * 0.3f, m.y, m.r / 27f, if (ready) 1f else 0.4f)
        type.number(c, sim.missileCount, m.x + m.r * 0.4f, m.y + m.r * 0.26f, m.r * 0.74f, if (ready) Ink.WHITE else 0x99FFFFFF.toInt(), Paint.Align.CENTER, outline = Ink.NIGHT.withAlpha(0.6f))

        if (!k.stickMode) return
        disc(c, k.fire, if (k.fire.held) 0xBB14A67C.toInt() else 0x77087358, Ink.TEAL_LIGHT.withAlpha(0.9f))
        type.text(c, "FIRE", k.fire.x, k.fire.y + k.fire.r * 0.17f, k.fire.r * 0.48f, Ink.WHITE, Paint.Align.CENTER, outline = Ink.NIGHT.withAlpha(0.6f))
        if (k.stickPointer != Controls.NONE) {
            kit.fill.color = 0x55061A1E
            c.drawCircle(k.stickX, k.stickY, k.stickR, kit.fill)
            kit.line.color = Ink.TEAL_LIGHT.withAlpha(0.6f)
            kit.line.strokeWidth = 3f
            c.drawCircle(k.stickX, k.stickY, k.stickR, kit.line)
            kit.fill.color = Ink.TEAL.withAlpha(0.85f)
            c.drawCircle(k.knobX, k.knobY, k.stickR * 0.42f, kit.fill)
        }
    }

    private fun disc(c: Canvas, b: RoundButton, face: Int, edge: Int) {
        kit.fill.color = face
        c.drawCircle(b.x, b.y, if (b.held) b.r * 0.95f else b.r, kit.fill)
        kit.line.color = edge
        kit.line.strokeWidth = 3f
        c.drawCircle(b.x, b.y, if (b.held) b.r * 0.95f else b.r, kit.line)
    }

    /** Pickup news sits under the route readout, clear of the eggs around the ship. */
    private fun drawToast(c: Canvas) {
        if (toastT > TOAST_S) return
        val a = min(1f, (TOAST_S - toastT) * 3f)
        val pop = 1f + max(0f, 0.18f - toastT) * 1.6f
        type.text(c, toast, cx, vp.safeTop + 90f, 21f * pop, toastColor.withAlpha(a), Paint.Align.CENTER, outline = Ink.NIGHT.withAlpha(a), spacing = 0.04f)
    }

    private fun drawBanner(c: Canvas, reducedMotion: Boolean = false) {
        val inT = (bannerT / 0.28f).coerceIn(0f, 1f)
        val out = ((bannerLength - bannerT) / 0.3f).coerceIn(0f, 1f)
        val a = min(inT, out)
        val slide = if (reducedMotion) 0f else (1f - inT) * (1f - inT) * 90f
        val y = 262f
        val tall = if (bannerNote.isEmpty()) 38f else 56f
        kit.fill.color = 0xFF02090B.toInt().withAlpha(0.55f * a)
        c.drawRect(vp.left, y - 46f, vp.right, y + tall, kit.fill)
        val edge = if (commander) Ink.RED else accent
        kit.fill.color = edge.withAlpha(a)
        c.drawRect(vp.left, y - 48f, vp.right, y - 45f, kit.fill)
        c.drawRect(vp.left, y + tall - 1f, vp.right, y + tall + 2f, kit.fill)
        type.text(c, bannerTop, cx - slide, y - 20f, 19f, edge.withAlpha(a), Paint.Align.CENTER, spacing = 0.16f)
        type.text(c, bannerName, cx + slide, y + 20f, 38f, Ink.CREAM.withAlpha(a), Paint.Align.CENTER, Type.Face.DISPLAY, maxWidth = 860f)
        if (bannerNote.isNotEmpty()) type.text(c, bannerNote, cx - slide, y + 45f, 19f, Ink.WHITE.withAlpha(a * 0.9f), Paint.Align.CENTER)
    }

    private companion object {
        const val TOAST_S = 1.7f
    }
}
