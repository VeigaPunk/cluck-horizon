package com.ds4cc.cluckhorizon.audio

import com.ds4cc.cluckhorizon.audio.Wave.PULSE
import com.ds4cc.cluckhorizon.audio.Wave.SAW
import com.ds4cc.cluckhorizon.audio.Wave.SINE
import com.ds4cc.cluckhorizon.audio.Wave.TRIANGLE

/** Every sound effect as a recipe. [gain] balances it against the others at playback. */
enum class Sfx(val gain: Float, private val seconds: Float, private val recipe: Canvas1D.() -> Unit) {
    // Guns: each tier is a little wider and lower than the last.
    SHOT_SOUP(0.26f, 0.09f, {
        tone(0f, 0.08f, 880f, 320f, TRIANGLE, 1f, decay = 3f)
        tone(0f, 0.03f, 1760f, 900f, SINE, 0.35f)
    }),
    SHOT_SPATULA(0.26f, 0.1f, {
        tone(0f, 0.09f, 760f, 280f, TRIANGLE, 0.9f, decay = 3f)
        tone(0.012f, 0.08f, 1020f, 380f, PULSE, 0.22f, duty = 0.25f)
    }),
    SHOT_WHISK(0.27f, 0.12f, {
        tone(0f, 0.1f, 690f, 230f, TRIANGLE, 0.9f, decay = 3f)
        tone(0.01f, 0.08f, 1180f, 420f, PULSE, 0.2f, duty = 0.2f)
        noise(0f, 0.05f, 6000f, 2500f, 0.25f, highPass = true)
    }),
    SHOT_LADLE(0.29f, 0.14f, {
        tone(0f, 0.12f, 560f, 150f, TRIANGLE, 1f, decay = 3f)
        tone(0.008f, 0.1f, 1120f, 300f, SAW, 0.16f)
        noise(0f, 0.07f, 5000f, 1500f, 0.3f)
    }),
    HIT(0.3f, 0.06f, {
        noise(0f, 0.05f, 5200f, 1800f, 0.8f)
        tone(0f, 0.04f, 520f, 260f, PULSE, 0.3f, duty = 0.3f)
    }),
    BIRD_POP(0.55f, 0.26f, {
        // A startled cluck: two quick chirps over a feathery puff.
        tone(0f, 0.07f, 620f, 1150f, PULSE, 0.5f, duty = 0.35f, decay = 2f)
        tone(0.06f, 0.13f, 980f, 300f, PULSE, 0.55f, duty = 0.35f, decay = 3f)
        noise(0f, 0.2f, 3800f, 500f, 0.7f)
    }),
    EGG_SPLAT(0.5f, 0.2f, {
        noise(0f, 0.16f, 2600f, 260f, 1f, decay = 3f)
        tone(0f, 0.12f, 300f, 90f, SINE, 0.7f)
    }),
    CRATE(0.6f, 0.5f, {
        val notes = floatArrayOf(587f, 740f, 880f, 1175f)
        for (i in notes.indices) tone(i * 0.07f, 0.2f, notes[i], notes[i], PULSE, 0.4f, duty = 0.25f)
        tone(0.21f, 0.28f, 1175f, 1175f, TRIANGLE, 0.5f, vibrato = 0.01f, vibratoHz = 9f)
    }),
    RATIONS(0.6f, 0.36f, {
        tone(0f, 0.12f, 440f, 660f, TRIANGLE, 0.8f, decay = 2f)
        tone(0.1f, 0.22f, 660f, 990f, TRIANGLE, 0.8f, decay = 3f)
        noise(0f, 0.05f, 1800f, 900f, 0.4f)
    }),
    MISSILE_LAUNCH(0.6f, 0.5f, {
        noise(0f, 0.45f, 700f, 4200f, 0.9f, attack = 0.03f, decay = 2.4f)
        tone(0f, 0.3f, 140f, 620f, SAW, 0.35f, decay = 2.5f)
    }),
    MISSILE_BLAST(0.8f, 0.62f, {
        noise(0f, 0.6f, 4200f, 140f, 1.1f, decay = 4.5f)
        tone(0f, 0.4f, 170f, 38f, SINE, 1f, decay = 3f)
    }),
    PLAYER_DEATH(0.85f, 0.95f, {
        noise(0f, 0.9f, 3400f, 120f, 0.9f, decay = 4f)
        tone(0f, 0.75f, 520f, 48f, SAW, 0.45f, decay = 2.5f)
        tone(0.04f, 0.5f, 780f, 70f, PULSE, 0.25f, duty = 0.3f, vibrato = 0.08f, vibratoHz = 17f)
    }),
    EXTRA_LIFE(0.7f, 0.85f, {
        val notes = floatArrayOf(587f, 880f, 740f, 1175f, 1480f)
        for (i in notes.indices) {
            tone(i * 0.1f, 0.32f, notes[i], notes[i], TRIANGLE, 0.6f, decay = 3f)
            tone(i * 0.1f, 0.2f, notes[i] * 2, notes[i] * 2, SINE, 0.2f)
        }
    }),
    BIRD_DIVE(0.35f, 0.34f, {
        tone(0f, 0.32f, 1350f, 520f, PULSE, 0.6f, duty = 0.2f, decay = 1.8f, vibrato = 0.05f, vibratoHz = 22f)
    }),
    BOSS_WARNING(0.7f, 0.72f, {
        // Two-tone klaxon, exactly as long as the telegraph.
        for (i in 0..2) {
            tone(i * 0.23f, 0.12f, 392f, 392f, SAW, 0.5f, decay = 1f)
            tone(i * 0.23f + 0.11f, 0.12f, 294f, 294f, SAW, 0.5f, decay = 1f)
        }
    }),
    BOSS_ARRIVES(0.8f, 1.5f, {
        tone(0f, 1.4f, 65f, 98f, SAW, 0.6f, attack = 0.2f, decay = 1.5f)
        tone(0.1f, 0.55f, 330f, 220f, PULSE, 0.4f, duty = 0.3f, decay = 1.5f, vibrato = 0.04f, vibratoHz = 13f)
        tone(0.7f, 0.7f, 294f, 147f, PULSE, 0.45f, duty = 0.3f, decay = 1.8f, vibrato = 0.04f, vibratoHz = 13f)
        noise(0f, 1.2f, 300f, 90f, 0.7f, attack = 0.15f, decay = 2f)
    }),
    BOSS_ATTACK(0.45f, 0.3f, {
        noise(0f, 0.26f, 1500f, 500f, 0.8f, decay = 3f)
        tone(0f, 0.22f, 240f, 480f, PULSE, 0.4f, duty = 0.4f, decay = 2.5f)
    }),
    BOSS_DOWN(0.95f, 1.9f, {
        for (i in 0..4) {
            noise(i * 0.22f, 0.5f, 3600f - i * 500f, 120f, 0.8f, decay = 4f, seed = 31 + i)
            tone(i * 0.22f, 0.35f, 210f - i * 25f, 40f, SINE, 0.7f, decay = 3f)
        }
        val notes = floatArrayOf(294f, 370f, 440f, 587f)
        for (i in notes.indices) tone(0.95f + i * 0.09f, 0.55f, notes[i], notes[i], PULSE, 0.25f, duty = 0.25f, decay = 2.5f)
    }),
    UI_TICK(0.4f, 0.07f, {
        tone(0f, 0.05f, 740f, 988f, PULSE, 0.6f, duty = 0.3f, decay = 3f)
    }),
    SECTOR_CLEAR(0.75f, 1.7f, {
        val notes = floatArrayOf(294f, 370f, 440f, 587f, 494f, 587f, 740f)
        val times = floatArrayOf(0f, 0.12f, 0.24f, 0.36f, 0.6f, 0.72f, 0.84f)
        for (i in notes.indices) {
            val len = if (i == notes.lastIndex) 0.8f else 0.2f
            tone(times[i], len, notes[i], notes[i], PULSE, 0.4f, duty = 0.25f, decay = 2f, vibrato = 0.006f)
            tone(times[i], len, notes[i] / 2, notes[i] / 2, TRIANGLE, 0.6f, decay = 2f)
        }
    }),
    GAME_OVER(0.75f, 1.8f, {
        val notes = floatArrayOf(440f, 415f, 392f, 294f)
        for (i in notes.indices) {
            val len = if (i == 3) 0.8f else 0.28f
            tone(i * 0.3f, len, notes[i], notes[i] * 0.97f, PULSE, 0.4f, duty = 0.35f, decay = 1.6f, vibrato = 0.02f)
            tone(i * 0.3f, len, notes[i] / 2, notes[i] / 2.05f, TRIANGLE, 0.7f, decay = 1.6f)
        }
    }),
    VICTORY(0.8f, 2.9f, {
        val notes = floatArrayOf(294f, 370f, 440f, 587f, 440f, 587f, 740f, 880f, 740f, 880f, 1175f)
        for (i in notes.indices) {
            val last = i == notes.lastIndex
            val len = if (last) 1.3f else 0.22f
            tone(i * 0.14f, len, notes[i], notes[i], PULSE, 0.36f, duty = 0.25f, decay = 2f, vibrato = 0.006f)
            tone(i * 0.14f, len, notes[i] / 2, notes[i] / 2, TRIANGLE, 0.55f, decay = 2f)
            if (last) for (h in floatArrayOf(587f, 740f, 880f)) tone(i * 0.14f, len, h, h, TRIANGLE, 0.35f, decay = 2f)
        }
    });

    fun render(): ShortArray = Canvas1D(seconds, RATE).apply(recipe).toPcm(PEAK)

    companion object {
        const val RATE = 22050
        private const val PEAK = 0.92f
        val shots = arrayOf(SHOT_SOUP, SHOT_SPATULA, SHOT_WHISK, SHOT_LADLE)
    }
}
