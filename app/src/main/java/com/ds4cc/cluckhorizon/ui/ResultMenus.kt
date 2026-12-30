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
import com.ds4cc.cluckhorizon.sim.GameSim
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private fun clock(seconds: Float) = "%d:%02d".format(seconds.toInt() / 60, seconds.toInt() % 60)

/** Shared receipt: rows appear one by one, then a rubber stamp lands. */
abstract class ReceiptMenu(host: Host, kit: Kit) : Menu(host, kit) {
    override val overlay = true

    // Thumbs are still busy when the flight ends; do not let them pick a button.
    override val settleTime = 0.55f

    protected class Row(val label: String, val value: String, val strong: Boolean = false)

    protected val rows = ArrayList<Row>()
    protected lateinit var sheet: Kit.Sheet
    private var rushed = host.store.settings.reducedMotion

    protected fun shown(i: Int) = if (rushed) 1f else ((t - 0.25f - i * 0.16f) / 0.2f).coerceIn(0f, 1f)

    override fun tapElsewhere() {
        rushed = true
    }

    protected fun drawReceipt(c: Canvas, title: String, stamp: String, stampColor: Int, seed: Int) {
        val r = sheet.r
        kit.paper(c, sheet)
        kit.type.text(c, title, r.left + 26f, sheet.headerBaseline, 22f, Ink.WHITE, spacing = 0.04f, maxWidth = r.width() - 52f)
        val top = r.top + sheet.header + 14f
        val bottom = r.bottom - 82f
        val step = min(38f, (bottom - top) / rows.size)
        for (i in rows.indices) {
            val a = shown(i)
            if (a <= 0f) continue
            val row = rows[i]
            val y = top + step * (i + 0.72f)
            val size = if (row.strong) 26f else 20f
            kit.type.text(c, row.label, r.left + 28f, y, if (row.strong) 22f else 19f, (if (row.strong) Kit.INK else Kit.INK_SOFT).withAlpha(a))
            kit.type.text(c, row.value, r.right - 28f, y, size, Kit.INK.withAlpha(a), Paint.Align.RIGHT, if (row.strong) Type.Face.DISPLAY else Type.Face.LABEL)
            if (i < rows.lastIndex) kit.rule(c, r.left + 26f, r.right - 26f, y + step * 0.27f)
        }
        kit.barcode(c, r.left + 28f, r.bottom - 46f, r.width() * 0.42f, 30f, seed)
        val press = shown(rows.size + 1)
        val stampSize = min(27f, 300f / stamp.length)
        val half = kit.type.width(stamp, stampSize, Type.Face.DISPLAY, 0.06f) / 2f + stampSize * 0.6f
        kit.stamp(c, stamp, r.right - 24f - half, r.bottom - 48f, stampSize, stampColor, -8f, press)
    }
}

class SectorClearMenu(host: Host, kit: Kit, sim: GameSim, newSectorBest: Boolean) : ReceiptMenu(host, kit) {
    private val next = Content.sectors[sim.sector + 1]
    private val joke = Content.sectors[sim.sector].joke.substringAfter(": ").replaceFirstChar(Char::uppercaseChar)
    private val title = "SECTOR ${sim.sector + 1} · ${sim.sectorDef.name}"
    private val seed = sim.score
    private val rightX: Float
    private val rightW: Float
    private val nextTop: Float

    init {
        val h = kit.buttonH
        val s = sim.sectorStats
        rows += Row("SECTOR SCORE", "%,d".format(s.score - sim.lifeBonus))
        rows += Row("LIVES BONUS", "+%,d".format(sim.lifeBonus))
        rows += Row("ACCURACY", "${s.accuracyPercent}%")
        rows += Row("FLIGHT TIME", clock(s.seconds))
        rows += Row("BIRDS RETURNED", s.downed.toString())
        rows += Row(if (newSectorBest) "NEW SECTOR BEST" else "SECTOR BEST", "%,d".format(host.store.sectorBest(sim.sector)))
        rows += Row("TOTAL", "%,d".format(sim.score), strong = true)

        val left = vp.safeLeft + 26f
        val right = vp.safeRight - 26f
        val w = min(520f, (right - left) * 0.52f)
        val gap = 34f
        rightW = min(440f, right - left - w - gap)
        val x0 = (left + right - w - gap - rightW) / 2f
        val top = max(vp.safeTop + 40f, vp.centreY - 205f)
        sheet = Kit.Sheet(RectF(x0, top, x0 + w, min(vp.safeBottom - 30f, vp.centreY + 205f)), 40f)
        rightX = x0 + w + gap
        val by = sheet.r.bottom - h * 1.15f
        nextTop = by - 104f
        widgets += Button(RectF(rightX, by, rightX + rightW, sheet.r.bottom), "NEXT SECTOR", Tone.PRIMARY, 28f) { host.nextSector() }
    }

    override fun paint(c: Canvas, backdrop: Backdrop) {
        kit.dim(c, 0.55f)
        drawReceipt(c, title, "DELIVERED", Ink.TEAL_DARK, seed)
        val top = sheet.r.top
        kit.type.text(c, "SECTOR", rightX, top + 42f, 44f, Ink.CREAM, face = Type.Face.DISPLAY, outline = Ink.NIGHT)
        kit.type.text(c, "CLEAR", rightX, top + 88f, 44f, Ink.TEAL_LIGHT, face = Type.Face.DISPLAY, outline = Ink.NIGHT)
        kit.type.text(c, "COURIER LOG", rightX, top + 124f, 15f, Ink.ORANGE, spacing = 0.12f)
        wrapped(c, joke, rightX, top + 148f, 21f, Ink.CREAM, rightW)
        kit.type.text(c, "UP NEXT", rightX, nextTop + 24f, 15f, Ink.ORANGE, spacing = 0.12f)
        kit.type.text(c, next.name, rightX, nextTop + 51f, 27f, Ink.WHITE, face = Type.Face.DISPLAY, maxWidth = rightW)
        kit.type.text(c, next.subtitle, rightX, nextTop + 76f, 18f, Ink.TEAL_LIGHT, maxWidth = rightW)
    }

    private fun wrapped(c: Canvas, s: String, x: Float, y0: Float, size: Float, color: Int, w: Float) {
        if (kit.type.width(s, size) <= w) {
            kit.type.text(c, s, x, y0, size, color)
            return
        }
        // Two lines, split after a sentence if there is one near the middle.
        val stop = s.indexOf(". ").takeIf { it > 0 && it < s.length - 6 }?.plus(1) ?: s.lastIndexOf(' ', s.length / 2 + 4)
        kit.type.text(c, s.substring(0, stop), x, y0, size, color, maxWidth = w)
        kit.type.text(c, s.substring(stop).trim(), x, y0 + size * 1.25f, size, color, maxWidth = w)
    }

    override fun back() = host.quitToTitle()
}

class GameOverMenu(host: Host, kit: Kit, sim: GameSim, private val newBest: Boolean) : ReceiptMenu(host, kit) {
    private val where = "SECTOR ${sim.sector + 1}"
    private val seed = sim.score + 3

    init {
        val h = kit.buttonH
        rows += Row("LAST SEEN", sim.encounterName.uppercase())
        rows += Row("FLIGHT TIME", clock(sim.totals.seconds))
        rows += Row("BIRDS RETURNED", sim.totals.downed.toString())
        rows += Row("BEST", "%,d".format(host.store.best))
        rows += Row("SCORE", "%,d".format(sim.score), strong = true)
        val w = min(600f, vp.safeRight - vp.safeLeft - 60f)
        val cx = (vp.safeLeft + vp.safeRight) / 2f
        val total = SHEET_H + 22f + h
        val top = (vp.safeTop + vp.safeBottom - total) / 2f
        sheet = Kit.Sheet(RectF(cx - w / 2f, top, cx + w / 2f, top + SHEET_H), 40f, 0xFF9C2A12.toInt())
        val y = top + SHEET_H + 22f
        widgets += Button(RectF(sheet.r.left, y, sheet.r.left + w * 0.62f - 8f, y + h), "RETRY THIS WAVE", Tone.DANGER, 25f) { host.retryFromCheckpoint() }
        widgets += Button(RectF(sheet.r.left + w * 0.62f + 8f, y, sheet.r.right, y + h), "TITLE", Tone.DARK, 22f) { host.quitToTitle() }
    }

    override fun paint(c: Canvas, backdrop: Backdrop) {
        kit.dim(c, 0.62f)
        drawReceipt(c, "DELIVERY FAILED · $where", "RETURN TO SENDER", Ink.RED, seed)
        if (newBest) {
            val s = 1f + sin(t * 5f) * 0.03f
            kit.type.text(c, "NEW BEST", sheet.r.right - 26f, sheet.headerBaseline, 21f * s, Ink.YELLOW, Paint.Align.RIGHT, Type.Face.DISPLAY)
        }
    }

    override fun back() = host.quitToTitle()

    private companion object {
        const val SHEET_H = 342f
    }
}

/** The end of the route. */
class VictoryMenu(host: Host, kit: Kit, sim: GameSim, private val newBest: Boolean, private val field: FieldRenderer) : ReceiptMenu(host, kit) {
    private val seed = sim.score
    private val textX: Float
    private val textW: Float
    private val ending = arrayOf(
        "The door opened. Someone signed.",
        "Inside the parcel: one egg timer,",
        "set to three minutes.",
        "Soup for everyone. Even the geese.",
    )

    init {
        val h = kit.buttonH
        val t = sim.totals
        rows += Row("SECTORS CLEARED", "${Content.sectors.size} OF ${Content.sectors.size}")
        rows += Row("BIRDS RETURNED", "%,d".format(t.downed))
        rows += Row("ACCURACY", "${t.accuracyPercent}%")
        rows += Row("SHIPS LOST", t.deaths.toString())
        rows += Row("FLIGHT TIME", clock(t.seconds))
        rows += Row(if (newBest) "FINAL SCORE · NEW BEST" else "FINAL SCORE", "%,d".format(sim.score), strong = true)
        val left = vp.safeLeft + 26f
        val right = vp.safeRight - 26f
        val w = min(520f, (right - left) * 0.52f)
        val gap = 34f
        textW = min(440f, right - left - w - gap)
        val x0 = (left + right - w - gap - textW) / 2f
        val top = max(vp.safeTop + 40f, vp.centreY - 205f)
        sheet = Kit.Sheet(RectF(x0 + textW + gap, top, x0 + textW + gap + w, min(vp.safeBottom - 30f, vp.centreY + 205f)), 40f, 0xFFA8670B.toInt())
        textX = x0
        widgets += Button(RectF(textX, sheet.r.bottom - h * 1.1f, textX + min(300f, textW), sheet.r.bottom), "BACK TO THE DEPOT", Tone.PRIMARY, 24f) { host.quitToTitle() }
    }

    override fun paint(c: Canvas, backdrop: Backdrop) {
        kit.dim(c, 0.3f)
        val top = sheet.r.top
        kit.type.text(c, "PARCEL", textX, top + 44f, 48f, Ink.CREAM, face = Type.Face.DISPLAY, outline = Ink.NIGHT)
        kit.type.text(c, "DELIVERED", textX, top + 94f, 48f, Ink.GOLD, face = Type.Face.DISPLAY, outline = Ink.NIGHT, maxWidth = textW)
        for (i in ending.indices) {
            val a = ((t - 0.6f - i * 0.7f) / 0.6f).coerceIn(0f, 1f)
            if (a > 0f) kit.type.text(c, ending[i], textX, top + 138f + i * 29f, 22f, Ink.CREAM.withAlpha(a), outline = Ink.NIGHT.withAlpha(a), maxWidth = textW)
        }
        drawReceipt(c, "PROOF OF DELIVERY", "SIGNED FOR", 0xFFA8670B.toInt(), seed)
        field.drawShip(c, (textX + min(300f, textW) + sheet.r.left) / 2f, sheet.r.bottom - 30f + sin(t * 2f) * 5f, sin(t * 2f + 1.5f) * 90f, t, size = 1.5f)
    }

    override fun back() = host.quitToTitle()
}
