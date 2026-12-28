package com.ds4cc.cluckhorizon.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.ds4cc.cluckhorizon.render.Backdrop
import com.ds4cc.cluckhorizon.render.FieldRenderer
import com.ds4cc.cluckhorizon.render.Ink
import com.ds4cc.cluckhorizon.render.Type
import com.ds4cc.cluckhorizon.render.withAlpha
import com.ds4cc.cluckhorizon.sim.Content
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Preferences form, reachable from the title and from pause. */
class SettingsMenu(host: Host, kit: Kit, private val returnTo: Screen) : Menu(host, kit) {
    override val overlay = returnTo == Screen.PAUSE
    private val sheet: Kit.Sheet
    private var s = host.store.settings

    init {
        val h = kit.buttonH
        val rowH = min(h + 10f, (vp.safeBottom - vp.safeTop - 24f - 60f - 24f) / 4f)
        val w = min(1080f, vp.safeRight - vp.safeLeft - 32f)
        val cx = (vp.safeLeft + vp.safeRight) / 2f
        val cy = (vp.safeTop + vp.safeBottom) / 2f
        val sheetH = 60f + rowH * 4 + 24f
        sheet = Kit.Sheet(RectF(cx - w / 2f, cy - sheetH / 2f, cx + w / 2f, cy + sheetH / 2f), 38f)
        val pad = 30f
        val gutter = 44f
        val colW = (w - pad * 2 - gutter) / 2f
        val labelW = min(170f, colW * 0.36f)
        fun cell(col: Int, row: Int): RectF {
            val l = sheet.r.left + pad + col * (colW + gutter)
            val y = sheet.r.top + 60f + row * rowH
            return RectF(l, y + (rowH - h) / 2f, l + colW, y + (rowH + h) / 2f)
        }
        val offOn = arrayOf("OFF", "ON")
        fun flag(b: Boolean) = if (b) 1 else 0
        widgets += Slider(cell(0, 0), "MUSIC", s.music, labelW) { put(s.copy(music = it)) }
        widgets += Slider(cell(1, 0), "SOUND", s.effects, labelW) { put(s.copy(effects = it)) }
        widgets += Choice(cell(0, 1), "CONTROLS", arrayOf("DRAG", "STICK"), flag(s.stick), labelW) { put(s.copy(stick = it == 1)) }
        widgets += Choice(cell(1, 1), "DRAG FIRE", arrayOf("ALWAYS", "WHILE TOUCHING"), flag(!s.alwaysFire), labelW) { put(s.copy(alwaysFire = it == 0)) }
        widgets += Choice(cell(0, 2), "BUTTONS", arrayOf("RIGHT", "LEFT"), flag(s.leftHanded), labelW) { put(s.copy(leftHanded = it == 1)) }
        widgets += Choice(cell(1, 2), "VIBRATION", offOn, flag(s.haptics), labelW) { put(s.copy(haptics = it == 1)) }
        widgets += Choice(cell(0, 3), "LESS MOTION", offOn, flag(s.reducedMotion), labelW) { put(s.copy(reducedMotion = it == 1)) }
        val done = cell(1, 3)
        widgets += Button(RectF(done.left + labelW, done.top + 2f, done.right - 3f, done.bottom - 4f), "DONE", Tone.PRIMARY, 23f) { back() }
    }

    private fun put(next: Settings) {
        s = next
        host.applySettings(next)
    }

    override fun paint(c: Canvas, backdrop: Backdrop) {
        kit.dim(c, if (overlay) 0.6f else 0.35f)
        kit.paper(c, sheet)
        kit.type.text(c, "COURIER PREFERENCES", sheet.r.left + 28f, sheet.headerBaseline, 22f, Ink.WHITE, spacing = 0.05f)
        kit.type.text(c, "FORM 8-B", sheet.r.right - 28f, sheet.headerBaseline, 17f, 0xCCFFFFFF.toInt(), Paint.Align.RIGHT)
    }

    override fun back() = host.go(returnTo)
}

/** Three illustrated cards. Also shown once before the very first flight. */
class HowToMenu(host: Host, kit: Kit, private val field: FieldRenderer, private val beforeFlight: Boolean) : Menu(host, kit) {
    private val cards: Array<Kit.Sheet>
    private val stick = host.store.settings.stick
    private val titles = arrayOf(if (stick) "STEER WITH THE STICK" else "DRAG TO FLY", "LAUNCH MISSILES", "GRAB THE CARGO")
    private val lines = arrayOf(
        if (stick) arrayOf("Rest a thumb on the ${if (host.store.settings.leftHanded) "right" else "left"}: a stick", "appears under it. Hold FIRE on", "the other side.")
        else arrayOf("Touch anywhere and drag. The ship", "copies your finger from a distance.", if (host.store.settings.alwaysFire) "Guns fire on their own." else "Guns fire while you touch."),
        arrayOf("Tap the round button. Missiles hit", "commanders hard and scramble", "nearby eggs."),
        arrayOf("CRATE: a better weapon.", "RATIONS: one more missile.", "Every 5,000 points: a life."),
    )

    init {
        val h = kit.buttonH
        val gap = 16f
        val left = vp.safeLeft + 22f
        val w = (vp.safeRight - vp.safeLeft - 44f - gap * 2) / 3f
        val room = vp.safeBottom - h - 32f - (vp.safeTop + 66f)
        val cardH = min(430f, room)
        val top = vp.safeTop + 66f + (room - cardH) / 2f
        val bottom = top + cardH
        cards = Array(3) { i -> Kit.Sheet(RectF(left + i * (w + gap), top, left + i * (w + gap) + w, bottom), 34f) }
        val cx = (vp.safeLeft + vp.safeRight) / 2f
        widgets += Button(RectF(cx - 150f, vp.safeBottom - h - 14f, cx + 150f, vp.safeBottom - 14f),
            if (beforeFlight) "START FLYING" else "GOT IT", Tone.PRIMARY, 25f) { back() }
    }

    override fun paint(c: Canvas, backdrop: Backdrop) {
        kit.dim(c, 0.45f)
        val cx = (vp.safeLeft + vp.safeRight) / 2f
        kit.type.text(c, "HANDLING INSTRUCTIONS", cx, vp.safeTop + 44f, 32f, Ink.CREAM, Paint.Align.CENTER, Type.Face.DISPLAY, Ink.NIGHT)
        for (i in cards.indices) {
            val r = cards[i].r
            kit.paper(c, cards[i])
            kit.type.text(c, titles[i], r.centerX(), cards[i].headerBaseline, 20f, Ink.WHITE, Paint.Align.CENTER, maxWidth = r.width() - 40f)
            val textTop = r.bottom - 78f
            for (k in 0..2) kit.type.text(c, lines[i][k], r.centerX(), textTop + k * 24f, 19f, Kit.INK, Paint.Align.CENTER, maxWidth = r.width() - 34f)
            scene(c, i, r.centerX(), (r.top + 44f + textTop - 22f) / 2f, r.width(), textTop - 22f - r.top - 52f)
        }
    }

    private fun scene(c: Canvas, index: Int, cx: Float, cy: Float, w: Float, h: Float) {
        kit.fill.color = Ink.NIGHT
        c.drawRoundRect(cx - w / 2f + 18f, cy - h / 2f, cx + w / 2f - 18f, cy + h / 2f, 8f, 8f, kit.fill)
        c.save()
        c.clipRect(cx - w / 2f + 18f, cy - h / 2f, cx + w / 2f - 18f, cy + h / 2f)
        when (index) {
            0 -> {
                val swing = sin(t * 1.8f)
                val x = cx + swing * w * 0.2f
                field.drawShip(c, x, cy - h * 0.16f, kotlin.math.cos(t * 1.8f) * 260f, t, size = 1.6f)
                val fx = x + w * 0.08f
                val fy = cy + h * 0.27f
                kit.line.color = Ink.TEAL_LIGHT.withAlpha(0.8f)
                kit.line.strokeWidth = 3f
                if (stick) {
                    c.drawCircle(cx, fy, 34f, kit.line)
                    kit.fill.color = Ink.TEAL_LIGHT
                    c.drawCircle(cx + swing * 30f, fy, 15f, kit.fill)
                    c.restore()
                    return
                }
                c.drawLine(cx - w * 0.27f, fy, cx + w * 0.36f, fy, kit.line)
                kit.fill.color = Ink.CREAM.withAlpha(0.3f)
                c.drawCircle(fx, fy, 24f, kit.fill)
                kit.fill.color = Ink.CREAM
                c.drawCircle(fx, fy, 14f, kit.fill)
            }
            1 -> {
                val u = (t * 0.55f) % 1f
                val y = cy + h * 0.42f - u * h * 1.05f
                kit.sprites.draw(c, kit.sprites.glowWarm, cx - w * 0.17f, y + 34f, 1.2f, 0.6f)
                kit.sprites.drawTurned(c, kit.sprites.missile, cx - w * 0.17f, y, 0f, 2.2f)
                missileBadge(c, cx + w * 0.17f, cy, min(52f, h * 0.36f))
            }
            else -> {
                val bob = sin(t * 3f) * 4f
                kit.sprites.draw(c, kit.sprites.crate, cx - w * 0.18f, cy + bob, 2f)
                kit.sprites.draw(c, kit.sprites.rations, cx + w * 0.18f, cy - bob, 2f)
            }
        }
        c.restore()
    }

    private fun missileBadge(c: Canvas, x: Float, y: Float, r: Float) {
        kit.fill.color = 0xFFB93F06.toInt()
        c.drawCircle(x, y, r, kit.fill)
        kit.line.color = Ink.YELLOW
        kit.line.strokeWidth = 3f
        c.drawCircle(x, y, r, kit.line)
        kit.sprites.draw(c, kit.sprites.missile, x - r * 0.3f, y, r / 28f)
        kit.type.number(c, 3, x + r * 0.42f, y + r * 0.24f, r * 0.72f, Ink.WHITE, Paint.Align.CENTER)
    }

    override fun back() {
        host.store.markHowToSeen()
        if (beforeFlight) host.resumePlay() else host.go(Screen.TITLE)
    }
}

class PauseMenu(host: Host, kit: Kit) : Menu(host, kit) {
    override val overlay = true
    private val sheet: Kit.Sheet
    private val route: String
    private val wave: String

    init {
        val h = kit.buttonH
        val w = min(620f, vp.safeRight - vp.safeLeft - 40f)
        val sheetH = 130f + h * 2 + 14f + 30f
        val cx = (vp.safeLeft + vp.safeRight) / 2f
        val top = (vp.safeTop + vp.safeBottom - sheetH) / 2f
        sheet = Kit.Sheet(RectF(cx - w / 2f, top, cx + w / 2f, top + sheetH), 40f)
        val y = top + 130f
        val gap = 14f
        val bw = (w - 60f - gap) / 2f
        fun cell(col: Int, row: Int): RectF {
            val l = sheet.r.left + 30f + col * (bw + gap)
            val t0 = y + row * (h + gap)
            return RectF(l, t0, l + bw, t0 + h)
        }
        widgets += Button(cell(0, 0), "RESUME", Tone.PRIMARY, 25f) { host.resumePlay() }
        widgets += Button(cell(1, 0), "SETTINGS", Tone.PAPER, 21f) { host.go(Screen.SETTINGS) }
        widgets += Button(cell(0, 1), "RESTART SECTOR", Tone.PAPER, 21f) { host.restartSector() }
        widgets += Button(cell(1, 1), "SAVE & QUIT", Tone.PAPER, 21f) { host.quitToTitle() }
        val sim = host.sim
        route = if (sim == null) "" else "SECTOR ${sim.sector + 1} · ${sim.sectorDef.name}"
        wave = sim?.encounterName.orEmpty()
    }

    override fun paint(c: Canvas, backdrop: Backdrop) {
        kit.dim(c, 0.6f)
        kit.paper(c, sheet)
        val r = sheet.r
        kit.type.text(c, "DELIVERY ON HOLD", r.left + 28f, sheet.headerBaseline, 24f, Ink.WHITE, spacing = 0.05f)
        kit.barcode(c, r.right - 128f, r.top + 18f, 100f, 24f, 41, 0xDDFFFFFF.toInt())
        kit.type.text(c, route, r.left + 32f, r.top + 82f, 21f, Kit.INK, maxWidth = r.width() - 64f)
        kit.type.text(c, wave, r.left + 32f, r.top + 107f, 18f, Kit.INK_SOFT, maxWidth = r.width() - 64f)
    }

    override fun back() = host.resumePlay()
}
