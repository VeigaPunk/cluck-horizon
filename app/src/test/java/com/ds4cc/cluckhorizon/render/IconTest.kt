package com.ds4cc.cluckhorizon.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.drawable.AdaptiveIconDrawable
import com.ds4cc.cluckhorizon.R
import com.ds4cc.cluckhorizon.saveShot
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The launcher icon as a circle, a rounded square, and in its themed single-colour form. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class IconTest {
    @Test
    fun launcherIcon() {
        val icon = RuntimeEnvironment.getApplication().getDrawable(R.mipmap.ic_launcher) as AdaptiveIconDrawable
        assertNotNull(icon.monochrome)
        val s = 432
        val sheet = Bitmap.createBitmap(s * 3, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(sheet)
        c.drawColor(0xFFDDE3E8.toInt())
        for (i in 0..2) {
            c.save()
            c.translate(i * s.toFloat(), 0f)
            val mask = Path()
            if (i == 1) mask.addRoundRect(24f, 24f, s - 24f, s - 24f, 90f, 90f, Path.Direction.CW)
            else mask.addCircle(s / 2f, s / 2f, s / 2f - 24f, Path.Direction.CW)
            c.clipPath(mask)
            // Launchers show the middle two thirds of each layer.
            val bleed = s / 4 - 12
            val layers = if (i == 2) listOf(icon.monochrome!!.mutate().apply { setTint(0xFF1C5A4C.toInt()) }) else listOf(icon.background, icon.foreground)
            if (i == 2) c.drawColor(0xFFBFE8DA.toInt())
            for (d in layers) {
                d.setBounds(24 - bleed, 24 - bleed, s - 24 + bleed, s - 24 + bleed)
                d.draw(c)
            }
            c.restore()
        }
        saveShot("icon", sheet)
    }
}
