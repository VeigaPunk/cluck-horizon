package com.ds4cc.cluckhorizon.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.ds4cc.cluckhorizon.render.Backdrop
import com.ds4cc.cluckhorizon.render.FieldRenderer
import com.ds4cc.cluckhorizon.render.Ink
import com.ds4cc.cluckhorizon.render.SectorLook
import com.ds4cc.cluckhorizon.render.Sprites
import com.ds4cc.cluckhorizon.render.withAlpha
import com.ds4cc.cluckhorizon.sim.Content
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

class TitleMenu(host: Host, kit: Kit, private val field: FieldRenderer) : Menu(host, kit) {
    /** Screen centre, in line with the sunrise; only drifts if a cutout would touch the logo. */
    private val logoW = min(880f, (vp.safeRight - vp.safeLeft) * 0.88f)
    private val cx = vp.centreX.coerceIn(vp.safeLeft + logoW / 2f, vp.safeRight - logoW / 2f)
    private val logoY = vp.safeTop + logoW * 0.115f + 14f
    private val tagY = logoY + logoW * 0.115f + 20f
    private val footer: String
    private val flockLeft: Float

    init {
        val h = kit.buttonH
        val checkpoint = host.store.checkpoint
        val gap = 13f
        val rows = if (checkpoint != null) 3 else 2
        val footerY = vp.safeBottom - 12f
        val free = footerY - 24f - (tagY + 14f)
        val main = min(h * 1.18f, (free - gap * (rows - 1)) / rows)
        val small = min(h, main)
        var y = tagY + 14f + (free - main - small * (rows - 1) - gap * (rows - 1)) / 2f
        val w = 330f

        fun wide(height: Float) = RectF(cx - w / 2f, y, cx + w / 2f, y + height).also { y += height + gap }
        if (checkpoint != null) {
            val where = "SECTOR ${checkpoint.sector + 1} · " +
                if (checkpoint.wave >= Content.sectors[checkpoint.sector].waves.size) "COMMANDER" else "WAVE ${checkpoint.wave + 1}"
            widgets += Button(wide(main), "CONTINUE", Tone.PRIMARY, 27f, where) { host.continueFlight() }
            widgets += Button(wide(small), "PLAY FROM THE START", Tone.PAPER, 22f) { host.startSector(0) }
        } else {
            widgets += Button(wide(main), "PLAY", Tone.PRIMARY, 32f) { host.startSector(0) }
        }
        val third = min(214f, (vp.safeRight - vp.safeLeft - 60f) / 3f)
        flockLeft = cx + third * 1.5f + gap + 46f
        val x0 = cx - third * 1.5f - gap
        fun cell(i: Int) = RectF(x0 + i * (third + gap), y, x0 + i * (third + gap) + third, y + small)
        widgets += Button(cell(0), "SECTORS", Tone.DARK, 20f) { host.go(Screen.SECTORS) }
        widgets += Button(cell(1), "SETTINGS", Tone.DARK, 20f) { host.go(Screen.SETTINGS) }
        widgets += Button(cell(2), "HOW TO PLAY", Tone.DARK, 20f) { host.go(Screen.HOW_TO) }

        footer = "BEST %06d   ·   %d OF %d SECTORS OPEN".format(host.store.best, host.store.unlocked + 1, Content.sectors.size)
    }

    override fun paint(c: Canvas, backdrop: Backdrop) {
        // A small chase above the horizon: the courier leads, the flock objects.
        val w = vp.width
        val travel = (t * 0.045f) % 1.25f - 0.12f
        val sx = vp.left + w * 0.1f
        val sy = vp.centreY + 60f + sin(t * 1.3f) * 13f
        c.save()
        c.rotate(12f, sx, sy)
        field.drawShip(c, sx, sy, sin(t * 1.3f + 1.2f) * 130f, t, size = 2.5f)
        c.restore()
        for (i in 0 until 5) {
            val type = i % 3
            // The lower birds share their height with the buttons, so they keep clear of them.
            val home = vp.right - w * (0.055f + 0.055f * (i % 3))
            val bx = (if (i < 3) home else max(home, min(flockLeft, vp.right - 44f))) + sin(t * 1.1f + i) * (if (i < 3) 12f else 4f)
            val by = vp.centreY - 26f + i * 47f + sin(t * 1.7f + i * 1.3f) * 9f
            val frame = ((sin(t * 9f + i * 2f) + 1f) * 0.5f * (Sprites.FLAPS - 1)).roundToInt()
            kit.sprites.drawTurned(c, kit.sprites.birds[type][frame], bx, by, 9f, 1.35f)
        }
        if (travel in -0.1f..1.1f) {
            kit.sprites.drawTurned(c, kit.sprites.debris[0], vp.left + w * travel, vp.bottom - 40f - travel * 50f, t * 40f, 0.5f, 0.55f)
        }
        kit.drawLogo(c, cx, logoY, logoW)
        kit.type.text(c, "Special delivery. Hostile airspace.", cx, tagY, 21f, Ink.CREAM, Paint.Align.CENTER, outline = Ink.NIGHT)
        kit.type.text(c, footer, cx, vp.safeBottom - 12f, 16f, Ink.TEAL_LIGHT, Paint.Align.CENTER, outline = Ink.NIGHT, spacing = 0.06f)
    }

    override fun back() = host.exitApp()
}

/** Sector select: eight parcel labels. */
class SectorMenu(host: Host, kit: Kit) : Menu(host, kit) {
    private var pending: Int? = null
    private var confirmSheet: Kit.Sheet? = null

    init {
        showSectors()
    }

    private fun clearWidgets() {
        widgets.forEach { (it as? SectorCard)?.recycle() }
        widgets.clear()
        resetFocus()
    }

    private fun showSectors() {
        clearWidgets()
        pending = null
        confirmSheet = null
        val h = kit.buttonH
        val header = vp.safeTop + h + 26f
        val left = vp.safeLeft + 18f
        val gap = 12f
        val w = (vp.safeRight - vp.safeLeft - 36f - gap * 3) / 4f
        val room = vp.safeBottom - 14f - header - gap
        val cardH = min(230f, room / 2f)
        val top = header + (room - cardH * 2f) * 0.4f
        for (i in Content.sectors.indices) {
            val x = left + (i % 4) * (w + gap)
            val y = top + (i / 4) * (cardH + gap)
            widgets += SectorCard(RectF(x, y, x + w, y + cardH), i, i <= host.store.unlocked, host.store.sectorBest(i), kit) { choose(i) }
        }
        widgets += Button(RectF(left, vp.safeTop + 12f, left + 130f, vp.safeTop + 12f + h), "BACK", Tone.DARK, 20f) { back() }
    }

    private fun choose(i: Int) {
        if (host.store.checkpoint == null) host.startSector(i) else showConfirm(i)
    }

    private fun showConfirm(i: Int) {
        clearWidgets()
        pending = i
        val w = min(620f, vp.safeRight - vp.safeLeft - 32f)
        val cx = (vp.safeLeft + vp.safeRight) / 2f
        val cy = (vp.safeTop + vp.safeBottom) / 2f
        val r = RectF(cx - w / 2f, cy - 135f, cx + w / 2f, cy + 135f)
        val sheet = Kit.Sheet(r, 38f)
        confirmSheet = sheet
        val h = kit.buttonH
        val gap = 14f
        val bw = (r.width() - 52f - gap) / 2f
        val y = r.bottom - h - 22f
        widgets += Button(RectF(r.left + 26f, y, r.left + 26f + bw, y + h), "CANCEL", Tone.PAPER, 21f) { showSectors() }
        widgets += Button(RectF(r.left + 26f + bw + gap, y, r.right - 26f, y + h), "START SECTOR ${i + 1}", Tone.DANGER, 20f) {
            host.startSector(i)
        }
    }

    override fun paint(c: Canvas, backdrop: Backdrop) {
        kit.dim(c, if (pending == null) 0.35f else 0.6f)
        val sheet = confirmSheet
        val sector = pending
        if (sheet != null && sector != null) {
            kit.paper(c, sheet)
            val r = sheet.r
            kit.type.text(c, "REPLACE CONTINUE?", r.left + 26f, sheet.headerBaseline, 22f, Ink.WHITE, spacing = 0.05f)
            kit.type.text(c, "Starting sector ${sector + 1} replaces CONTINUE.", r.left + 28f, r.top + 86f, 22f, Kit.INK, maxWidth = r.width() - 56f)
            val saved = host.store.checkpoint
            if (saved != null) {
                val waves = Content.sectors[saved.sector].waves.size
                val where = "sector ${saved.sector + 1}, " + if (saved.wave >= waves) "commander" else "wave ${saved.wave + 1}"
                kit.type.text(c, "Your saved point is $where.", r.left + 28f, r.top + 118f, 19f, Kit.INK_SOFT, maxWidth = r.width() - 56f)
            }
            return
        }
        val cx = (vp.safeLeft + vp.safeRight) / 2f
        val y = vp.safeTop + 12f + kit.buttonH / 2f
        kit.type.text(c, "CHOOSE A ROUTE", cx, y + 3f, 30f, Ink.CREAM, Paint.Align.CENTER, com.ds4cc.cluckhorizon.render.Type.Face.DISPLAY, Ink.NIGHT)
        kit.type.text(c, "Clear a commander to open the next sector.", cx, y + 25f, 16f, Ink.TEAL_LIGHT, Paint.Align.CENTER, outline = Ink.NIGHT)
    }

    override fun back() {
        if (pending != null) showSectors() else host.go(Screen.TITLE)
    }

    fun recycle() = widgets.forEach { (it as? SectorCard)?.recycle() }
}

private class SectorCard(
    r: RectF,
    private val index: Int,
    private val open: Boolean,
    private val best: Int,
    kit: Kit,
    private val onTap: () -> Unit,
) : Widget(r) {
    private val def = Content.sectors[index]
    private val look = SectorLook.all[index]
    private val sheet = Kit.Sheet(r, 27f, if (open) com.ds4cc.cluckhorizon.render.darken(look.nebulaA, 0.35f) else 0xFF5E564B.toInt())
    private val window = RectF(r.left + 12f, r.top + 45f, r.left + 12f + r.width() * 0.4f, r.bottom - 13f)
    private val planetR = min(window.width(), window.height()) * 0.33f
    private val planet = if (!open) null else Backdrop.planetSprite(kit.sprites, look, planetR, index)
    private val number = "SECTOR ${index + 1}"
    private val textX = window.right + 11f
    private val textW = r.right - 16f - textX
    private val outline = Kit.chamfer(RectF(r.left - 4f, r.top - 4f, r.right + 4f, r.bottom + 4f), 8f)

    override val enabled get() = open

    override fun draw(c: Canvas, kit: Kit, focused: Boolean, pressed: Boolean) {
        c.save()
        if (pressed) c.translate(0f, 3f)
        kit.paper(c, sheet)
        kit.type.text(c, number, r.left + 18f, sheet.headerBaseline, 18f, Ink.WHITE, spacing = 0.05f)
        if (!open) kit.type.text(c, "CLOSED", r.right - 18f, sheet.headerBaseline, 16f, 0xCCFFFFFF.toInt(), Paint.Align.RIGHT)
        kit.fill.color = look.skyTop
        c.drawRoundRect(window, 5f, 5f, kit.fill)
        c.save()
        c.clipRect(window)
        if (planet != null) kit.sprites.draw(c, planet, window.centerX(), window.centerY())
        else padlock(c, kit)
        c.restore()
        val ink = if (open) Kit.INK else Kit.INK_SOFT
        var y = window.top + 17f
        // Sector names are two or three words; stack them so they stay large.
        for (word in words) {
            kit.type.text(c, word, textX, y, 21f, ink, maxWidth = textW)
            y += 21f
        }
        val foot = window.bottom - 4f
        kit.type.text(c, if (open) "BEST" else "COMMANDER", textX, foot - 17f, 14f, Kit.INK_SOFT)
        if (open) kit.type.number(c, best, textX, foot, 17f, Kit.INK, pad = 6)
        else kit.type.text(c, "???", textX, foot, 17f, Kit.INK_SOFT)
        if (open && foot - y > 40f) kit.type.text(c, def.boss.name, textX, y + 2f, 14f, Ink.RED, maxWidth = textW)
        if (focused) focusRing(c, kit, outline)
        c.restore()
    }

    private val words = def.name.split(' ').let { w -> if (w.size == 3) listOf(w[0] + " " + w[1], w[2]) else w }

    private fun padlock(c: Canvas, kit: Kit) {
        val x = window.centerX()
        val y = window.centerY() + 4f
        kit.line.color = 0xFF8D9AA0.toInt()
        kit.line.strokeWidth = 5f
        c.drawArc(x - 11f, y - 25f, x + 11f, y - 1f, 180f, 180f, false, kit.line)
        c.drawLine(x - 11f, y - 13f, x - 11f, y - 4f, kit.line)
        c.drawLine(x + 11f, y - 13f, x + 11f, y - 4f, kit.line)
        kit.fill.color = 0xFF8D9AA0.toInt()
        c.drawRoundRect(x - 17f, y - 6f, x + 17f, y + 18f, 4f, 4f, kit.fill)
        kit.fill.color = look.skyTop
        c.drawCircle(x, y + 5f, 4f, kit.fill)
    }

    override fun tap() = onTap()

    fun recycle() {
        planet?.bitmap?.recycle()
    }
}
