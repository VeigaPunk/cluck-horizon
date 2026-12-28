package com.ds4cc.cluckhorizon.render

import com.ds4cc.cluckhorizon.sim.Content

/** Procedural art for the courier, the flock and small objects. Everything is centred on (0, 0). */
object FlockArt {

    /** [bank] runs from -1 (rolling left) to 1 (rolling right). */
    fun courier(p: Pen, bank: Float) {
        p.outline = Ink.TEAL_INK
        p.outlineW = 1.8f
        val lean = bank * 3f
        for (side in intArrayOf(-1, 1)) {
            // The wing on the inside of the turn foreshortens.
            val span = 1f - 0.42f * maxOf(0f, bank * side) + 0.06f * maxOf(0f, -bank * side)
            val drop = bank * side * 3f
            p.at(lean * 0.4f, 0f, 0f, side * span, 1f) {
                p.shape(0xFF19B388.toInt(), 0xFF087358.toInt()) {
                    moveTo(8f, -6f)
                    cubicTo(15f, -3f, 24f, 7f, 27f, 17f + drop)
                    lineTo(22f, 16f + drop)
                    lineTo(20f, 20f + drop * 0.7f)
                    lineTo(8f, 14f)
                    close()
                }
                p.shape(Ink.YELLOW, Ink.ORANGE, w = 1.3f) {
                    moveTo(22.4f, 8f + drop * 0.8f)
                    lineTo(27f, 17f + drop)
                    lineTo(22f, 16f + drop)
                    lineTo(19.4f, 6f + drop * 0.6f)
                    close()
                }
                p.stroke(0x5504241C, 1.2f) { moveTo(12f, 0f); lineTo(16f, 14f) }
                // Engine pod.
                p.box(6.5f, 9f, 13.5f, 22f, 2.6f, 0xFF3BDCAB.toInt(), 0xFF0A6B52.toInt())
                p.box(7.6f, 19.5f, 12.4f, 23.5f, 1.2f, 0xFF35404A.toInt(), 0xFF12181D.toInt(), w = 1.2f)
            }
        }
        // The parcel, strapped where a sensible craft would keep fuel.
        p.box(-7.5f + lean * 0.5f, 5f, 7.5f + lean * 0.5f, 19f, 1.6f, 0xFFE9B872.toInt(), 0xFFB97B35.toInt(), edge = Ink.BROWN, w = 1.5f)
        p.stroke(0xFFFFF0CF.toInt(), 2f) { moveTo(lean * 0.5f, 5.8f); lineTo(lean * 0.5f, 18.2f) }
        p.stroke(0xFFFFF0CF.toInt(), 1.6f) { moveTo(-6.6f + lean * 0.5f, 11.5f); lineTo(6.6f + lean * 0.5f, 11.5f) }
        // Hull.
        p.shape(0xFF5BEBC0.toInt(), 0xFF12A67D.toInt()) {
            moveTo(0f + lean, -27f)
            cubicTo(6f + lean, -20f, 10f + lean * 0.5f, -8f, 10f, 4f)
            lineTo(6f, 9f)
            lineTo(-6f, 9f)
            lineTo(-10f, 4f)
            cubicTo(-10f + lean * 0.5f, -8f, -6f + lean, -20f, 0f + lean, -27f)
            close()
        }
        p.stroke(0x99FFFFFF.toInt(), 1.5f) { moveTo(-6.6f + lean * 0.6f, -6f); cubicTo(-6f + lean, -13f, -3.5f + lean, -19f, -1.5f + lean, -22f) }
        // Orange nose stripe and cockpit.
        p.shape(Ink.YELLOW, Ink.ORANGE, w = 1.1f) {
            moveTo(0f + lean, -27f); cubicTo(2f + lean, -24.6f, 3.6f + lean, -21.8f, 4.6f + lean, -19f)
            lineTo(-4.6f + lean, -19f); cubicTo(-3.6f + lean, -21.8f, -2f + lean, -24.6f, 0f + lean, -27f); close()
        }
        p.shape(0xFFE8FFF8.toInt(), 0xFF45B7C9.toInt(), w = 1.4f) {
            moveTo(0f + lean * 1.1f, -16f)
            cubicTo(4.8f + lean, -12f, 5.6f + lean * 0.8f, -5f, 4.4f + lean * 0.6f, 0f)
            lineTo(-4.4f + lean * 0.6f, 0f)
            cubicTo(-5.6f + lean * 0.8f, -5f, -4.8f + lean, -12f, 0f + lean * 1.1f, -16f)
            close()
        }
        p.stroke(0xCCFFFFFF.toInt(), 1.3f) { moveTo(-2f + lean, -11f); lineTo(-2.7f + lean, -4f) }
    }

    /** [flap] runs from -1 (wings down) to 1 (wings up). */
    fun bird(p: Pen, type: Int, flap: Float) {
        p.outline = Ink.BROWN
        p.outlineW = 1.7f
        when (type) {
            Content.FLOCKBIRD -> flockbird(p, flap)
            Content.GLIDER -> glider(p, flap)
            else -> bruiser(p, flap)
        }
    }

    private fun flockbird(p: Pen, flap: Float) {
        // Tail fan behind a swooping bird that looks straight at you.
        p.fan(0f, -8f, -128f, -52f, 4, 14f, 7f, 0xFFFF8A3D.toInt(), 0xFFC9480A.toInt(), w = 1.4f)
        p.both {
            p.fan(6f, -4f, -10f - flap * 26f, 34f - flap * 16f, 4, 21f, 9f, 0xFFFF9A4A.toInt(), 0xFFDB520B.toInt(), taper = 0.38f, w = 1.4f)
        }
        p.oval(0f, -1f, 11.5f, 13f, 0xFFFFBE6B.toInt(), 0xFFEE7F1D.toInt())
        p.oval(0f, 1f, 6.5f, 8f, 0xAAFFE9AE.toInt(), 0x33FFE9AE, w = 0f)
        // Head with a wind-swept crest.
        p.shape(0xFFFFE680.toInt(), 0xFFFF9B3D.toInt(), w = 1.4f) {
            moveTo(-5f, 1f); lineTo(-8f, -7f); lineTo(-2f, -3f); lineTo(0f, -10f); lineTo(2.5f, -3f); lineTo(8f, -7f); lineTo(5f, 1f); close()
        }
        p.oval(0f, 6.5f, 9f, 8.4f, 0xFFFFEC99.toInt(), 0xFFFFC44F.toInt())
        p.poly(0xFFFF8A3D.toInt(), 0xFFD9480F.toInt(), -4.2f, 9f, 4.2f, 9f, 0f, 20f, w = 1.4f)
        p.stroke(0x66FFFFFF, 1.1f) { moveTo(-1.6f, 10.4f); lineTo(-0.2f, 15f) }
        p.eye(-4.2f, 5.6f, 2.9f, 0.4f, 0.9f)
        p.eye(4.2f, 5.6f, 2.9f, -0.4f, 0.9f)
    }

    private fun glider(p: Pen, flap: Float) {
        val tip = -8f - flap * 6f
        p.both {
            p.shape(0xFFFFF1A3.toInt(), 0xFFF0B429.toInt()) {
                moveTo(4f, -7f)
                cubicTo(14f, -13f, 26f, -12f + tip * 0.3f, 34f, tip)
                cubicTo(33f, tip + 9f, 27f, 5f, 20f, 7f)
                lineTo(18f, 3.6f); lineTo(14f, 8f); lineTo(11f, 4.6f); lineTo(4f, 7f)
                close()
            }
            p.stroke(Ink.ORANGE_DARK, 2.2f) { moveTo(17f, -8.6f + tip * 0.12f); lineTo(20f, 1.6f) }
            p.stroke(Ink.ORANGE_DARK, 2.2f) { moveTo(24f, -8f + tip * 0.3f); lineTo(26f, 0.6f + tip * 0.2f) }
            p.stroke(0x88FFFFFF.toInt(), 1.3f) { moveTo(8f, -7f); cubicTo(16f, -10.6f, 25f, -9.6f + tip * 0.3f, 31f, tip + 1.6f) }
        }
        p.fan(0f, -6f, -112f, -68f, 3, 11f, 6f, 0xFFFFE066.toInt(), 0xFFE8890C.toInt(), w = 1.3f)
        p.oval(0f, 0f, 9.5f, 9f, 0xFFFFC069.toInt(), 0xFFE9700F.toInt())
        p.oval(0f, 5f, 7.6f, 7f, 0xFFFFF3BF.toInt(), 0xFFFFD43B.toInt())
        // Racing goggles.
        p.box(-8.4f, 0.8f, 8.4f, 7f, 3f, 0xFF56616B.toInt(), 0xFF252C33.toInt(), w = 1.3f)
        p.oval(-3.9f, 3.9f, 2.9f, 2.3f, 0xFFB3FFE3.toInt(), 0xFF1098AD.toInt(), w = 0.8f)
        p.oval(3.9f, 3.9f, 2.9f, 2.3f, 0xFFB3FFE3.toInt(), 0xFF1098AD.toInt(), w = 0.8f)
        p.poly(0xFFFF8A3D.toInt(), 0xFFD9480F.toInt(), -3.2f, 8f, 3.2f, 8f, 0f, 16f, w = 1.3f)
    }

    private fun bruiser(p: Pen, flap: Float) {
        p.both {
            p.fan(12f, -2f, -6f - flap * 18f, 44f - flap * 12f, 3, 17f, 11f, 0xFFFF8A3D.toInt(), 0xFFB93F06.toInt(), taper = 0.2f, w = 1.5f)
        }
        p.oval(0f, 0f, 18f, 17f, 0xFFFFE98A.toInt(), 0xFFE9A512.toInt(), w = 2f)
        // Riveted breastplate.
        p.shape(0xFFA9B4BD.toInt(), 0xFF5A666F.toInt(), w = 1.6f) {
            moveTo(-14f, 4f); quadTo(0f, 10f, 14f, 4f); quadTo(12f, 15f, 0f, 17f); quadTo(-12f, 15f, -14f, 4f); close()
        }
        p.stroke(0x66FFFFFF, 1.2f) { moveTo(-11.4f, 6.6f); quadTo(0f, 11.6f, 11.4f, 6.6f) }
        for (x in floatArrayOf(-8f, 0f, 8f)) p.dot(x, 12.6f - kotlin.math.abs(x) * 0.12f, 1.2f, 0xFF2B333A.toInt())
        p.both {
            p.shape(0xFFC3CDD5.toInt(), 0xFF66727C.toInt(), w = 1.6f) {
                moveTo(8f, -8f); cubicTo(14f, -16f, 24f, -11f, 23f, 0f); cubicTo(18f, -2f, 12f, -3f, 8f, -8f); close()
            }
            p.dot(17.6f, -7f, 1.4f, 0xFF2B333A.toInt())
        }
        // Small furious head under a dented helmet.
        p.oval(0f, -2f, 10.5f, 9f, 0xFFFFE066.toInt(), 0xFFFFB52E.toInt())
        p.shape(0xFFB8C3CC.toInt(), 0xFF6B7780.toInt(), w = 1.6f) {
            moveTo(-11f, -4f); cubicTo(-11f, -17f, 11f, -17f, 11f, -4f); quadTo(0f, -8f, -11f, -4f); close()
        }
        p.stroke(0x88FFFFFF.toInt(), 1.4f) { moveTo(-7f, -9f); quadTo(-4f, -12.6f, 0f, -13f) }
        p.eye(-4.2f, -1.4f, 2.7f, 0.5f, 1.2f)
        p.eye(4.2f, -1.4f, 2.7f, -0.5f, 1.2f)
        p.poly(0xFFFF8A3D.toInt(), 0xFFC2410C.toInt(), -5.4f, 1.6f, 5.4f, 1.6f, 0f, 11f, w = 1.5f)
    }

    fun debris(p: Pen, variant: Int) {
        p.outlineW = 2f
        when (variant) {
            0 -> { // Burst crate
                p.outline = Ink.BROWN
                p.at(0f, 0f, -9f) {
                    p.box(-21f, -18f, 21f, 18f, 2f, 0xFFC98F4E.toInt(), 0xFF85551F.toInt())
                    p.stroke(0xAA3A1C05.toInt(), 1.6f) { moveTo(-21f, -6f); lineTo(21f, -6f); moveTo(-21f, 6f); lineTo(21f, 6f) }
                    p.poly(0xFFE0AC69.toInt(), 0xFFA8702F.toInt(), -21f, -18f, -13f, -18f, 21f, 12f, 21f, 18f, 13f, 18f, -21f, -12f, w = 1.6f)
                    p.poly(Ink.NIGHT, 0xFF1B0E04.toInt(), 6f, -18f, 15f, -18f, 21f, -9f, 21f, -4f, 12f, -9f, w = 1.4f)
                    p.box(-16f, 3f, -3f, 13f, 1f, Ink.PAPER, Ink.PAPER_SHADE, w = 1.1f)
                    p.stroke(Ink.RED, 1.8f) { moveTo(-13.5f, 6f); lineTo(-5.5f, 6f); moveTo(-13.5f, 9.6f); lineTo(-8.5f, 9.6f) }
                }
            }
            1 -> { // Rock
                p.outline = 0xFF1D1B2B.toInt()
                p.poly(0xFF9A93B8.toInt(), 0xFF4A4562.toInt(), -20f, -9f, -9f, -21f, 7f, -20f, 20f, -10f, 23f, 5f, 12f, 19f, -4f, 21f, -19f, 13f, -23f, 2f)
                p.poly(0x40FFFFFF, 0x00FFFFFF, -18f, -8f, -8f, -18.6f, 6f, -17.6f, -2f, -8f, -12f, 0f, w = 0f)
                p.oval(6f, -4f, 6f, 5f, 0xFF3F3A55.toInt(), 0xFF6A6486.toInt(), w = 1.4f)
                p.oval(-9f, 8f, 4.4f, 3.6f, 0xFF3F3A55.toInt(), 0xFF6A6486.toInt(), w = 1.3f)
                p.oval(9f, 11f, 3f, 2.4f, 0xFF3F3A55.toInt(), 0xFF6A6486.toInt(), w = 1.2f)
            }
            else -> { // Dented soup drum
                p.outline = 0xFF16232B.toInt()
                p.at(0f, 0f, 24f) {
                    p.box(-15f, -20f, 15f, 20f, 5f, 0xFF8FB4C4.toInt(), 0xFF3C5A68.toInt())
                    p.box(-17f, -13f, 17f, -8f, 2f, 0xFFB9D3DE.toInt(), 0xFF567482.toInt(), w = 1.5f)
                    p.box(-17f, 8f, 17f, 13f, 2f, 0xFFB9D3DE.toInt(), 0xFF567482.toInt(), w = 1.5f)
                    p.poly(Ink.YELLOW, Ink.ORANGE, 0f, -7f, 7.6f, 6f, -7.6f, 6f, w = 1.5f)
                    p.stroke(Ink.BROWN, 2f) { moveTo(0f, -2.6f); lineTo(0f, 1.4f); moveTo(0f, 4f); lineTo(0f, 4.1f) }
                    p.stroke(0x77FFFFFF, 2f) { moveTo(-10.6f, -16f); lineTo(-10.6f, 16f) }
                }
            }
        }
    }

    fun egg(p: Pen, hot: Boolean) {
        val halo = if (hot) 0xFFFF5A1F.toInt() else 0xFFFFD28A.toInt()
        p.glow(0f, 0f, 16f, halo, if (hot) 0.75f else 0.5f, 0.3f)
        p.outline = if (hot) 0xFF6B1300.toInt() else Ink.BROWN
        val shell = p.path {
            moveTo(0f, 9.4f)
            cubicTo(7f, 9.4f, 7.4f, 2.4f, 5.6f, -2.6f)
            cubicTo(4.2f, -6.8f, 2f, -9f, 0f, -9f)
            cubicTo(-2f, -9f, -4.2f, -6.8f, -5.6f, -2.6f)
            cubicTo(-7.4f, 2.4f, -7f, 9.4f, 0f, 9.4f)
            close()
        }
        if (hot) p.shape(shell, 0xFFFFF3BF.toInt(), 0xFFFF6B1A.toInt(), w = 1.5f)
        else p.shape(shell, Ink.WHITE, 0xFFFFDDAE.toInt(), w = 1.5f)
        p.oval(-2f, -2.6f, 1.6f, 2.6f, 0xEEFFFFFF.toInt(), w = 0f)
        if (!hot) {
            p.dot(2.2f, 3.4f, 1f, 0xFFD8A566.toInt())
            p.dot(-1.6f, 5.4f, 0.8f, 0xFFD8A566.toInt())
        }
    }

    fun crate(p: Pen) {
        p.glow(0f, 0f, 30f, Ink.TEAL, 0.55f, 0.35f)
        p.outline = Ink.TEAL_INK
        p.outlineW = 2f
        p.box(-15f, -11f, 15f, 14f, 2.6f, 0xFF56E8BD.toInt(), 0xFF0C8F6C.toInt())
        p.poly(0xFFB5FFE6.toInt(), 0xFF3BD3A5.toInt(), -15f, -9.6f, -11f, -16f, 11f, -16f, 15f, -9.6f, w = 1.8f)
        p.poly(Ink.CREAM, Ink.PAPER_SHADE, -4f, -16f, 4f, -16f, 5f, -9.6f, 5f, -1f, -5f, -1f, -5f, -9.6f, w = 1.3f)
        // Upgrade chevrons.
        p.stroke(Ink.CREAM, 2.6f) { moveTo(-5.6f, 9f); lineTo(0f, 3.8f); lineTo(5.6f, 9f) }
    }

    fun rations(p: Pen) {
        p.glow(0f, 0f, 30f, Ink.ORANGE, 0.55f, 0.35f)
        p.outline = Ink.BROWN
        p.outlineW = 2f
        // A can of soup that doubles as missile stock.
        p.box(-11f, -11f, 11f, 14f, 3f, 0xFFFFB45C.toInt(), 0xFFE0600F.toInt())
        p.oval(0f, -11f, 11f, 4f, 0xFFF4F7F9.toInt(), 0xFFAAB7C0.toInt(), w = 1.7f)
        p.stroke(0xFF66727C.toInt(), 1.4f) { moveTo(-3f, -11.4f); lineTo(3f, -11.4f) }
        p.box(-11f, -3.4f, 11f, 9f, 0.5f, Ink.CREAM, Ink.PAPER, w = 1.4f)
        p.shape(0xFFF25C54.toInt(), 0xFFC92A2A.toInt(), w = 1.2f) {
            moveTo(0f, -2f); quadTo(3.4f, 0.6f, 3.2f, 4.6f); lineTo(5.4f, 7.6f); lineTo(-5.4f, 7.6f); lineTo(-3.2f, 4.6f); quadTo(-3.4f, 0.6f, 0f, -2f); close()
        }
        p.stroke(0x77FFFFFF, 1.8f) { moveTo(-7.8f, -7f); lineTo(-7.8f, 12f) }
    }

    fun missile(p: Pen) {
        p.outline = Ink.BROWN
        p.outlineW = 1.5f
        p.both { p.poly(0xFFFF8A3D.toInt(), 0xFFC92A2A.toInt(), 4f, 4f, 9.4f, 13f, 4f, 11f) }
        p.shape(Ink.CREAM, 0xFFE0C48C.toInt()) {
            moveTo(-4.6f, 11f); lineTo(-4.6f, -7f); quadTo(-3.6f, -14f, 0f, -17f); quadTo(3.6f, -14f, 4.6f, -7f); lineTo(4.6f, 11f); close()
        }
        p.shape(0xFFF25C54.toInt(), 0xFFC92A2A.toInt(), w = 1.2f) {
            moveTo(-4.5f, -8f); quadTo(-3.4f, -14f, 0f, -17f); quadTo(3.4f, -14f, 4.5f, -8f); close()
        }
        p.box(-4.6f, 0f, 4.6f, 3.4f, 0.4f, Ink.TEAL, w = 1f)
    }

    fun bullet(p: Pen, tier: Int) {
        val core = 0xFFF1FFFB.toInt()
        when (tier) {
            0 -> { // Soup Laser: a slim bolt
                p.glow(0f, 0f, 13f, Ink.TEAL, 0.7f, 0.1f)
                p.box(-2.4f, -11f, 2.4f, 9f, 2.4f, core, Ink.TEAL_LIGHT, w = 0f)
            }
            1 -> { // Spatula Spread: a flat slotted blade
                p.glow(0f, -2f, 14f, 0xFF38D9A9.toInt(), 0.7f, 0.15f)
                p.box(-4.6f, -11f, 4.6f, -1f, 2f, core, 0xFF96F2D7.toInt(), w = 0f)
                p.box(-1.3f, -2f, 1.3f, 10f, 1.3f, 0xFF96F2D7.toInt(), 0xFF20C997.toInt(), w = 0f)
                p.stroke(0xFF12B886.toInt(), 1.2f) { moveTo(-1.8f, -8.6f); lineTo(-1.8f, -4f); moveTo(1.8f, -8.6f); lineTo(1.8f, -4f) }
            }
            2 -> { // Whisk Barrage: wire loops
                p.glow(0f, -2f, 14f, 0xFF3BC9DB.toInt(), 0.75f, 0.15f)
                p.stroke(core, 1.7f) {
                    addOval(-4.8f, -12f, 4.8f, 1f, android.graphics.Path.Direction.CW)
                    addOval(-2f, -12f, 2f, 1f, android.graphics.Path.Direction.CW)
                }
                p.box(-1.4f, 0f, 1.4f, 10f, 1.4f, core, 0xFF22B8CF.toInt(), w = 0f)
            }
            else -> { // Ladle Storm: a heavy scoop
                p.glow(0f, -3f, 16f, 0xFF4DD4FF.toInt(), 0.85f, 0.2f)
                p.oval(0f, -5f, 5.6f, 6f, core, 0xFF74E0FF.toInt(), w = 0f)
                p.oval(0f, -4f, 3f, 3f, 0xFF15AABF.toInt(), 0xFF66D9E8.toInt(), w = 0f)
                p.box(-1.5f, 0f, 1.5f, 11f, 1.5f, 0xFFC5F6FA.toInt(), 0xFF15AABF.toInt(), w = 0f)
            }
        }
    }

    /** Engine flame, pointing down from (0, 0). */
    fun flame(p: Pen, long: Boolean) {
        val l = if (long) 24f else 17f
        p.glow(0f, 6f, 13f, Ink.ORANGE, 0.5f)
        p.shape(0xFFFFC94D.toInt(), 0x00FF6B1A, w = 0f) {
            moveTo(-3.8f, 0f); quadTo(-4.4f, l * 0.45f, 0f, l); quadTo(4.4f, l * 0.45f, 3.8f, 0f); close()
        }
        p.shape(0xFFFFFDF0.toInt(), 0x44FFE066, w = 0f) {
            moveTo(-2f, 0f); quadTo(-2.2f, l * 0.3f, 0f, l * 0.6f); quadTo(2.2f, l * 0.3f, 2f, 0f); close()
        }
    }

    fun loneFeather(p: Pen, color: Int) {
        p.outline = Ink.BROWN
        p.at(-9f, 0f) {
            p.feather(18f, 8f, lighten(color, 0.35f), darken(color, 0.12f), 1.2f)
            p.stroke(0x883A1C05.toInt(), 1f) { moveTo(1f, 0.2f); lineTo(14f, 0f) }
        }
    }
}
