package com.ds4cc.cluckhorizon.render

import android.graphics.Bitmap
import android.graphics.Canvas
import com.ds4cc.cluckhorizon.saveShot
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Contact sheets of all procedural art, plus a check that nothing renders empty or cut off. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SpriteSheetTest {
    private fun assertInked(name: String, s: Sprite, allowEdge: Boolean = false) {
        val b = s.bitmap
        var solid = 0
        for (y in 0 until b.height step 2) for (x in 0 until b.width step 2) if (b.getPixel(x, y) ushr 24 > 128) solid++
        assertTrue("$name is empty", solid > 10)
        if (allowEdge) return
        for (x in 0 until b.width) assertTrue("$name touches the top or bottom", b.getPixel(x, 0) ushr 24 < 100 && b.getPixel(x, b.height - 1) ushr 24 < 100)
        for (y in 0 until b.height) assertTrue("$name touches a side", b.getPixel(0, y) ushr 24 < 100 && b.getPixel(b.width - 1, y) ushr 24 < 100)
    }

    @Test
    fun smallSprites() {
        val k = 4f
        val s = Sprites(k)
        val rows = listOf(
            s.courier.toList() + s.flames.toList(),
            s.birds[0].toList() + s.debris.toList(),
            s.birds[1].toList() + s.crate + s.rations + s.missile,
            s.birds[2].toList() + s.bullets.toList() + s.egg + s.hotEgg + s.feathers.toList(),
        )
        val sheet = Bitmap.createBitmap(2100, 1040, Bitmap.Config.ARGB_8888)
        val c = Canvas(sheet)
        c.drawColor(0xFF0B2A30.toInt())
        c.scale(k, k)
        rows.forEachIndexed { r, row ->
            var x = 4f
            for (sp in row) {
                s.draw(c, sp, x + sp.halfW, 33f + r * 64f)
                x += sp.halfW * 2 + 2f
                assertInked("row $r", sp)
            }
        }
        saveShot("sheet-small", sheet)
    }

    @Test
    fun commanders() {
        val k = 2.4f
        val s = Sprites(k)
        val sheet = Bitmap.createBitmap(2200, 960, Bitmap.Config.ARGB_8888)
        val c = Canvas(sheet)
        c.drawColor(0xFF0B2A30.toInt())
        c.scale(k, k)
        for (i in 0 until 8) {
            val frames = s.commander(i)
            frames.forEach { assertInked("commander $i", it) }
            s.draw(c, frames[if (i % 2 == 0) 1 else 3], 114f + (i % 4) * 228f, 100f + (i / 4) * 198f)
        }
        saveShot("sheet-commanders", sheet)
    }
}
