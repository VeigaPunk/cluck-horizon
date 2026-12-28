package com.ds4cc.cluckhorizon.audio

import kotlin.math.pow

/** Three-note chord, as Hz. */
class Chord(val root: Float, val third: Float, val fifth: Float)

/**
 * A looping piece on a sixteenth-note grid: eight 32-step phrases with one chord per four steps.
 * Melody values are Hz with 0 for a rest.
 */
class Song(
    val name: String,
    val stepSeconds: Float,
    val melody: FloatArray,
    val chords: Array<Chord>,
    val style: Style,
) {
    val steps get() = melody.size

    class Style(
        val leadDuty: Float,
        val leadWave: Wave = Wave.PULSE,
        val arp: IntArray = intArrayOf(0, 1, 2, 1),
        val arpOctave: Float = 2f,
        /** Bass gates per eight steps: 1 = root, 2 = octave, 3 = fifth, 0 = rest. */
        val bass: IntArray = intArrayOf(1, 0, 0, 1, 1, 0, 2, 0),
        val kick: Int = 0b00010001,
        val snare: Int = 0b00010000,
        val hat: Int = 0b01010101,
        val urgent: Boolean = false,
        val soft: Boolean = false,
    )
}

object Songs {
    // The two courier themes this game was designed around.
    private val breakfastRun = floatArrayOf(
        294f, 0f, 370f, 0f, 440f, 370f, 294f, 0f, 494f, 0f, 440f, 370f, 330f, 0f, 220f, 0f,
        294f, 370f, 440f, 494f, 440f, 0f, 370f, 0f, 330f, 294f, 247f, 220f, 294f, 0f, 0f, 0f,
    )
    private val royalExpress = floatArrayOf(
        330f, 0f, 392f, 494f, 0f, 392f, 330f, 0f, 587f, 0f, 494f, 440f, 392f, 0f, 247f, 0f,
        330f, 392f, 494f, 587f, 659f, 587f, 494f, 0f, 440f, 392f, 330f, 294f, 247f, 0f, 0f, 0f,
    )

    // Answering phrases, so a loop is more than one tune repeated.
    private val breakfastAnswer = floatArrayOf(
        587f, 0f, 0f, 554f, 494f, 0f, 440f, 0f, 494f, 0f, 370f, 0f, 440f, 0f, 0f, 0f,
        392f, 0f, 494f, 0f, 440f, 370f, 330f, 0f, 370f, 330f, 294f, 247f, 220f, 0f, 277f, 0f,
    )
    private val royalAnswer = floatArrayOf(
        659f, 0f, 0f, 587f, 494f, 0f, 392f, 0f, 440f, 0f, 523f, 0f, 494f, 0f, 0f, 0f,
        392f, 0f, 440f, 494f, 587f, 0f, 494f, 440f, 392f, 0f, 370f, 0f, 330f, 0f, 370f, 0f,
    )

    private fun major(root: Float) = Chord(root, root * semis(4), root * semis(7))
    private fun minor(root: Float) = Chord(root, root * semis(3), root * semis(7))
    private fun semis(n: Int) = 2f.pow(n / 12f)

    private const val D = 73.42f
    private const val E = 82.41f
    private const val G = 98f
    private const val A = 110f
    private const val B = 61.74f
    private const val C = 65.41f

    private val breakfastChords = arrayOf(major(D), major(D), major(G), major(A), minor(B), major(D), major(A), major(D))
    private val breakfastAnswerChords = arrayOf(major(D), minor(B), major(G), major(A), major(G), major(D), major(G), major(A))
    private val royalChords = arrayOf(minor(E), minor(E), major(G), minor(E), minor(E), major(G), major(C), minor(E))
    private val royalAnswerChords = arrayOf(minor(E), major(G), major(C), minor(E), major(G), major(G), major(D), minor(B))

    private enum class Bed { BREAKFAST, ROYAL }

    private fun build(name: String, bed: Bed, transpose: Int, stepMs: Float, style: Song.Style, order: String = "ABACABBC"): Song {
        val k = semis(transpose)
        val melody = FloatArray(PHRASE * order.length)
        val chords = ArrayList<Chord>()
        val main = if (bed == Bed.BREAKFAST) breakfastRun else royalExpress
        val answer = if (bed == Bed.BREAKFAST) breakfastAnswer else royalAnswer
        order.forEachIndexed { p, letter ->
            val source = if (letter == 'B') answer else main
            for (i in 0 until PHRASE) {
                var note = source[i]
                // 'C' is the main phrase with its second half lifted an octave.
                if (letter == 'C' && i in 16..27) note *= 2f
                melody[p * PHRASE + i] = note * k
            }
            val harmony = when {
                bed == Bed.BREAKFAST -> if (letter == 'B') breakfastAnswerChords else breakfastChords
                else -> if (letter == 'B') royalAnswerChords else royalChords
            }
            harmony.mapTo(chords) { Chord(it.root * k, it.third * k, it.fifth * k) }
        }
        return Song(name, stepMs / 1000f, melody, chords.toTypedArray(), style)
    }

    val title = build(
        "title", Bed.BREAKFAST, 0, 172f,
        Song.Style(0.5f, Wave.TRIANGLE, arp = intArrayOf(0, 2, 1, 2), bass = intArrayOf(1, 0, 0, 0, 3, 0, 0, 0),
            kick = 0b00000001, snare = 0, hat = 0b01000100, soft = true), "ABCBAABC",
    )

    private val straight = Song.Style(0.25f)
    private val bouncy = Song.Style(0.5f, arp = intArrayOf(0, 1, 2, 0), bass = intArrayOf(1, 0, 2, 0, 1, 0, 2, 0), hat = 0b11011101)
    private val static = Song.Style(0.125f, arp = intArrayOf(2, 1, 0, 1), kick = 0b01001001, hat = 0b11111111)
    private val haul = Song.Style(0.35f, bass = intArrayOf(1, 1, 0, 1, 3, 3, 0, 3), snare = 0b00010000, hat = 0b00010001)
    private val storm = Song.Style(0.25f, arp = intArrayOf(0, 2, 1, 2), kick = 0b00110011, bass = intArrayOf(1, 1, 2, 1, 1, 1, 2, 3), hat = 0b11111111)
    private val night = Song.Style(0.5f, Wave.TRIANGLE, arp = intArrayOf(0, 1, 2, 2), arpOctave = 4f, kick = 0b00000001, bass = intArrayOf(1, 0, 0, 2, 0, 0, 3, 0))
    private val delivery = Song.Style(0.2f, arp = intArrayOf(0, 2, 0, 1), kick = 0b01010001, bass = intArrayOf(1, 0, 1, 2, 1, 0, 3, 2))
    private val horizon = Song.Style(0.25f, Wave.SAW, arp = intArrayOf(0, 1, 2, 1), kick = 0b01010101, bass = intArrayOf(1, 2, 1, 2, 1, 2, 3, 2), hat = 0b11111111)

    val sectors: List<Song> = listOf(
        build("outskirts", Bed.BREAKFAST, 0, 155f, straight),
        build("feather-belt", Bed.ROYAL, -2, 158f, bouncy, "ABCAABBC"),
        build("static-fields", Bed.BREAKFAST, -3, 146f, static, "AACBABAC"),
        build("long-haul", Bed.ROYAL, 0, 150f, haul),
        build("storm-front", Bed.BREAKFAST, 2, 136f, storm, "ACBABACC"),
        build("night-lane", Bed.ROYAL, -5, 152f, night, "ABBCABAC"),
        build("last-delivery", Bed.BREAKFAST, 5, 134f, delivery, "ABCBAABC"),
        build("cluck-horizon", Bed.ROYAL, 3, 128f, horizon, "ACBCABAC"),
    )

    /** Same themes, faster, with a hammering bass and an alarm voice on top. */
    val bosses: List<Song> = List(8) { i ->
        val bed = if (i % 2 == 0) Bed.ROYAL else Bed.BREAKFAST
        build(
            "boss-${i + 1}", bed, intArrayOf(-4, -3, -1, 0, 1, 2, 3, 5)[i], 122f - i * 2f,
            Song.Style(0.2f + (i % 3) * 0.08f, if (i == 7) Wave.SAW else Wave.PULSE,
                arp = if (i % 2 == 0) intArrayOf(0, 2, 1, 2) else intArrayOf(2, 0, 1, 0),
                bass = intArrayOf(1, 1, 2, 1, 1, 1, 2, 3), kick = 0b01010101, snare = 0b00010000, hat = 0b11111111, urgent = true),
            if (i % 2 == 0) "ABACABCB" else "ACABAABC",
        )
    }

    private const val PHRASE = 32
}
