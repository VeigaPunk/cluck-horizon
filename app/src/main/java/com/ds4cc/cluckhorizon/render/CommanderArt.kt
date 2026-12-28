package com.ds4cc.cluckhorizon.render

import android.graphics.Path
import android.graphics.RectF

/**
 * The eight sector commanders, about 200 x 170 units each and centred on (0, 0).
 * `flap` runs from -1 to 1 and drives wings, lamps or flames depending on the character.
 */
object CommanderArt {
    const val HALF_W = 108f
    const val HALF_H = 92f

    fun draw(p: Pen, index: Int, flap: Float) {
        p.outline = Ink.BROWN
        p.outlineW = 2.6f
        when (index) {
            0 -> motherGoose(p, flap)
            1 -> cargoGander(p, flap)
            2 -> roosterRegent(p, flap)
            3 -> honkEngine(p, flap)
            4 -> theBroiler(p, flap)
            5 -> skyMarshal(p, flap)
            6 -> convoyQueen(p, flap)
            else -> dispatcherPrime(p, flap)
        }
    }

    private fun motherGoose(p: Pen, f: Float) {
        p.fan(0f, 34f, 60f, 120f, 5, 40f, 17f, 0xFFFFE9A8.toInt(), 0xFFF08C2E.toInt())
        p.both {
            p.fan(26f, 4f, -34f - f * 14f, 46f - f * 8f, 6, 74f, 22f, 0xFFFF9A4A.toInt(), 0xFFC9480A.toInt(), taper = 0.42f)
            p.fan(24f, 6f, -26f - f * 14f, 40f - f * 8f, 5, 46f, 17f, 0xFFFFD08A.toInt(), 0xFFF08C2E.toInt(), taper = 0.35f)
        }
        // Plump body with a knitted shawl.
        p.oval(0f, 20f, 40f, 36f, 0xFFFFC57A.toInt(), 0xFFEB7F1E.toInt())
        p.oval(0f, 30f, 25f, 22f, 0xFFFFF3CF.toInt(), 0xFFFFD98A.toInt(), w = 1.8f)
        for (row in 0..2) p.stroke(0x66C96A12, 1.6f) {
            for (i in -2..2) { moveTo(i * 9f - 4f, 22f + row * 8f); quadTo(i * 9f, 27f + row * 8f, i * 9f + 4f, 22f + row * 8f) }
        }
        p.shape(0xFFD6336C.toInt(), 0xFF8E1B4A.toInt(), w = 2.2f) {
            moveTo(-36f, 4f); quadTo(0f, -18f, 36f, 4f); quadTo(26f, 18f, 13f, 14f); lineTo(0f, 27f); lineTo(-13f, 14f); quadTo(-26f, 18f, -36f, 4f); close()
        }
        p.stroke(0x99FFC9DE.toInt(), 1.6f) { moveTo(-28f, 5f); quadTo(0f, -10f, 28f, 5f); moveTo(-19f, 10f); quadTo(0f, 0f, 19f, 10f) }
        // Long neck.
        p.shape(0xFFFFF3BF.toInt(), 0xFFFFD36B.toInt()) {
            moveTo(-13f, 4f); cubicTo(-19f, -18f, -9f, -30f, -10f, -46f); lineTo(10f, -46f); cubicTo(9f, -30f, 19f, -18f, 13f, 4f); quadTo(0f, 11f, -13f, 4f); close()
        }
        p.stroke(Ink.GOLD, 6f) { moveTo(-13.5f, -9f); quadTo(0f, -2f, 13.5f, -9f) }
        p.stroke(0xFFFFF3BF.toInt(), 1.6f) { moveTo(-12.6f, -11f); quadTo(0f, -4f, 12.6f, -11f) }
        p.oval(0f, -1f, 5f, 5.5f, 0xFF63E6BE.toInt(), 0xFF0B7A5E.toInt(), w = 1.6f)
        // Head, bonnet and crown.
        p.oval(0f, -54f, 21f, 19f, 0xFFFFF7D6.toInt(), 0xFFFFDC7A.toInt())
        p.shape(0xFFE64980.toInt(), 0xFFA61E4D.toInt()) {
            moveTo(-23f, -52f); cubicTo(-27f, -84f, 27f, -84f, 23f, -52f); quadTo(17f, -67f, 0f, -67f); quadTo(-17f, -67f, -23f, -52f); close()
        }
        p.shape(0xFFFFE066.toInt(), 0xFFF59F00.toInt(), w = 2f) {
            moveTo(-12f, -73f); lineTo(-14f, -87f); lineTo(-6f, -80f); lineTo(0f, -90f); lineTo(6f, -80f); lineTo(14f, -87f); lineTo(12f, -73f); quadTo(0f, -77f, -12f, -73f); close()
        }
        p.eye(-8.5f, -56f, 5.2f, 0.4f, 0.8f)
        p.eye(8.5f, -56f, 5.2f, -0.4f, 0.8f)
        p.shape(0xFFFF9A4A.toInt(), 0xFFD9480F.toInt(), w = 2f) {
            moveTo(-10f, -49f); quadTo(0f, -54f, 10f, -49f); quadTo(7f, -38f, 0f, -31f); quadTo(-7f, -38f, -10f, -49f); close()
        }
        p.stroke(Ink.BROWN, 1.5f) { moveTo(-7f, -44f); quadTo(0f, -40f, 7f, -44f) }
    }

    private fun cargoGander(p: Pen, f: Float) {
        p.outline = 0xFF06302A.toInt()
        // Thrusters under the hull.
        for (x in floatArrayOf(-46f, 0f, 46f)) {
            p.glow(x, 46f, 22f + f * 3f, 0xFF63E6BE.toInt(), 0.8f, 0.1f)
            p.box(x - 11f, 26f, x + 11f, 42f, 4f, 0xFF41535C.toInt(), 0xFF1A252B.toInt())
        }
        // Lashed cargo.
        crateStack(p, -64f, -12f)
        crateStack(p, 64f, -12f)
        // Dome with the gander inside.
        p.shape(0x88D8FFF4.toInt(), 0x5538D9A9, w = 2.6f) { addArc(RectF(-40f, -76f, 40f, 24f), 180f, 180f); close() }
        p.shape(0xFFFDFEFE.toInt(), 0xFFC7D7DB.toInt()) {
            moveTo(-10f, -20f); cubicTo(-14f, -34f, -9f, -40f, -9f, -46f); lineTo(9f, -46f); cubicTo(9f, -40f, 14f, -34f, 10f, -20f); close()
        }
        p.oval(0f, -48f, 17f, 15f, Ink.WHITE, 0xFFD3E2E6.toInt())
        p.shape(0xFF2A4A6B.toInt(), 0xFF14273B.toInt(), w = 2f) {
            moveTo(-17f, -54f); cubicTo(-20f, -72f, 20f, -72f, 17f, -54f); quadTo(0f, -60f, -17f, -54f); close()
        }
        p.shape(0xFF14273B.toInt(), 0xFF0A1520.toInt(), w = 1.6f) { moveTo(-18f, -53f); quadTo(0f, -61f, 18f, -53f); quadTo(0f, -48f, -18f, -53f); close() }
        p.oval(0f, -61.5f, 3.6f, 3.6f, Ink.GOLD, w = 1.2f)
        p.eye(-6.4f, -46f, 4f, 0.4f, 0.7f)
        p.eye(6.4f, -46f, 4f, -0.4f, 0.7f)
        p.shape(0xFFFFB04D.toInt(), 0xFFE8590C.toInt(), w = 1.8f) { moveTo(-8f, -41f); quadTo(0f, -45f, 8f, -41f); quadTo(5f, -33f, 0f, -29f); quadTo(-5f, -33f, -8f, -41f); close() }
        p.stroke(0x99FFFFFF.toInt(), 3f) { addArc(RectF(-33f, -69f, 33f, 11f), 200f, 42f) }
        // Saucer hull.
        p.oval(0f, 16f, 94f, 25f, 0xFF1E8F72.toInt(), 0xFF063B30.toInt())
        p.oval(0f, 6f, 98f, 23f, 0xFFB2F2DC.toInt(), 0xFF20A880.toInt())
        p.oval(0f, 0f, 66f, 13f, 0xFF6FE3C1.toInt(), 0xFF178A69.toInt(), w = 1.8f)
        p.stroke(0x88FFFFFF.toInt(), 2.2f) { addArc(RectF(-92f, -13f, 92f, 25f), 195f, 60f) }
        for (i in -4..4) {
            val on = (i % 2 == 0) == (f > 0f)
            val y = 23f - i * i * 0.75f
            if (on) p.glow(i * 20f, y, 11f, Ink.YELLOW, 0.8f)
            p.oval(i * 20f, y, 4.6f, 3.8f, if (on) 0xFFFFF3BF.toInt() else 0xFF0B5D49.toInt(), w = 1.3f)
        }
        p.box(-17f, 26f, 17f, 37f, 2f, Ink.CREAM, Ink.PAPER, w = 1.6f)
        p.stroke(0xFF06302A.toInt(), 1.7f) { for (i in 0..8) { moveTo(-12f + i * 3f, 29f); lineTo(-12f + i * 3f, if (i % 3 == 0) 34.4f else 33f) } }
    }

    private fun crateStack(p: Pen, x: Float, y: Float) = p.at(x, y) {
        p.box(-18f, -14f, 18f, 12f, 2f, 0xFFE0AC69.toInt(), 0xFF9C6428.toInt(), edge = Ink.BROWN)
        p.box(-12f, -34f, 12f, -14f, 2f, 0xFFFFC069.toInt(), 0xFFC4600F.toInt(), edge = Ink.BROWN)
        p.stroke(0xFFFFF0CF.toInt(), 2.6f) { moveTo(-18f, -2f); lineTo(18f, -2f); moveTo(0f, -34f); lineTo(0f, 12f) }
    }

    private fun roosterRegent(p: Pen, f: Float) {
        // Tail plumes rise behind like a throne.
        p.fan(0f, 14f, -160f, -20f, 9, 88f + f * 4f, 23f, 0xFFFF8A3D.toInt(), 0xFFB93F06.toInt())
        p.fan(0f, 14f, -148f, -32f, 6, 70f + f * 4f, 19f, 0xFF38D9A9.toInt(), 0xFF087F5B.toInt())
        p.fan(0f, 14f, -138f, -42f, 5, 54f, 17f, 0xFFFFE066.toInt(), 0xFFF08C00.toInt())
        p.both {
            p.fan(30f, 6f, 4f - f * 18f, 66f - f * 10f, 5, 58f, 21f, 0xFFFFD43B.toInt(), 0xFFE67700.toInt(), taper = 0.35f)
        }
        // Chest and cape.
        p.oval(0f, 26f, 40f, 38f, 0xFFFFF0A3.toInt(), 0xFFF2A60D.toInt())
        for (row in 0..2) p.stroke(0x77C2660A, 2f) {
            for (i in -2..2) { moveTo(i * 11f - 5f, 30f + row * 9f); quadTo(i * 11f, 37f + row * 9f, i * 11f + 5f, 30f + row * 9f) }
        }
        p.both {
            p.shape(0xFF9C36B5.toInt(), 0xFF5F1A73.toInt()) {
                moveTo(2f, 6f); cubicTo(18f, -4f, 40f, -4f, 50f, 10f); cubicTo(48f, 24f, 40f, 34f, 34f, 38f); cubicTo(30f, 24f, 18f, 16f, 2f, 16f); close()
            }
            p.stroke(Ink.CREAM, 5.4f) { moveTo(3f, 15.6f); cubicTo(18f, 16f, 30f, 24f, 34f, 37f) }
        }
        p.stroke(Ink.GOLD, 5f) { moveTo(-20f, 13f); quadTo(0f, 30f, 20f, 13f) }
        p.shape(starPath(6, 10f, 5f).apply { offset(0f, 26f) }, 0xFFFFF3BF.toInt(), Ink.GOLD, w = 1.8f)
        // Head.
        p.oval(0f, -20f, 24f, 23f, 0xFFFFF3BF.toInt(), 0xFFFFC43D.toInt())
        p.shape(0xFFF03E3E.toInt(), 0xFFA51111.toInt()) {
            moveTo(-15f, -36f)
            cubicTo(-28f, -48f, -20f, -60f, -12f, -53f)
            cubicTo(-14f, -72f, 0f, -76f, 1f, -58f)
            cubicTo(6f, -76f, 22f, -68f, 14f, -53f)
            cubicTo(24f, -56f, 28f, -44f, 15f, -36f)
            quadTo(0f, -44f, -15f, -36f)
            close()
        }
        p.stroke(0x66FFFFFF, 2f) { moveTo(-15f, -49f); quadTo(-18f, -45f, -15f, -41f); moveTo(-6f, -61f); quadTo(-8f, -54f, -6f, -48f) }
        p.both { p.oval(5.4f, 7f, 5.6f, 10f, 0xFFF03E3E.toInt(), 0xFFA51111.toInt(), w = 2f) }
        p.shape(0xFFFFA94D.toInt(), 0xFFD9480F.toInt(), w = 2.2f) {
            moveTo(-12f, -14f); quadTo(0f, -23f, 12f, -14f); quadTo(8f, -2f, 0f, 7f); quadTo(-8f, -2f, -12f, -14f); close()
        }
        p.stroke(Ink.BROWN, 1.7f) { moveTo(-9f, -9f); quadTo(0f, -5f, 9f, -9f) }
        p.eye(-10.5f, -23f, 6f, 0.4f, 1.25f)
        p.eye(10.5f, -23f, 6f, -0.4f, 1.25f)
    }

    private fun honkEngine(p: Pen, f: Float) {
        p.outline = 0xFF20140C.toInt()
        // Steel wing plates on pistons.
        p.both {
            p.stroke(0xFF20140C.toInt(), 9f) { moveTo(34f, 4f); lineTo(64f, -4f - f * 8f) }
            p.stroke(0xFFC9D3DA.toInt(), 5f) { moveTo(34f, 4f); lineTo(64f, -4f - f * 8f) }
            p.fan(50f, -2f - f * 6f, -30f - f * 10f, 52f - f * 10f, 5, 52f, 19f, 0xFFB9C6CF.toInt(), 0xFF51606B.toInt(), taper = 0.3f)
            p.oval(52f, -1f - f * 6f, 10f, 10f, 0xFFFFD98A.toInt(), 0xFFB8730F.toInt())
            p.dot(52f, -1f - f * 6f, 3.4f, 0xFF20140C.toInt())
        }
        // Smokestacks.
        p.glow(-20f, -78f - f * 3f, 14f, 0xFFE9ECEF.toInt(), 0.65f)
        p.glow(20f, -78f + f * 3f, 14f, 0xFFE9ECEF.toInt(), 0.65f)
        for (x in floatArrayOf(-20f, 20f)) {
            p.box(x - 7f, -70f, x + 7f, -36f, 2f, 0xFF55636D.toInt(), 0xFF252E34.toInt())
            p.box(x - 10f, -76f, x + 10f, -66f, 3f, 0xFFFFC45C.toInt(), 0xFFA85F0B.toInt())
        }
        p.shape(0xFFF03E3E.toInt(), 0xFFA51111.toInt(), w = 2.2f) {
            moveTo(-13f, -44f); lineTo(-10f, -64f); lineTo(-4f, -53f); lineTo(0f, -70f); lineTo(4f, -53f); lineTo(10f, -64f); lineTo(13f, -44f); close()
        }
        // Boiler face.
        p.oval(0f, 0f, 52f, 50f, 0xFFFFB55C.toInt(), 0xFFB9530B.toInt(), w = 3f)
        p.oval(0f, 0f, 43f, 41f, 0xFF5B6A75.toInt(), 0xFF232C33.toInt())
        for (i in 0 until 12) {
            val a = Math.PI * 2 * i / 12
            p.oval((Math.cos(a) * 47.6).toFloat(), (Math.sin(a) * 45.6).toFloat(), 2.5f, 2.5f, 0xFFFFE7B3.toInt(), 0xFF9C5A08.toInt(), w = 1f)
        }
        // Headlamp eyes.
        for (x in floatArrayOf(-17f, 17f)) {
            p.glow(x, -11f, 25f, Ink.YELLOW, 0.75f, 0.3f)
            p.oval(x, -11f, 13f, 13f, 0xFFE0E7EB.toInt(), 0xFF6A7882.toInt())
            p.oval(x, -11f, 9.4f, 9.4f, 0xFFFFFDE8.toInt(), 0xFFFFD43B.toInt(), w = 1.6f)
            p.oval(x * 0.86f, -9f, 3.4f, 4.4f, 0xFF20140C.toInt(), w = 0f)
        }
        p.stroke(0xFF20140C.toInt(), 6f) { moveTo(-31f, -28f); lineTo(-9f, -20f); moveTo(31f, -28f); lineTo(9f, -20f) }
        // The honk itself: a brass horn beak.
        p.shape(0xFFFFE7A3.toInt(), 0xFFB8730F.toInt()) {
            moveTo(-7f, 3f); lineTo(7f, 3f); cubicTo(9f, 14f, 16f, 20f, 25f, 27f); lineTo(-25f, 27f); cubicTo(-16f, 20f, -9f, 14f, -7f, 3f); close()
        }
        p.oval(0f, 28f, 26f, 8.5f + f, 0xFF7A3E05.toInt(), 0xFF2A1503.toInt())
        p.stroke(0xAAFFFFFF.toInt(), 2f) { moveTo(-3.6f, 6f); cubicTo(-5f, 13f, -9f, 18f, -14f, 23f) }
        // Cow-catcher.
        p.shape(0xFF7B8994.toInt(), 0xFF323D45.toInt()) { moveTo(-37f, 44f); lineTo(37f, 44f); lineTo(20f, 68f); lineTo(-20f, 68f); close() }
        p.stroke(0xFF20140C.toInt(), 2.4f) { for (i in -2..2) { moveTo(i * 13f, 45f); lineTo(i * 7.4f, 67f) } }
        p.box(-41f, 38f, 41f, 47f, 3f, 0xFFF25C54.toInt(), 0xFFA61E1E.toInt())
    }

    private fun theBroiler(p: Pen, f: Float) {
        p.outline = 0xFF3B0A02.toInt()
        p.glow(0f, 0f, 94f, 0xFFFF5A1F.toInt(), 0.45f, 0.35f)
        flames(p, 92f, 54f, 13, f * 7f, 0xFFFF6B1A.toInt(), 0xFFC92A0A.toInt())
        flames(p, 74f, 50f, 11, -f * 9f, 0xFFFFB02E.toInt(), 0xFFFF6B1A.toInt())
        flames(p, 60f, 46f, 9, f * 8f, 0xFFFFF0A3.toInt(), 0xFFFFC22E.toInt(), w = 0f)
        // Stubby iron wings.
        p.both {
            p.fan(38f, 8f, -12f - f * 16f, 52f - f * 10f, 4, 48f, 19f, 0xFF6B5550.toInt(), 0xFF2B1B18.toInt(), taper = 0.3f)
        }
        // Cast-iron oven body.
        p.oval(0f, 6f, 47f, 45f, 0xFF6A5A58.toInt(), 0xFF211817.toInt(), w = 3f)
        p.stroke(0x55FFFFFF, 3f) { addArc(RectF(-40f, -32f, 40f, 44f), 200f, 50f) }
        // Glowing grill for a mouth.
        p.glow(0f, 25f, 38f, 0xFFFF7A1F.toInt(), 0.7f)
        p.shape(0xFFFFF0A3.toInt(), 0xFFFF5A1F.toInt()) { moveTo(-30f, 15f); quadTo(0f, 24f, 30f, 15f); quadTo(25f, 42f, 0f, 43f); quadTo(-25f, 42f, -30f, 15f); close() }
        p.stroke(0xFF2B1B18.toInt(), 4f) { for (i in -2..2) { moveTo(i * 10.5f, 16f); lineTo(i * 9.4f, 42f) } }
        // Ember eyes.
        for (s in intArrayOf(-1, 1)) {
            p.glow(s * 17f, -6f, 19f, 0xFFFFC22E.toInt(), 0.9f)
            p.shape(0xFFFFFBE0.toInt(), 0xFFFF8A1F.toInt()) { moveTo(s * 30f, -17f); quadTo(s * 27f, 4f, s * 13f, 3f); quadTo(s * 6f, 1f, s * 6f, -5f); close() }
            p.dot(s * 16.5f, -3.4f, 3.4f, 0xFF3B0A02.toInt())
        }
        p.shape(0xFFFFB55C.toInt(), 0xFFD9480F.toInt(), w = 2.2f) { moveTo(-9f, 4f); quadTo(0f, -3f, 9f, 4f); quadTo(6f, 14f, 0f, 21f); quadTo(-6f, 14f, -9f, 4f); close() }
        // Dial, set to "well done".
        p.oval(0f, -24f, 9f, 9f, Ink.CREAM, Ink.PAPER_SHADE, w = 2f)
        p.stroke(Ink.RED, 2.4f) { moveTo(0f, -24f); lineTo(4.6f, -28.4f) }
    }

    private fun flames(p: Pen, radius: Float, base: Float, count: Int, sway: Float, top: Int, bottom: Int, w: Float = 2.4f) {
        p.shape(top, bottom, w = w) {
            val rect = 150f / count
            for (i in 0..count) {
                val a0 = Math.toRadians((-15f - rect * 0.5f + (210f / count) * i).toDouble())
                val a1 = Math.toRadians((-15f + (210f / count) * i + sway).toDouble())
                val r = radius * if (i % 2 == 0) 1f else 0.82f
                val bx = (Math.cos(a0) * base).toFloat()
                val by = 4f - (Math.sin(a0) * base).toFloat()
                if (i == 0) moveTo(bx, by) else lineTo(bx, by)
                val tx = (Math.cos(a1) * r).toFloat()
                val ty = 4f - (Math.sin(a1) * r).toFloat()
                quadTo((bx + tx) / 2 - (ty - by) * 0.16f, (by + ty) / 2 + (tx - bx) * 0.16f, tx, ty)
                val a2 = Math.toRadians((-15f + rect * 0.5f + (210f / count) * i).toDouble())
                val cx = (Math.cos(a2) * base).toFloat()
                val cy = 4f - (Math.sin(a2) * base).toFloat()
                quadTo((cx + tx) / 2 - (ty - cy) * 0.1f, (cy + ty) / 2 + (tx - cx) * 0.1f, cx, cy)
            }
            close()
        }
    }

    private fun skyMarshal(p: Pen, f: Float) {
        p.outline = 0xFF0B1B33.toInt()
        p.glow(0f, 48f, 44f, 0xFF4DABF7.toInt(), 0.6f, 0.1f)
        // Swept patrol wings.
        p.both {
            p.shape(0xFF74C0FC.toInt(), 0xFF1C5FA8.toInt()) {
                moveTo(28f, 2f); cubicTo(56f, -14f, 84f, -20f, 104f, -34f - f * 5f); cubicTo(100f, -8f, 90f, 12f, 72f, 24f); lineTo(64f, 17f); lineTo(56f, 30f); lineTo(46f, 22f); lineTo(28f, 34f); close()
            }
            p.shape(Ink.CREAM, 0xFFD9C79A.toInt(), w = 1.8f) { moveTo(70f, -9f); lineTo(84f, -15f); lineTo(76f, 7f); lineTo(62f, 11f); close() }
        }
        // Saucer body.
        p.oval(0f, 24f, 60f, 25f, 0xFF2F76BF.toInt(), 0xFF0E2F57.toInt())
        p.oval(0f, 15f, 64f, 22f, 0xFFA5D8FF.toInt(), 0xFF2B7BC7.toInt())
        p.stroke(0x99FFFFFF.toInt(), 2.4f) { addArc(RectF(-58f, -3f, 58f, 33f), 200f, 50f) }
        // Sirens.
        val left = f > 0f
        for (s in intArrayOf(-1, 1)) {
            val lit = (s < 0) == left
            val hue = if (s < 0) 0xFFFF4D4D.toInt() else 0xFF4DD4FF.toInt()
            if (lit) p.glow(s * 45f, 1f, 26f, hue, 0.95f, 0.15f)
            p.shape(if (lit) lighten(hue, 0.6f) else hue, darken(hue, if (lit) 0f else 0.5f), w = 2f) { addArc(RectF(s * 45f - 9f, -9f, s * 45f + 9f, 13f), 180f, 180f); close() }
            p.box(s * 45f - 11f, 1f, s * 45f + 11f, 6f, 1.5f, 0xFFE0E7EB.toInt(), 0xFF6A7882.toInt(), w = 1.6f)
        }
        // Hawk head.
        p.shape(0xFFFFF8E7.toInt(), 0xFFE8C98B.toInt()) {
            moveTo(-25f, 10f); cubicTo(-33f, -14f, -26f, -42f, 0f, -42f); cubicTo(26f, -42f, 33f, -14f, 25f, 10f); lineTo(16f, 5f); lineTo(9f, 15f); lineTo(0f, 8f); lineTo(-9f, 15f); lineTo(-16f, 5f); close()
        }
        p.both { p.shape(0xFF8A5A2B.toInt(), 0xFF5A3512.toInt(), w = 1.8f) { moveTo(6f, -20f); quadTo(20f, -30f, 27f, -20f); quadTo(27f, -8f, 20f, 0f); quadTo(19f, -14f, 6f, -20f); close() } }
        p.eye(-11f, -14f, 6.4f, 0.4f, 1.3f, white = 0xFFFFE066.toInt())
        p.eye(11f, -14f, 6.4f, -0.4f, 1.3f, white = 0xFFFFE066.toInt())
        p.shape(0xFFFFC45C.toInt(), 0xFFD9680F.toInt(), w = 2.2f) { moveTo(-8f, -9f); quadTo(0f, -16f, 8f, -9f); cubicTo(8f, 0f, 4f, 6f, 0f, 14f); cubicTo(-3f, 6f, -8f, 0f, -8f, -9f); close() }
        // Marshal's hat.
        p.shape(0xFFB5763A.toInt(), 0xFF6B3E14.toInt()) {
            moveTo(-22f, -36f); cubicTo(-22f, -56f, -20f, -70f, -10f, -70f); quadTo(0f, -62f, 10f, -70f); cubicTo(20f, -70f, 22f, -56f, 22f, -36f); close()
        }
        p.box(-22.5f, -44f, 22.5f, -37f, 1f, 0xFF2A4A6B.toInt(), 0xFF14273B.toInt(), w = 1.6f)
        p.shape(0xFFC98945.toInt(), 0xFF7A4718.toInt()) { moveTo(-50f, -42f); quadTo(-36f, -30f, 0f, -34f); quadTo(36f, -30f, 50f, -42f); cubicTo(44f, -22f, 20f, -24f, 0f, -26f); cubicTo(-20f, -24f, -44f, -22f, -50f, -42f); close() }
        // Badge.
        p.shape(starPath(5, 14f, 6.4f).apply { offset(0f, 30f) }, 0xFFFFF3BF.toInt(), 0xFFF08C00.toInt(), w = 2f)
        p.dot(0f, 30.6f, 2.8f, 0xFF7A4718.toInt())
    }

    private fun convoyQueen(p: Pen, f: Float) {
        p.outline = 0xFF33103D.toInt()
        // Escort pods on struts.
        p.both {
            p.stroke(0xFF33103D.toInt(), 10f) { moveTo(36f, 20f); lineTo(76f, 26f + f * 4f) }
            p.stroke(0xFFE9C46A.toInt(), 5.4f) { moveTo(36f, 20f); lineTo(76f, 26f + f * 4f) }
            p.glow(80f, 56f + f * 4f, 16f, 0xFFFFC22E.toInt(), 0.8f)
            p.at(80f, 24f + f * 4f) {
                eggHull(p, 19f, 27f, 0xFFFFE3F6.toInt(), 0xFFC25AD6.toInt())
                p.oval(0f, -3f, 8f, 8f, 0xFFB3FFF0.toInt(), 0xFF1098AD.toInt(), w = 2f)
                p.dot(-2.4f, -5.4f, 2f, Ink.WHITE)
                p.stroke(Ink.GOLD, 3f) { moveTo(-17.6f, 10f); quadTo(0f, 17f, 17.6f, 10f) }
            }
        }
        p.glow(0f, 70f, 22f + f * 3f, 0xFFFFC22E.toInt(), 0.85f, 0.1f)
        p.box(-17f, 58f, 17f, 73f, 4f, 0xFF6A4C78.toInt(), 0xFF2C1636.toInt())
        // The egg ship.
        eggHull(p, 52f, 70f, 0xFFFFE0F5.toInt(), 0xFFA32FC0.toInt())
        p.stroke(0x99FFFFFF.toInt(), 4f) { moveTo(-37f, 6f); cubicTo(-38f, -18f, -28f, -38f, -16f, -47f) }
        // Lace collar.
        p.shape(Ink.WHITE, 0xFFF3C4E8.toInt(), w = 2f) {
            moveTo(-49f, 14f)
            for (i in 0 until 8) { val x = -49f + i * 12.25f; quadTo(x + 6.1f, 36f - kotlin.math.abs(i - 3.5f) * 1.6f, x + 12.25f, 16f) }
            quadTo(0f, 30f, -49f, 14f); close()
        }
        for (i in -2..2) p.oval(i * 15f, 43f - i * i * 1.7f, 5f, 5f, 0xFFFFF3BF.toInt(), 0xFFFFB02E.toInt(), w = 1.7f)
        // Regal face.
        p.oval(0f, -14f, 31f, 27f, 0xFFFFF3E0.toInt(), 0xFFFFCF9E.toInt())
        p.both {
            p.oval(18f, -5f, 5f, 3f, 0x88FF6B9D.toInt(), w = 0f)
            p.stroke(0xFF33103D.toInt(), 2.4f) { moveTo(20f, -24f); lineTo(25f, -29f); moveTo(21.6f, -20f); lineTo(27.6f, -23f) }
        }
        p.eye(-12f, -18f, 7f, 0.4f, 0f)
        p.eye(12f, -18f, 7f, -0.4f, 0f)
        p.both { p.shape(0xFFE599F7.toInt(), 0xFFAE3EC9.toInt(), w = 1.8f) { moveTo(4.4f, -17.6f); quadTo(12f, -31f, 20f, -20f); quadTo(12f, -21f, 4.4f, -17.6f); close() } }
        p.shape(0xFFFFB04D.toInt(), 0xFFE8590C.toInt(), w = 2f) { moveTo(-9f, -9f); quadTo(0f, -15f, 9f, -9f); quadTo(6f, 1f, 0f, 7f); quadTo(-6f, 1f, -9f, -9f); close() }
        // Crown.
        p.shape(0xFFFFF0A3.toInt(), 0xFFF08C00.toInt()) {
            moveTo(-31f, -46f); lineTo(-37f, -76f); lineTo(-19f, -61f); lineTo(0f, -88f); lineTo(19f, -61f); lineTo(37f, -76f); lineTo(31f, -46f); quadTo(0f, -57f, -31f, -46f); close()
        }
        p.oval(0f, -65f, 5f, 6f, 0xFF63E6BE.toInt(), 0xFF087F5B.toInt(), w = 1.7f)
        p.oval(-21f, -57f, 3.4f, 4f, 0xFFFF8787.toInt(), Ink.RED, w = 1.5f)
        p.oval(21f, -57f, 3.4f, 4f, 0xFFFF8787.toInt(), Ink.RED, w = 1.5f)
    }

    private fun eggHull(p: Pen, rx: Float, ry: Float, top: Int, bottom: Int) {
        p.shape(top, bottom, w = 2.8f) {
            moveTo(0f, -ry)
            cubicTo(rx * 0.62f, -ry, rx, -ry * 0.25f, rx, ry * 0.2f)
            cubicTo(rx, ry * 0.72f, rx * 0.55f, ry, 0f, ry)
            cubicTo(-rx * 0.55f, ry, -rx, ry * 0.72f, -rx, ry * 0.2f)
            cubicTo(-rx, -ry * 0.25f, -rx * 0.62f, -ry, 0f, -ry)
            close()
        }
    }

    private fun dispatcherPrime(p: Pen, f: Float) {
        p.outline = 0xFF10231F.toInt()
        p.glow(0f, 0f, 94f, Ink.TEAL, 0.45f, 0.3f)
        // Postmark halo: perforated ring with cancellation waves.
        p.stroke(0xFF10231F.toInt(), 13f) { addCircle(0f, -8f, 72f, Path.Direction.CW) }
        p.stroke(0xFFFFE9A8.toInt(), 8f) { addCircle(0f, -8f, 72f, Path.Direction.CW) }
        for (i in 0 until 24) {
            val a = Math.toRadians(i * 15.0 + f * 5.0)
            p.dot((Math.cos(a) * 72).toFloat(), (Math.sin(a) * 72).toFloat() - 8f, 2.7f, 0xFFB8730F.toInt())
        }
        // Blade wings.
        p.both {
            p.fan(24f, 8f, -52f - f * 10f, 40f - f * 8f, 6, 84f, 24f, 0xFFFFE066.toInt(), 0xFFB8730F.toInt(), taper = 0.36f)
            p.fan(24f, 8f, -40f - f * 10f, 32f - f * 8f, 5, 54f, 18f, 0xFF7BF0CF.toInt(), 0xFF087F5B.toInt(), taper = 0.3f)
        }
        // Breastplate with an address window.
        p.shape(0xFFFFE79A.toInt(), 0xFFA8670B.toInt(), w = 3f) {
            moveTo(-38f, -2f); lineTo(38f, -2f); lineTo(31f, 44f); lineTo(0f, 72f); lineTo(-31f, 44f); close()
        }
        p.stroke(0x99FFFFFF.toInt(), 2.4f) { moveTo(-33f, 3f); lineTo(33f, 3f) }
        p.glow(0f, 30f, 30f, Ink.TEAL, 0.8f)
        p.shape(0xFFE8FFF8.toInt(), Ink.TEAL, w = 2.2f) { moveTo(0f, 14f); lineTo(14f, 28f); lineTo(0f, 50f); lineTo(-14f, 28f); close() }
        p.shape(0xFF087F5B.toInt(), Ink.TEAL_INK, w = 0f) { moveTo(-5f, 27f); lineTo(0f, 21f); lineTo(5f, 27f); lineTo(2f, 27f); lineTo(2f, 38f); lineTo(-2f, 38f); lineTo(-2f, 27f); close() }
        // Angular eagle mask.
        p.shape(0xFFFFFBEA.toInt(), 0xFFE0B252.toInt(), w = 3f) {
            moveTo(-31f, -8f); lineTo(-38f, -52f); lineTo(-20f, -42f); lineTo(0f, -66f); lineTo(20f, -42f); lineTo(38f, -52f); lineTo(31f, -8f); lineTo(13f, 6f); lineTo(0f, 0f); lineTo(-13f, 6f); close()
        }
        p.shape(0xFF38D9A9.toInt(), 0xFF087F5B.toInt(), w = 2f) { moveTo(0f, -66f); lineTo(9f, -44f); lineTo(0f, -26f); lineTo(-9f, -44f); close() }
        for (s in intArrayOf(-1, 1)) {
            p.glow(s * 17f, -21f, 17f, Ink.TEAL_LIGHT, 0.95f)
            p.shape(0xFFF1FFFB.toInt(), Ink.TEAL, w = 2.2f) { moveTo(s * 30f, -32f); lineTo(s * 27f, -16f); lineTo(s * 7f, -13f); close() }
        }
        p.shape(0xFFFFB04D.toInt(), 0xFFC2410C.toInt(), w = 2.4f) { moveTo(-10f, -14f); lineTo(0f, -20f); lineTo(10f, -14f); lineTo(5f, 3f); lineTo(0f, 15f); lineTo(-5f, 3f); close() }
        // Headset: someone has to answer the complaints.
        p.box(32f, -32f, 44f, -12f, 5f, 0xFF41535C.toInt(), 0xFF161F24.toInt(), w = 2.2f)
        p.box(-44f, -32f, -32f, -12f, 5f, 0xFF41535C.toInt(), 0xFF161F24.toInt(), w = 2.2f)
        p.stroke(0xFF161F24.toInt(), 3.4f) { moveTo(38f, -12f); quadTo(36f, 8f, 18f, 10f) }
        p.oval(17f, 10f, 5f, 3.6f, 0xFFF25C54.toInt(), 0xFFA61E1E.toInt(), w = 1.6f)
    }
}
