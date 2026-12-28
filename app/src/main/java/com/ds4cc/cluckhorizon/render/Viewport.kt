package com.ds4cc.cluckhorizon.render

import android.graphics.Canvas
import com.ds4cc.cluckhorizon.sim.Tuning
import kotlin.math.min

/**
 * Maps the 540-unit-high logical stage onto the real screen. The stage is centred; whatever the
 * screen has beyond it is still drawable, so [left]..[right] and [top]..[bottom] can exceed the stage.
 *
 * @param fixedStageW keeps an ongoing flight's stage width when the window changes shape
 */
class Viewport(
    val widthPx: Int,
    val heightPx: Int,
    private val density: Float,
    insetLeft: Int = 0,
    insetTop: Int = 0,
    insetRight: Int = 0,
    insetBottom: Int = 0,
    fixedStageW: Float? = null,
) {
    val stageW = fixedStageW
        ?: (Tuning.STAGE_H * widthPx / heightPx).coerceIn(Tuning.MIN_STAGE_W, Tuning.MAX_STAGE_W)
    val scale = min(widthPx / stageW, heightPx / Tuning.STAGE_H)
    val offsetX = (widthPx - stageW * scale) / 2f
    val offsetY = (heightPx - Tuning.STAGE_H * scale) / 2f

    val left = -offsetX / scale
    val top = -offsetY / scale
    val right = stageW - left
    val bottom = Tuning.STAGE_H - top
    val width get() = right - left
    val height get() = bottom - top
    val centreX get() = stageW / 2f
    val centreY get() = Tuning.STAGE_H / 2f

    /** Bounds clear of display cutouts and system bars. */
    val safeLeft = left + insetLeft / scale
    val safeTop = top + insetTop / scale
    val safeRight = right - insetRight / scale
    val safeBottom = bottom - insetBottom / scale

    /** Density-independent pixels expressed in stage units, for touch targets. */
    fun dp(value: Float) = value * density / scale

    fun toStageX(px: Float) = (px - offsetX) / scale
    fun toStageY(px: Float) = (px - offsetY) / scale

    fun apply(canvas: Canvas) {
        canvas.translate(offsetX, offsetY)
        canvas.scale(scale, scale)
    }
}
