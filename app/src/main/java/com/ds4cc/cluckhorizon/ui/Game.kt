package com.ds4cc.cluckhorizon.ui

import android.content.Context
import android.graphics.Canvas
import android.view.KeyEvent
import android.view.MotionEvent
import com.ds4cc.cluckhorizon.audio.AudioEngine
import com.ds4cc.cluckhorizon.audio.Sfx
import com.ds4cc.cluckhorizon.audio.Song
import com.ds4cc.cluckhorizon.audio.Songs
import com.ds4cc.cluckhorizon.render.Backdrop
import com.ds4cc.cluckhorizon.render.FieldRenderer
import com.ds4cc.cluckhorizon.render.Fx
import com.ds4cc.cluckhorizon.render.Ink
import com.ds4cc.cluckhorizon.render.Sprites
import com.ds4cc.cluckhorizon.render.Viewport
import com.ds4cc.cluckhorizon.render.withAlpha
import com.ds4cc.cluckhorizon.sim.Content
import com.ds4cc.cluckhorizon.sim.EventType
import com.ds4cc.cluckhorizon.sim.GameSim
import com.ds4cc.cluckhorizon.sim.SimMode
import com.ds4cc.cluckhorizon.sim.Special
import com.ds4cc.cluckhorizon.sim.Tuning
import kotlin.math.max

/**
 * The whole application minus the Android view: owns the flight, the screens and all resources that
 * depend on the window size. [frame] advances and draws; input arrives through [touch], [key] and
 * [motion].
 */
class Game(
    context: Context,
    private val density: Float,
    private val audio: AudioEngine?,
    private val seeds: () -> Long = System::nanoTime,
    private val onExit: () -> Unit = {},
) : Host {
    override val store = Store(context)
    override var sim: GameSim? = null
        private set
    var screen = Screen.TITLE
        private set

    val controls = Controls()
    private val haptics = Haptics(context)
    private val pad = PadInput()
    private val fx = Fx()

    private var widthPx = 0
    private var heightPx = 0
    private val insets = IntArray(4)
    private var naturalStageW = 0f

    var viewport: Viewport? = null
        private set
    private var sprites: Sprites? = null
    private lateinit var field: FieldRenderer
    private lateinit var kit: Kit
    private lateinit var hud: Hud
    private var backdrop: Backdrop? = null
    var menu: Menu? = null
        private set

    private var accumulator = 0f

    /** Brief slow motion after a hard hit, in real seconds left; never used with Less Motion. */
    private var slowT = 0f
    private var slowScale = 1f

    /** Animation clock of the playfield; stops while paused. */
    private var flightT = 0f
    private var menuT = 0f
    private var trailT = 0f
    private var shockT = 0f
    private var settingsFrom = Screen.TITLE
    private var newBest = false
    private var newSectorBest = false

    init {
        applyToDevices(store.settings)
        chooseMusic()
    }

    // ---- window ----

    fun resize(width: Int, height: Int, left: Int = 0, top: Int = 0, right: Int = 0, bottom: Int = 0) {
        val same = width == widthPx && height == heightPx &&
            left == insets[0] && top == insets[1] && right == insets[2] && bottom == insets[3]
        if (same && viewport != null) return
        widthPx = width
        heightPx = height
        insets[0] = left; insets[1] = top; insets[2] = right; insets[3] = bottom
        rebuild()
    }

    private fun rebuild() {
        controls.releaseAll(sim)
        if (widthPx <= 0 || heightPx <= 0) {
            viewport = null
            return
        }
        fun port(stageW: Float?) = Viewport(widthPx, heightPx, density, insets[0], insets[1], insets[2], insets[3], stageW)
        val natural = port(null)
        naturalStageW = natural.stageW
        // An ongoing flight keeps its stage, whatever happens to the window.
        val vp = sim?.takeIf { it.stageW != natural.stageW }?.let { port(it.stageW) } ?: natural
        if (sprites == null || viewport?.scale != vp.scale) {
            sprites?.recycle()
            sprites = Sprites(vp.scale)
        }
        closeMenu()
        if (viewport != null) kit.recycle()
        viewport = vp
        val s = sprites!!
        field = FieldRenderer(s)
        kit = Kit(vp, s)
        hud = Hud(kit)
        backdrop?.recycle()
        backdrop = null
        controls.layout(vp, store.settings)
        sim?.let { hud.onEncounter(it) }
        ensureBackdrop()
        openMenu()
    }

    private fun ensureBackdrop() {
        val vp = viewport ?: return
        val wanted = sim?.sector ?: TITLE_SKY
        if (backdrop?.sector == wanted) return
        backdrop?.recycle()
        backdrop = Backdrop(vp, sprites!!, wanted)
        sim?.let { sprites!!.commander(it.sector) }
    }

    private fun closeMenu() {
        (menu as? SectorMenu)?.recycle()
        menu = null
    }

    private fun openMenu() {
        closeMenu()
        if (viewport == null) return
        menu = when (screen) {
            Screen.TITLE -> TitleMenu(this, kit, field)
            Screen.SECTORS -> SectorMenu(this, kit)
            Screen.SETTINGS -> SettingsMenu(this, kit, settingsFrom)
            Screen.HOW_TO -> HowToMenu(this, kit, field, beforeFlight = sim != null)
            Screen.PLAY -> null
            Screen.PAUSE -> PauseMenu(this, kit)
            Screen.CLEAR -> sim?.let { SectorClearMenu(this, kit, it, newSectorBest) }
            Screen.GAME_OVER -> sim?.let { GameOverMenu(this, kit, it, newBest) }
            Screen.VICTORY -> sim?.let { VictoryMenu(this, kit, it, newBest, field) }
        }
        menuT = 0f
    }

    // ---- screens ----

    override fun go(screen: Screen) {
        if (screen == Screen.SETTINGS) settingsFrom = if (this.screen == Screen.PAUSE) Screen.PAUSE else Screen.TITLE
        this.screen = screen
        controls.releaseAll(sim)
        pad.releaseAll()
        openMenu()
        if (padInUse) menu?.focusFirst()
        audio?.hush(sim != null && screen != Screen.PLAY)
        chooseMusic()
    }

    private var padInUse = false

    override fun startSector(sector: Int) = launch { it.startSector(sector) }

    override fun continueFlight() {
        val saved = store.checkpoint
        if (saved == null) startSector(0) else launch { it.resume(saved, store.sectorStart) }
    }

    override fun retryFromCheckpoint() {
        val saved = store.checkpoint ?: return startSector(sim?.sector ?: 0)
        // A retry always gets a full set of couriers; the score rolls back to the checkpoint.
        launch { it.resume(saved.copy(lives = max(saved.lives, Tuning.LIVES_START)), store.sectorStart) }
    }

    override fun restartSector() {
        val current = sim?.sector ?: 0
        val saved = store.sectorStart?.takeIf { it.sector == current }
        if (saved == null) startSector(current) else launch { it.resume(saved) }
    }

    private fun launch(begin: (GameSim) -> Unit) {
        val vp = viewport ?: return
        val next = GameSim(naturalStageW, seeds())
        begin(next)
        sim = next
        fx.clear()
        accumulator = 0f
        slowT = 0f
        flightT = 0f
        if (vp.stageW != next.stageW) rebuild() else ensureBackdrop()
        hud.onEncounter(next)
        go(if (store.howToSeen) Screen.PLAY else Screen.HOW_TO)
        drainEvents(next)
    }

    override fun nextSector() {
        val s = sim ?: return
        s.nextSector()
        fx.clear()
        ensureBackdrop()
        go(Screen.PLAY)
        drainEvents(s)
    }

    override fun resumePlay() {
        val s = sim ?: return go(Screen.TITLE)
        s.paused = false
        go(Screen.PLAY)
    }

    override fun quitToTitle() {
        sim?.let { store.offerBest(it.score) }
        sim = null
        fx.clear()
        if (viewport?.stageW != naturalStageW) rebuild() else ensureBackdrop()
        go(Screen.TITLE)
    }

    override fun applySettings(settings: Settings) {
        store.save(settings)
        applyToDevices(settings)
        viewport?.let { controls.layout(it, settings) }
    }

    private fun applyToDevices(s: Settings) {
        audio?.setVolumes(s.music / 10f, s.effects / 10f)
        haptics.enabled = s.haptics
        fx.reducedMotion = s.reducedMotion
    }

    override fun exitApp() = onExit()

    override fun tick() {
        audio?.play(Sfx.UI_TICK)
    }

    /** Freezes a running flight and lets go of every held input. */
    fun pause() {
        controls.releaseAll(sim)
        pad.releaseAll()
        menu?.cancelTouch()
        val s = sim ?: return
        if (screen == Screen.PLAY && (s.mode == SimMode.PLAY || s.mode == SimMode.OUTRO)) {
            s.paused = true
            go(Screen.PAUSE)
        }
    }

    fun back() {
        if (screen == Screen.PLAY) pause() else menu?.back()
    }

    private fun chooseMusic() {
        audio ?: return
        val s = sim
        val song: Song? = when {
            s == null -> Songs.title
            screen == Screen.CLEAR || screen == Screen.GAME_OVER || screen == Screen.VICTORY -> null
            s.mode != SimMode.PLAY -> null
            s.onCommander -> Songs.bosses[s.sector]
            else -> Songs.sectors[s.sector]
        }
        audio.playMusic(song)
    }

    // ---- frame ----

    fun frame(c: Canvas, dt: Float) {
        val vp = viewport ?: return
        val back = backdrop ?: return
        update(dt, back)
        c.save()
        vp.apply(c)
        val s = sim
        val m = menu
        if (s != null && (m == null || m.overlay || screen == Screen.HOW_TO)) drawFlight(c, vp, back, s)
        else back.draw(c)
        m?.draw(c, back)
        c.restore()
    }

    private fun update(dt: Float, back: Backdrop) {
        val calm = store.settings.reducedMotion
        menu?.update(dt)
        menuT += dt
        val s = sim
        val flying = s != null && screen == Screen.PLAY
        if (s == null || flying || screen == Screen.VICTORY) back.update(dt, if (calm) 0.2f else 1f)
        if (screen == Screen.VICTORY && menuT > 3.4f) audio?.playMusic(Songs.title)
        if (s == null) return
        if (!flying) {
            // Results screens let the last explosion settle behind them.
            if (screen != Screen.PAUSE && screen != Screen.SETTINGS && screen != Screen.HOW_TO) fx.update(dt)
            return
        }
        flightT += dt
        steer(s)
        accumulator += if (slowT > 0f) {
            slowT -= dt
            dt * slowScale
        } else dt
        while (accumulator >= Tuning.DT && s.mode != SimMode.CLEAR && s.mode != SimMode.WIN && s.mode != SimMode.GAME_OVER) {
            s.step()
            accumulator -= Tuning.DT
        }
        if (accumulator > 0.1f) accumulator = 0f
        drainEvents(s)
        fx.update(dt)
        hud.update(dt, s)
        trails(s, dt)
        if (controls.takePause()) pause()
    }

    private fun steer(s: GameSim) {
        val settings = store.settings
        val padX = pad.axisX
        val padY = pad.axisY
        if (controls.stickPointer != Controls.NONE) s.setAxis(controls.axisX, controls.axisY) else s.setAxis(padX, padY)
        val targets = s.birds.count > 0 || s.boss.active
        val touchFire = when {
            controls.stickMode -> controls.fire.held
            settings.alwaysFire -> targets && s.mode == SimMode.PLAY
            else -> controls.dragging
        }
        s.setFire(pad.fire || touchFire)
        if (controls.takeMissile()) s.launchMissile()
    }

    private fun trails(s: GameSim, dt: Float) {
        trailT -= dt
        if (trailT <= 0f) {
            trailT = 0.045f
            for (i in 0 until s.missiles.count) fx.trail(s.missiles[i].x, s.missiles[i].y + 24f, warm = true)
            if (s.ship.alive && s.mode == SimMode.PLAY) {
                fx.trail(s.ship.x - 10f, s.ship.y + 34f, warm = false)
                fx.trail(s.ship.x + 10f, s.ship.y + 34f, warm = false)
            }
        }
        if (s.mode == SimMode.OUTRO && s.outroT < 1.3f) {
            shockT -= dt
            if (shockT <= 0f) {
                shockT = 0.11f
                fx.aftershock(s.boss.x, s.boss.y)
            }
        }
    }

    private fun drawFlight(c: Canvas, vp: Viewport, back: Backdrop, s: GameSim) {
        val dx = fx.shakeX
        val dy = fx.shakeY
        back.draw(c, field.shiftFor(s))
        c.save()
        c.translate(dx, dy)
        // Draw the sliver of time the fixed-step simulation has not consumed yet.
        val lead = if (screen == Screen.PLAY && !s.paused) accumulator.coerceIn(0f, Tuning.DT) else 0f
        field.draw(c, s, flightT, lead, store.settings.reducedMotion)
        fx.draw(c, kit.sprites)
        fx.drawPopups(c, kit.type)
        c.restore()
        if (fx.flash > 0f && !fx.reducedMotion) {
            kit.fill.shader = null
            kit.fill.color = Ink.CREAM.withAlpha(fx.flash * 0.5f)
            c.drawRect(vp.left, vp.top, vp.right, vp.bottom, kit.fill)
        }
        if (screen == Screen.PLAY || screen == Screen.PAUSE) hud.draw(c, s, store.best, controls, flightT, store.settings.reducedMotion)
    }

    // ---- sim events ----

    private fun drainEvents(s: GameSim) {
        val q = s.events
        if (q.size == 0) return
        fx.onEvents(q, s.stageW)
        for (i in 0 until q.size) {
            val type = q.type(i)
            sound(type, q.value(i), q.detail(i), (q.x(i) / s.stageW * 2f - 1f) * 0.7f)
            react(s, type, q.value(i), q.detail(i))
        }
        q.clear()
        when (s.mode) {
            SimMode.CLEAR -> finishSector(s)
            SimMode.GAME_OVER -> {
                newBest = store.offerBest(s.score)
                go(Screen.GAME_OVER)
            }
            SimMode.WIN -> {
                store.offerSectorBest(s.sector, s.sectorStats.score)
                newBest = store.offerBest(s.score)
                store.saveCheckpoint(null)
                go(Screen.VICTORY)
            }
            else -> Unit
        }
    }

    private fun finishSector(s: GameSim) {
        newSectorBest = store.offerSectorBest(s.sector, s.sectorStats.score)
        store.offerBest(s.score)
        store.unlock(s.sector + 1)
        store.saveCheckpoint(s.checkpoint)
        go(Screen.CLEAR)
    }

    private fun react(s: GameSim, type: EventType, value: Int, detail: Int) {
        when (type) {
            EventType.WAVE_START -> {
                store.saveCheckpoint(s.checkpoint)
                hud.onEncounter(s)
                if (screen == Screen.PLAY) chooseMusic()
            }
            EventType.CRATE -> hud.toast(if (value > Tuning.PICKUP_SCORE) "OVERSTOCKED" else Content.weapons[detail], Ink.TEAL_LIGHT)
            EventType.RATIONS -> hud.toast("RATIONS · MISSILE +1", Ink.ORANGE)
            EventType.EXTRA_LIFE -> hud.toast("EXTRA LIFE", Ink.GOLD)
            EventType.DEATH -> {
                haptics.buzz(130, 210)
                slow(0.32f, 0.3f)
            }
            EventType.MISSILE_BLAST -> haptics.buzz(28, 110)
            EventType.BOSS_ENRAGE -> haptics.buzz(60, 140)
            EventType.BOSS_DOWN -> {
                haptics.buzz(320, 255)
                slow(0.7f, 0.35f)
                hud.toast("COMMANDER DOWN · SHIP REPAIRED", Ink.GOLD)
                audio?.playMusic(null)
                store.unlock(s.sector + 1)
                store.saveCheckpoint(s.checkpoint, updateSectorStart = false)
            }
            else -> Unit
        }
    }

    private fun slow(seconds: Float, scale: Float) {
        if (store.settings.reducedMotion) return
        slowT = seconds
        slowScale = scale
    }

    private fun sound(type: EventType, value: Int, detail: Int, pan: Float) {
        val a = audio ?: return
        when (type) {
            EventType.SHOT -> a.play(Sfx.shots[value], pan * 0.5f)
            EventType.MISSILE -> a.play(Sfx.MISSILE_LAUNCH, pan)
            EventType.BULLET_HIT -> a.play(Sfx.HIT, pan)
            EventType.BOSS_HIT -> if (value == 1) a.play(Sfx.HIT, pan, 0.75f)
            EventType.BIRD_DOWN -> a.play(Sfx.BIRD_POP, pan, 1.12f - 0.12f * detail)
            EventType.BIRD_DIVE -> a.play(Sfx.BIRD_DIVE, pan)
            EventType.EGG_SPLAT -> a.play(Sfx.EGG_SPLAT, pan)
            EventType.MISSILE_BLAST -> a.play(Sfx.MISSILE_BLAST, pan)
            EventType.CRATE -> a.play(Sfx.CRATE, pan)
            EventType.RATIONS -> a.play(Sfx.RATIONS, pan)
            EventType.EXTRA_LIFE -> a.play(Sfx.EXTRA_LIFE)
            EventType.DEATH -> a.play(Sfx.PLAYER_DEATH, pan)
            EventType.BOSS_SPAWN -> a.play(Sfx.BOSS_ARRIVES)
            EventType.BOSS_WARN -> a.play(Sfx.BOSS_WARNING, pan)
            EventType.BOSS_SPECIAL -> a.play(Sfx.BOSS_ATTACK, pan, if (detail == Special.CHARGE.ordinal) 0.7f else 1f)
            EventType.BOSS_DOWN -> a.play(Sfx.BOSS_DOWN)
            EventType.SECTOR_CLEAR -> a.play(Sfx.SECTOR_CLEAR)
            EventType.GAME_OVER -> a.play(Sfx.GAME_OVER)
            EventType.WIN -> a.play(Sfx.VICTORY)
            else -> Unit
        }
    }

    // ---- input ----

    fun touch(e: MotionEvent) {
        val vp = viewport ?: return
        padInUse = false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                down(e.getPointerId(i), vp.toStageX(e.getX(i)), vp.toStageY(e.getY(i)))
            }
            MotionEvent.ACTION_MOVE -> for (i in 0 until e.pointerCount) {
                val x = vp.toStageX(e.getX(i))
                val y = vp.toStageY(e.getY(i))
                val s = sim
                if (screen == Screen.PLAY && s != null) controls.move(e.getPointerId(i), x, y, s)
                else menu?.touchMove(e.getPointerId(i), x, y)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val i = e.actionIndex
                val s = sim
                if (screen == Screen.PLAY && s != null) {
                    controls.up(e.getPointerId(i), vp.toStageX(e.getX(i)), vp.toStageY(e.getY(i)), s)
                } else menu?.touchUp(e.getPointerId(i))
            }
            MotionEvent.ACTION_CANCEL -> {
                controls.releaseAll(sim)
                menu?.cancelTouch()
            }
        }
    }

    private fun down(id: Int, x: Float, y: Float) {
        val s = sim
        if (screen == Screen.PLAY && s != null) controls.down(id, x, y, s) else menu?.touchDown(id, x, y)
    }

    /** Returns true when the key means something to the game. */
    fun key(code: Int, pressed: Boolean, repeat: Boolean = false): Boolean {
        if (!pad.handles(code)) return false
        padInUse = true
        var action = pad.key(code, pressed)
        if (!pressed) return true
        if (screen == Screen.PLAY) {
            if (repeat) return true
            if (action == PadInput.Action.MISSILE) sim?.launchMissile()
            if (action == PadInput.Action.PAUSE) pause()
            return true
        }
        if (code == KeyEvent.KEYCODE_BUTTON_B) action = PadInput.Action.BACK
        if (repeat && action == PadInput.Action.CONFIRM) return true
        menu?.pad(action)
        return true
    }

    fun motion(e: MotionEvent): Boolean {
        if (!pad.isStick(e)) return false
        val step = pad.motion(e)
        if (step != PadInput.Action.NONE) padInUse = true
        if (screen != Screen.PLAY && step != PadInput.Action.NONE) menu?.pad(step)
        return true
    }

    fun release() {
        closeMenu()
        backdrop?.recycle()
        backdrop = null
        if (viewport != null) kit.recycle()
        sprites?.recycle()
        sprites = null
        viewport = null
    }

    private companion object {
        /** The title borrows the last sector's sunrise. */
        const val TITLE_SKY = 7
    }
}
