package com.ds4cc.cluckhorizon

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SmokeTest {
    @Test
    fun nativeCanvasDraws() {
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.BLACK)
        c.drawCircle(32f, 32f, 20f, Paint().apply { color = Color.RED; isAntiAlias = true })
        assertEquals(Color.RED, bmp.getPixel(32, 32))
        val dir = System.getProperty("cluck.shots").orEmpty()
        if (dir.isNotEmpty()) {
            File(dir).mkdirs()
            FileOutputStream(File(dir, "smoke.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
