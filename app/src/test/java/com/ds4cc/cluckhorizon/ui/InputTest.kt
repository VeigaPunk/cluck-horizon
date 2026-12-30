package com.ds4cc.cluckhorizon.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.ds4cc.cluckhorizon.render.Backdrop
import com.ds4cc.cluckhorizon.render.FieldRenderer
import com.ds4cc.cluckhorizon.render.Ink
import com.ds4cc.cluckhorizon.sim.BossState
import com.ds4cc.cluckhorizon.sim.Checkpoint
import com.ds4cc.cluckhorizon.sim.GameSim
import com.ds4cc.cluckhorizon.sim.SimMode
import com.ds4cc.cluckhorizon.sim.Special
import com.ds4cc.cluckhorizon.sim.Tuning
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class InputTest {
    private fun flight(settings: Settings = Settings()) = Rig(Device.phone, prepare = { save(settings) }).apply {
        flyTo(0, 0)
        frames(10)
    }

    @Test
    fun dragIsRelativeAndNeverJumps() = flight().run {
        val x = sim.ship.x
        press(0, 200f, 200f)
        frames(20)
        assertEquals("landing a finger far away moves nothing", x, sim.ship.x, 0.5f)
        drag(0, 300f, 200f)
        frames(60)
        assertTrue("a 100 unit drag moved ${sim.ship.x - x}", sim.ship.x - x in 100f..160f)
        lift(0)
        val rest = sim.ship.x
        frames(60)
        assertEquals("the ship stays where it was put", rest, sim.ship.x, 6f)
    }

    @Test
    fun liftingTheFirstFingerHandsOverWithoutAJump() = flight().run {
        press(0, 300f, 300f)
        press(1, 800f, 350f)
        frames(5)
        lift(0)
        val x = sim.ship.x
        drag(1, 801f, 350f)
        frames(40)
        assertEquals(x, sim.ship.x, 4f)
        drag(1, 841f, 350f)
        frames(40)
        assertTrue(sim.ship.x > x + 25f)
    }

    @Test
    fun missileButtonLaunchesOncePerTap() = flight().run {
        val m = game.controls.missile
        val before = sim.missileCount
        press(0, 300f, 300f)
        press(1, m.x, m.y)
        frames(30)
        assertEquals(before - 1, sim.missileCount)
        assertTrue(game.controls.dragging)
        lift(1)
        press(1, m.x, m.y)
        frames(3)
        assertEquals(before - 2, sim.missileCount)
    }

    @Test
    fun pauseNeedsAReleaseOnTheButton() = flight().run {
        val p = game.controls.pause
        press(0, p.x, p.y)
        frames(2)
        drag(0, 300f, 400f)
        lift(0)
        frames(2)
        assertEquals(Screen.PLAY, game.screen)
        tap(p.x, p.y)
        frames(2)
        assertEquals(Screen.PAUSE, game.screen)
        val before = sim.waveT
        frames(60)
        assertEquals("time stands still", before, sim.waveT, 0f)
    }

    @Test
    fun stickAndFireTogether() = flight(Settings(stick = true)).run {
        val x = sim.ship.x
        press(0, 250f, 400f)
        drag(0, 320f, 400f)
        press(1, game.controls.fire.x, game.controls.fire.y)
        frames(150)
        assertTrue(sim.ship.x > x + 40f)
        assertTrue(sim.bullets.count > 0)
        lift(0)
        frames(90)
        val rest = sim.ship.x
        frames(20)
        assertEquals("the ship coasts to a stop", rest, sim.ship.x, 1.5f)
        assertTrue("fire is still held", game.controls.fire.held)
    }

    @Test
    fun dragFireSetting() {
        for (always in listOf(true, false)) flight(Settings(alwaysFire = always)).run {
            frames(260)
            assertEquals(always, sim.sectorStats.shots > 0)
            press(0, 300f, 300f)
            frames(60)
            assertTrue(sim.sectorStats.shots > 0)
        }
    }

    @Test
    fun gamepad() = flight().run {
        fun stick(x: Float) {
            val p = MotionEvent.PointerProperties().apply { id = 0 }
            val c = MotionEvent.PointerCoords().apply { setAxisValue(MotionEvent.AXIS_X, x) }
            val e = MotionEvent.obtain(0, 0, MotionEvent.ACTION_MOVE, 1, arrayOf(p), arrayOf(c), 0, 0, 1f, 1f, 3, 0, InputDevice.SOURCE_JOYSTICK, 0)
            assertTrue(game.motion(e))
            e.recycle()
        }
        val x = sim.ship.x
        stick(-1f)
        frames(30)
        assertTrue(sim.ship.x < x - 40f)
        stick(0f)
        val missiles = sim.missileCount
        game.key(KeyEvent.KEYCODE_BUTTON_B, true)
        game.key(KeyEvent.KEYCODE_BUTTON_B, true, repeat = true)
        assertEquals(missiles - 1, sim.missileCount)
        game.key(KeyEvent.KEYCODE_BUTTON_START, true)
        assertEquals(Screen.PAUSE, game.screen)
        game.key(KeyEvent.KEYCODE_BUTTON_B, true)
        assertEquals("B backs out of a menu", Screen.PLAY, game.screen)
        assertFalse(game.key(KeyEvent.KEYCODE_VOLUME_DOWN, true))
    }

    @Test
    fun hammeringFireDoesNotDismissTheResults() {
        Rig(Device.phone).run {
            flyTo(2, 1, lives = 1)
            play(120f, pilot = false)
            assertEquals(Screen.GAME_OVER, game.screen)
            game.key(KeyEvent.KEYCODE_SPACE, true)
            game.key(KeyEvent.KEYCODE_SPACE, true)
            tap(game.viewport!!.centreX, 430f)
            assertEquals(Screen.GAME_OVER, game.screen)
            frames(60)
            // The first press only shows the focus, the second confirms.
            repeat(2) { game.key(KeyEvent.KEYCODE_ENTER, true) }
            assertEquals("retry from the checkpoint", Screen.PLAY, game.screen)
            assertEquals(1, sim.wave)
            assertEquals(2, sim.sector)
            assertEquals(3, sim.lives)
        }
    }

    @Test
    fun saveAndQuitKeepsTheCheckpoint() = Rig(Device.phone).run {
        flyTo(3, 2)
        game.pause()
        game.quitToTitle()
        assertNull(game.sim)
        assertEquals(3, store.checkpoint!!.sector)
        assertEquals(2, store.checkpoint!!.wave)
        game.continueFlight()
        assertEquals(2, sim.wave)
        assertEquals(SimMode.PLAY, sim.mode)
        game.back(); game.back(); game.back(); game.quitToTitle(); game.back()
        assertEquals("back on the title leaves the app", 1, exits)
    }

    private fun Rig.press(code: Int) {
        game.key(code, true)
        game.key(code, false)
    }

    @Test
    fun sectorReplayAsksBeforeReplacingContinue() = Rig(Device.phone).run {
        val saved = Checkpoint(5, 3, 42000, 3, 2, 2)
        store.unlock(5)
        store.saveCheckpoint(saved)
        game.go(Screen.SECTORS)
        game.menu!!.focusFirst()
        press(KeyEvent.KEYCODE_ENTER)
        assertEquals("tapping a route only opens the warning", Screen.SECTORS, game.screen)
        assertEquals(saved, store.checkpoint)
        assertNull(game.sim)

        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_ENTER)
        assertEquals("cancel returns to route select", Screen.SECTORS, game.screen)
        assertEquals(saved, store.checkpoint)

        // Back from the warning also cancels without touching the save.
        game.menu!!.focusFirst()
        press(KeyEvent.KEYCODE_ENTER)
        assertEquals(Screen.SECTORS, game.screen)
        game.back()
        assertEquals(Screen.SECTORS, game.screen)
        assertEquals(saved, store.checkpoint)
        game.back()
        assertEquals(Screen.TITLE, game.screen)

        game.go(Screen.SECTORS)
        game.menu!!.focusFirst()
        press(KeyEvent.KEYCODE_ENTER)
        press(KeyEvent.KEYCODE_DPAD_RIGHT) // focus Cancel
        press(KeyEvent.KEYCODE_DPAD_RIGHT) // focus Start
        assertEquals("nothing is replaced until confirmed", saved, store.checkpoint)
        press(KeyEvent.KEYCODE_ENTER)
        assertEquals(Screen.PLAY, game.screen)
        assertEquals(0, sim.sector)
        assertEquals(0, store.checkpoint!!.sector)
    }

    @Test
    fun sliderAtItsEndLetsHorizontalFocusPass() = Rig(Device.phone).run {
        val low = Slider(RectF(0f, 0f, 320f, 50f), "MUSIC", 0, 100f) {}
        assertFalse(low.nudge(-1))
        assertTrue(low.nudge(1))
        assertTrue(low.nudge(-1))
        assertFalse(low.nudge(-1))

        game.applySettings(Settings(music = 10))
        game.go(Screen.SETTINGS)
        game.menu!!.focusFirst()
        press(KeyEvent.KEYCODE_DPAD_RIGHT) // MUSIC is already at 10, so this reaches SOUND.
        val effects = store.settings.effects
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals(10, store.settings.music)
        assertEquals(effects + 1, store.settings.effects)
    }

    @Test
    fun focusRingHasDarkOuterStrokeAndYellowInnerStroke() = Rig(Device.phone).run {
        val kit = gameField<Kit>(game, "kit")
        val widgets = listOf(
            Choice(RectF(0f, 0f, 400f, 56f), "CONTROLS", arrayOf("DRAG", "STICK"), 0, 140f) {},
            Slider(RectF(0f, 0f, 400f, 56f), "MUSIC", 5, 140f) {},
            Button(RectF(0f, 0f, 300f, 60f), "PAPER", Tone.PAPER, 23f) {},
        )
        for (w in widgets) {
            val c = RecordingCanvas()
            w.draw(c, kit, focused = true, pressed = false)
            val ring = c.paths.filter { it.width == 8f || it.width == 4f }.map { it.color to it.width }
            assertEquals(listOf(Kit.INK to 8f, Ink.YELLOW to 4f), ring)
        }
        assertTrue(contrast(Kit.INK, Ink.CREAM) >= 3f)
        assertTrue(contrast(Kit.INK, Ink.PAPER) >= 3f)
    }

    @Test
    fun unselectedChoiceLabelsUseReadableInk() = Rig(Device.phone).run {
        val kit = gameField<Kit>(game, "kit")
        val choice = Choice(RectF(0f, 0f, 400f, 56f), "CONTROLS", arrayOf("DRAG", "STICK"), 0, 140f) {}
        val c = RecordingCanvas()
        choice.draw(c, kit, focused = false, pressed = false)
        val labels = c.texts.filter { it.style == Paint.Style.FILL && (it.text == "DRAG" || it.text == "STICK") }
        assertEquals(Ink.WHITE, labels.first { it.text == "DRAG" }.color)
        assertEquals(Kit.INK, labels.first { it.text == "STICK" }.color)
        assertTrue(contrast(Kit.INK, overDarkenedPaper(Ink.CREAM)) >= 4.5f)
        assertTrue(contrast(Kit.INK, overDarkenedPaper(Ink.PAPER)) >= 4.5f)
    }

    @Test
    fun lessMotionSteadiesWarningsAndBannersWithoutChangingDefault() = Rig(Device.phone).run {
        val kit = gameField<Kit>(game, "kit")
        val sim = GameSim(kit.vp.stageW, 1L)
        sim.startSector(0)
        val b = sim.boss
        b.active = true
        b.state = BossState.WARN
        b.warn = Tuning.CHARGE_TELEGRAPH_S * 0.5f
        b.hp = 500
        b.maxHp = 1000
        b.pending = Special.CHARGE
        b.laneX = 600f
        b.x = 600f
        b.y = 138f
        val hud = Hud(kit)
        hud.onEncounter(sim)
        hud.update(0.05f, sim)
        val controls = Controls()
        val warning = "CHARGE! CLEAR THE LANE"

        fun bannerX(reduced: Boolean?) = RecordingCanvas().also { c ->
            if (reduced == null) hud.draw(c, sim, 0, controls, 0f) else hud.draw(c, sim, 0, controls, 0f, reduced)
        }.texts.first { it.style == Paint.Style.FILL && it.text == "SECTOR 1" }.x

        val inT = 0.05f / 0.28f
        val expectedSlide = (1f - inT) * (1f - inT) * 90f
        assertEquals(kit.vp.centreX, bannerX(true), 0.001f)
        assertEquals(kit.vp.centreX - expectedSlide, bannerX(false), 0.001f)
        assertEquals(bannerX(false), bannerX(null), 0f)

        fun warningDrawn(t: Float, reduced: Boolean?) = RecordingCanvas().also { c ->
            if (reduced == null) hud.draw(c, sim, 0, controls, t) else hud.draw(c, sim, 0, controls, t, reduced)
        }.texts.any { it.style == Paint.Style.FILL && it.text == warning }

        val offT = 0.16f // sin(offT * 30) is about -1, inside the blink's off phase
        assertFalse(warningDrawn(offT, false))
        assertFalse(warningDrawn(offT, null))
        assertTrue(warningDrawn(offT, true))
        assertTrue(warningDrawn(0f, true))
        assertTrue(warningDrawn(0f, false))

        val field = gameField<FieldRenderer>(game, "field")
        fun ringColor(t: Float, reduced: Boolean?) = RecordingCanvas().also { c ->
            if (reduced == null) field.draw(c, sim, t) else field.draw(c, sim, t, reducedMotion = reduced)
        }.circles.single { it.style == Paint.Style.STROKE && it.width == 5f }

        val calm1 = ringColor(0.1f, true)
        val calm2 = ringColor(0.2f, true)
        assertEquals(calm1.color, calm2.color)
        assertEquals(141f, calm1.radius, 0.01f)
        assertEquals(calm1.radius, ringColor(0.1f, false).radius, 0f)
        assertNotEquals(ringColor(0.1f, false).color, ringColor(0.2f, false).color)
        assertEquals(ringColor(0.2f, false).color, ringColor(0.2f, null).color)
    }

    @Test
    fun lessMotionSettingReachesHudAndFieldFromGame() {
        val attackTexts = setOf("EGG BURST", "SWEEPING FIRE", "SPIRAL", "CHARGE! CLEAR THE LANE", "CALLING BACKUP")
        fun sample(reduced: Boolean): Pair<Int, Set<Int>> {
            val rig = Rig(Device.phone, seed = 60L, prepare = { save(Settings(reducedMotion = reduced)) })
            rig.flyTo(0, 5, weapon = 0, missiles = 0)
            rig.play(40f) { it.boss.active && it.boss.state == BossState.WARN }
            assertEquals(SimMode.PLAY, rig.sim.mode)
            assertEquals(BossState.WARN, rig.sim.boss.state)
            var warnedFrames = 0
            val ringColors = HashSet<Int>()
            repeat(36) {
                val c = RecordingCanvas()
                rig.game.frame(c, 1f / 120f)
                if (c.texts.any { it.style == Paint.Style.FILL && it.text in attackTexts }) warnedFrames++
                ringColors += c.circles.filter { it.style == Paint.Style.STROKE && it.width == 5f }.map { it.color }
            }
            assertEquals(BossState.WARN, rig.sim.boss.state)
            return warnedFrames to ringColors
        }

        val (calmFrames, calmColors) = sample(true)
        assertEquals(36, calmFrames)
        assertEquals(1, calmColors.size)

        val (normalFrames, normalColors) = sample(false)
        assertTrue("expected the warning to blink off sometimes, drew $normalFrames of 36 frames", normalFrames in 1 until 36)
        assertTrue("expected the warning ring to pulse, saw ${normalColors.size} colours", normalColors.size > 1)
    }

    @Test
    fun sectorClearReceiptSeparatesSectorBestFromRunTotal() = Rig(Device.phone).run {
        val kit = gameField<Kit>(game, "kit")
        val backdrop = gameField<Backdrop>(game, "backdrop")
        val sim = GameSim(kit.vp.stageW, 7L)
        sim.resume(Checkpoint(1, 2, 24500, 3, 2, 2), Checkpoint(1, 0, 12200, 3, 2, 2))
        sim.sectorStats.score = 12900

        store.offerSectorBest(1, 12900)
        val fresh = RecordingCanvas()
        SectorClearMenu(game, kit, sim, newSectorBest = true).also { it.update(3f); it.draw(fresh, backdrop) }
        assertEquals("12,900", valueOnSameRow(fresh, "NEW SECTOR BEST"))
        assertEquals("12,900", valueOnSameRow(fresh, "SECTOR SCORE"))
        assertEquals("24,500", valueOnSameRow(fresh, "TOTAL"))
        assertFalse(fresh.texts.any { it.text == "TOTAL · SECTOR BEST" })
        assertFalse(fresh.texts.any { it.text == "SECTOR BEST" })
        val ys = listOf("SECTOR SCORE", "LIVES BONUS", "ACCURACY", "FLIGHT TIME", "BIRDS RETURNED", "NEW SECTOR BEST", "TOTAL")
            .map { label -> fresh.texts.first { it.text == label }.y }
        for (i in 1 until ys.size) assertTrue("rows overlap: $ys", ys[i] - ys[i - 1] >= 30f)

        store.offerSectorBest(1, 15000)
        val existing = RecordingCanvas()
        SectorClearMenu(game, kit, sim, newSectorBest = false).also { it.update(3f); it.draw(existing, backdrop) }
        assertEquals("15,000", valueOnSameRow(existing, "SECTOR BEST"))
        assertEquals("24,500", valueOnSameRow(existing, "TOTAL"))
        assertFalse(existing.texts.any { it.text == "NEW SECTOR BEST" })
    }

    @Test
    fun continueAndRetryKeepEarlierSectorStats() = Rig(Device.phone).run {
        val start = Checkpoint(2, 0, 1500, 3, 2, 1, 20, 10, 0, 100, 30)
        val mid = Checkpoint(2, 3, 9500, 3, 2, 2, 70, 40, 1, 300, 120)
        store.unlock(2)
        store.saveCheckpoint(start)
        store.saveCheckpoint(mid)
        game.continueFlight()
        assertEquals(8000, sim.sectorStats.score)
        assertEquals(50f, sim.sectorStats.seconds, 0.001f)
        assertEquals(30, sim.sectorStats.downed)

        game.retryFromCheckpoint()
        assertEquals(8000, sim.sectorStats.score)
        assertEquals(30, sim.sectorStats.downed)

        game.restartSector()
        assertEquals(0, sim.wave)
        assertEquals(0, sim.sectorStats.score)
    }

    @Test
    fun quittingDuringOutroKeepsNextSectorCheckpoint() = Rig(Device.phone).run {
        store.saveCheckpoint(Checkpoint(4, 0, 500, 3, 2, 2, 20, 5, 0, 50, 20))
        flyTo(4, 5, weapon = 3, lives = 5)
        play(200f) { it.mode == SimMode.OUTRO && it.outroT > 0.1f }
        assertEquals(SimMode.OUTRO, sim.mode)
        assertEquals(5, store.unlocked)
        assertEquals(5, store.checkpoint!!.sector)
        assertEquals(0, store.checkpoint!!.wave)
        assertEquals("sector start is kept for restart", 4, store.sectorStart?.sector)

        game.pause()
        assertEquals(Screen.PAUSE, game.screen)
        game.quitToTitle()
        assertEquals(Screen.TITLE, game.screen)
        game.continueFlight()
        assertEquals(5, sim.sector)
        assertEquals(0, sim.wave)
    }

    @Test
    fun settingsPersist() = Rig(Device.phone).run {
        val s = Settings(music = 0, effects = 10, stick = true, alwaysFire = false, haptics = false, reducedMotion = true, leftHanded = true)
        game.applySettings(s)
        assertEquals(s, Store(RuntimeEnvironment.getApplication()).settings)
    }

    @Test
    fun damagedPreferencesFallBack() {
        val app = RuntimeEnvironment.getApplication()
        val prefs = app.getSharedPreferences(Store.FILE, 0)
        prefs.edit().clear()
            .putString(Store.BEST, "lots").putInt(Store.UNLOCKED, 99).putInt(Store.SECTOR_BEST + 2, -5)
            .putInt(Store.HOW_TO, 1).putString(Store.CHECKPOINT, "7|garbage|;;").putBoolean(Store.SECTOR_START, true)
            .putInt("music", 400).putString("stick", "yes").commit()
        Store(app).run {
            assertEquals(0, best)
            assertEquals(0, unlocked)
            assertEquals(0, sectorBest(2))
            assertFalse(howToSeen)
            assertNull(checkpoint)
            assertNull(sectorStart)
            assertEquals(Settings(), settings)
        }
        // A well-formed checkpoint for a sector that was never opened is refused too.
        prefs.edit().clear().putString(Store.CHECKPOINT, Checkpoint(6, 1, 100, 3, 2, 1).encode()).commit()
        assertNull(Store(app).checkpoint)
    }
}

@Suppress("UNCHECKED_CAST")
private fun <T> gameField(game: Game, name: String): T =
    Game::class.java.getDeclaredField(name).apply { isAccessible = true }.get(game) as T

private fun valueOnSameRow(c: RecordingCanvas, label: String): String? {
    val row = c.texts.firstOrNull { it.style == Paint.Style.FILL && it.text == label } ?: return null
    return c.texts.firstOrNull { it.style == Paint.Style.FILL && it.y == row.y && it.x > row.x }?.text
}

private fun luminance(color: Int): Float {
    fun channel(shift: Int): Double {
        val v = (color ushr shift and 0xFF) / 255.0
        return if (v <= 0.04045) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
    }
    return (0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)).toFloat()
}

private fun contrast(a: Int, b: Int): Float {
    val la = luminance(a)
    val lb = luminance(b)
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}

private fun overDarkenedPaper(paper: Int): Int {
    val keep = 1f - 0x22 / 255f
    fun channel(shift: Int) = ((paper ushr shift and 0xFF) * keep).toInt()
    return (0xFF shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
}

private class ShapeCall(val radius: Float, val color: Int, val width: Float, val style: Paint.Style)
private class TextCall(val text: String, val x: Float, val y: Float, val color: Int, val style: Paint.Style)

/** Records draw calls in stage units without rasterising, so tests can check colours and positions. */
private class RecordingCanvas : Canvas() {
    val paths = ArrayList<ShapeCall>()
    val circles = ArrayList<ShapeCall>()
    val texts = ArrayList<TextCall>()

    override fun save(): Int = 1
    override fun restore() = Unit
    override fun translate(dx: Float, dy: Float) = Unit
    override fun scale(sx: Float, sy: Float) = Unit
    override fun rotate(degrees: Float) = Unit
    override fun clipRect(left: Float, top: Float, right: Float, bottom: Float) = true
    override fun clipRect(rect: RectF) = true
    override fun clipPath(path: Path) = true
    override fun drawColor(color: Int) = Unit
    override fun drawPaint(paint: Paint) = Unit
    override fun drawLine(x0: Float, y0: Float, x1: Float, y1: Float, paint: Paint) = Unit
    override fun drawPoints(pts: FloatArray, paint: Paint) = Unit
    override fun drawRect(left: Float, top: Float, right: Float, bottom: Float, paint: Paint) = Unit
    override fun drawRect(r: RectF, paint: Paint) = Unit
    override fun drawRoundRect(left: Float, top: Float, right: Float, bottom: Float, rx: Float, ry: Float, paint: Paint) = Unit
    override fun drawRoundRect(rect: RectF, rx: Float, ry: Float, paint: Paint) = Unit
    override fun drawOval(left: Float, top: Float, right: Float, bottom: Float, paint: Paint) = Unit
    override fun drawArc(left: Float, top: Float, right: Float, bottom: Float, startAngle: Float, sweepAngle: Float, useCenter: Boolean, paint: Paint) = Unit
    override fun drawBitmap(bitmap: Bitmap, left: Float, top: Float, paint: Paint?) = Unit
    override fun drawBitmap(bitmap: Bitmap, src: Rect?, dst: RectF, paint: Paint?) = Unit

    override fun drawPath(path: Path, paint: Paint) {
        paths += ShapeCall(0f, paint.color, paint.strokeWidth, paint.style)
    }

    override fun drawCircle(cx: Float, cy: Float, radius: Float, paint: Paint) {
        circles += ShapeCall(radius, paint.color, paint.strokeWidth, paint.style)
    }

    override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
        texts += TextCall(text, x, y, paint.color, paint.style)
    }

    override fun drawText(text: CharArray, index: Int, count: Int, x: Float, y: Float, paint: Paint) {
        texts += TextCall(text.concatToString(index, index + count), x, y, paint.color, paint.style)
    }
}
