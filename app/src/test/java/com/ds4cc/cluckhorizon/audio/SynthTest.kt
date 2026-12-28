package com.ds4cc.cluckhorizon.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.sqrt

class SynthTest {
    private val dir = System.getProperty("cluck.shots").orEmpty().takeIf { it.isNotEmpty() }
        ?.let { File(it, "audio").apply { mkdirs() } }

    private fun save(name: String, pcm: ShortArray, rate: Int, channels: Int) {
        dir?.resolve("$name.wav")?.writeBytes(Wav.encode(pcm, rate, channels))
    }

    private fun rms(pcm: ShortArray) = sqrt(pcm.sumOf { (it / 32768.0) * (it / 32768.0) } / pcm.size)
    private fun peak(pcm: ShortArray) = pcm.maxOf { abs(it.toInt()) }

    /** Consecutive samples stuck at full scale are what clipping sounds like. */
    private fun assertNotClipped(name: String, pcm: ShortArray) {
        assertTrue("$name peaks at ${peak(pcm)}", peak(pcm) < 32700)
    }

    @Test
    fun everyEffectIsAudibleAndClean() {
        for (sfx in Sfx.entries) {
            val pcm = sfx.render()
            save("sfx-${sfx.name.lowercase()}", pcm, Sfx.RATE, 1)
            assertTrue("${sfx.name} is silent", rms(pcm) > 0.03)
            assertNotClipped(sfx.name, pcm)
            assertTrue("${sfx.name} does not end quietly", abs(pcm.last().toInt()) < 2500)
        }
        assertEquals("all effects differ", Sfx.entries.size, Sfx.entries.map { it.render().contentHashCode() }.toSet().size)
    }

    @Test
    fun recipesProduceFiniteSamples() {
        val pad = Canvas1D(0.5f, 22050)
        for (wave in Wave.entries) pad.tone(0f, 0.5f, 40f, 9000f, wave, 1f, vibrato = 0.1f)
        pad.noise(0f, 0.5f, 100f, 10000f, 1f)
        assertTrue(pad.data.all { it.isFinite() })
        for (x in listOf(0f, 0.3f, -1f, 4f, -50f)) assertTrue(abs(softClip(x)) < 1f)
    }

    @Test
    fun everyMusicBedRendersAFullLoopCleanly() {
        val all = listOf(Songs.title) + Songs.sectors + Songs.bosses
        assertEquals(17, all.size)
        assertEquals(17, all.map { it.name }.toSet().size)
        for (song in all) {
            assertEquals("${song.name}: one chord per four steps", song.steps, song.chords.size * 4)
            assertTrue(song.melody.all { it.isFinite() && (it == 0f || it in 60f..2600f) })
            val synth = MusicSynth()
            synth.play(song)
            val frames = (song.steps * song.stepSeconds * MusicSynth.RATE).toInt()
            val pcm = ShortArray(frames * 2)
            synth.render(pcm, frames)
            save("music-${song.name}", pcm, MusicSynth.RATE, 2)
            assertTrue("${song.name} is too quiet: ${rms(pcm)}", rms(pcm) > 0.05)
            assertNotClipped(song.name, pcm)
            // No dead air anywhere in the loop.
            val window = MusicSynth.RATE * 2
            for (start in 0..pcm.size - window step window) {
                assertTrue("${song.name} drops out at $start", rms(pcm.copyOfRange(start, start + window)) > 0.01)
            }
        }
    }

    @Test
    fun chunkSizeDoesNotChangeTheMusic() {
        val whole = ShortArray(20000)
        MusicSynth().apply { play(Songs.bosses[0]) }.render(whole, 10000)
        val parts = MusicSynth().apply { play(Songs.bosses[0]) }
        val joined = ShortArray(20000)
        val chunk = ShortArray(2000)
        for (i in 0 until 10) {
            parts.render(chunk, 1000)
            chunk.copyInto(joined, i * 2000)
        }
        assertArrayEquals(whole, joined)
    }

    @Test
    fun noSongMeansSilence() {
        val pcm = ShortArray(400) { 7 }
        MusicSynth().render(pcm, 200)
        assertTrue(pcm.all { it == 0.toShort() })
    }

    @Test
    fun wavHeaderDescribesThePayload() {
        val wav = Wav.encode(ShortArray(100), 22050)
        assertEquals(Wav.HEADER + 200, wav.size)
        assertEquals("RIFF", String(wav, 0, 4))
        assertEquals("WAVE", String(wav, 8, 4))
    }
}
