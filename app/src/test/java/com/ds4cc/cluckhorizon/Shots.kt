package com.ds4cc.cluckhorizon

import android.graphics.Bitmap
import java.io.File
import java.io.FileOutputStream

/** Writes a PNG when the build runs with `-Dcluck.shots=<dir>`; otherwise does nothing. */
fun saveShot(name: String, bitmap: Bitmap) {
    val dir = System.getProperty("cluck.shots").orEmpty()
    if (dir.isEmpty()) return
    File(dir).mkdirs()
    FileOutputStream(File(dir, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
}
