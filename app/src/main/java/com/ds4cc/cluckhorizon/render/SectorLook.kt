package com.ds4cc.cluckhorizon.render

enum class Mote { NONE, FEATHER, SPARK, LANE, RAIN, PARCEL, EMBER }

/** Colours and scenery for one sector. All skies stay dark so eggs always read. */
class SectorLook(
    val skyTop: Int,
    val skyBottom: Int,
    val nebulaA: Int,
    val nebulaB: Int,
    val planetLight: Int,
    val planetDark: Int,
    val accent: Int,
    val planetX: Float,
    val planetY: Float,
    val planetR: Float,
    val ring: Boolean,
    val surface: Surface,
    val mote: Mote,
) {
    enum class Surface { BANDS, CRATERS, STORM, CITY, HORIZON }

    companion object {
        private fun c(rgb: Int) = rgb or 0xFF000000.toInt()

        /** planetX is a fraction of the visible width, planetY of the visible height. */
        val all = listOf(
            // Outskirts: home teal, ringed depot world.
            SectorLook(c(0x02100F), c(0x07323A), c(0x128070), c(0x1B4D7A), c(0x4FD6B4), c(0x0B4A4A), Ink.TEAL,
                0.83f, 0.3f, 118f, true, Surface.BANDS, Mote.NONE),
            // Feather Belt: warm plum with drifting down.
            SectorLook(c(0x160A1C), c(0x3A1B38), c(0xB3566B), c(0x6A3D86), c(0xF2A98A), c(0x6B2C4A), c(0xFF9FB2),
                0.16f, 0.34f, 104f, false, Surface.CRATERS, Mote.FEATHER),
            // Static Fields: electric violet.
            SectorLook(c(0x0A0820), c(0x221B52), c(0x5A46C8), c(0x1F7FA8), c(0x9C8CFF), c(0x2C2470), c(0xB197FC),
                0.76f, 0.4f, 132f, false, Surface.STORM, Mote.SPARK),
            // The Long Haul: navy into dusty amber.
            SectorLook(c(0x050B1C), c(0x33241C), c(0x8A5A22), c(0x24406E), c(0xE8B15A), c(0x5E3413), c(0xFFC269),
                0.24f, 0.28f, 142f, true, Surface.BANDS, Mote.LANE),
            // Storm Front: slate and rust.
            SectorLook(c(0x07131A), c(0x1D343C), c(0x3C6E76), c(0x8A3B2C), c(0x8FB3B8), c(0x20383F), c(0x66D9E8),
                0.8f, 0.24f, 150f, false, Surface.STORM, Mote.RAIN),
            // Night Lane: near black, a crescent and city light.
            SectorLook(c(0x03040F), c(0x141236), c(0x4A1F70), c(0x0F5A7A), c(0xE6EAFF), c(0x15172E), c(0x74C0FC),
                0.18f, 0.27f, 84f, false, Surface.CRATERS, Mote.LANE),
            // Last Delivery: burnt sunset over a city world.
            SectorLook(c(0x1A0710), c(0x4A1C1A), c(0xC2502E), c(0x7A2358), c(0xE27A4E), c(0x4D1526), c(0xFF8787),
                0.8f, 0.36f, 140f, false, Surface.CITY, Mote.PARCEL),
            // Cluck Horizon: the limb of the last world, sunrise behind it.
            SectorLook(c(0x03110F), c(0x0F3B33), c(0xC98A1E), c(0x127A62), c(0xFFD36B), c(0x062A26), Ink.GOLD,
                0.5f, 1.0f, 900f, false, Surface.HORIZON, Mote.EMBER),
        )
    }
}
