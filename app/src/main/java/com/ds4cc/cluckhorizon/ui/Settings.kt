package com.ds4cc.cluckhorizon.ui

data class Settings(
    /** Volumes run 0..10. */
    val music: Int = 6,
    val effects: Int = 8,
    val stick: Boolean = false,
    val alwaysFire: Boolean = true,
    val haptics: Boolean = true,
    val reducedMotion: Boolean = false,
    val leftHanded: Boolean = false,
)
