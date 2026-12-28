package com.ds4cc.cluckhorizon.sim

/** The whole campaign as data: weapons, birds, commanders, sectors and formations. */

enum class Pattern { STRAIGHT, VEE, SWOOP, DIVE, RING, COLUMNS, BELT, PINCER, ORBIT, SERPENTINE }

class EnemyType(
    val name: String,
    val hp: Int,
    val speed: Float,
    val score: Int,
    val halfW: Float,
    val halfH: Float,
)

/**
 * One formation. [mix] lists enemy types, assigned per row (or mirrored outward from the centre in
 * single-row formations). [diveEvery] > 0 lets birds peel off even outside [Pattern.DIVE].
 */
class WaveDef(
    val name: String,
    val pattern: Pattern,
    val rows: Int,
    val cols: Int,
    val extraHp: Int,
    val eggEvery: Float,
    val diveEvery: Float,
    val mix: IntArray,
)

enum class Special { RADIAL, SWEEP, SPIRAL, CHARGE, SUMMON }

class BossDef(
    val name: String,
    val hp: Int,
    /** Side eggs per aimed volley: the volley has 2 * fan + 1 eggs. */
    val fan: Int,
    val volleyEvery: Float,
    /** Special attacks, cycled in order. Each one is telegraphed first. */
    val specials: List<Special>,
    val specialEvery: Float,
    val burst: Int,
    val drift: Float,
    val range: Float,
    val minions: Int = 0,
    /** Charges shed embers sideways on the way down. */
    val embers: Boolean = false,
)

class SectorDef(
    val name: String,
    val subtitle: String,
    val joke: String,
    val eggSpeed: Float,
    /** Bruisers lay a fan of eggs instead of one. */
    val bruiserFan: Boolean,
    val startWeapon: Int,
    val waves: List<WaveDef>,
    val boss: BossDef,
)

object Content {
    const val FLOCKBIRD = 0
    const val GLIDER = 1
    const val BRUISER = 2

    val weapons = listOf("SOUP LASER", "SPATULA SPREAD", "WHISK BARRAGE", "LADLE STORM")

    val enemies = listOf(
        EnemyType("FLOCKBIRD", hp = 2, speed = 1f, score = 100, halfW = 23f, halfH = 19f),
        EnemyType("FLOCKBIRD GLIDER", hp = 2, speed = 1.15f, score = 125, halfW = 30f, halfH = 17f),
        EnemyType("FLOCKBIRD BRUISER", hp = 3, speed = 0.85f, score = 175, halfW = 26f, halfH = 22f),
    )

    const val DEBRIS_HP = 3
    const val DEBRIS_SCORE = 60
    const val DEBRIS_HALF = 24f

    private val birds = intArrayOf(FLOCKBIRD)
    private val gliders = intArrayOf(GLIDER)
    private val birdsAndGliders = intArrayOf(FLOCKBIRD, GLIDER)
    private val birdsAndBruisers = intArrayOf(BRUISER, FLOCKBIRD)
    private val glidersAndBruisers = intArrayOf(BRUISER, GLIDER)
    private val everyone = intArrayOf(BRUISER, FLOCKBIRD, GLIDER)

    private fun wave(
        name: String, pattern: Pattern, rows: Int, cols: Int, extraHp: Int,
        eggEvery: Float, mix: IntArray, diveEvery: Float = 0f,
    ) = WaveDef(name, pattern, rows, cols, extraHp, eggEvery, diveEvery, mix)

    val sectors: List<SectorDef> = listOf(
        SectorDef(
            name = "OUTSKIRTS",
            subtitle = "Your package is out for survival.",
            joke = "Courier log: the flock took my route. Rude.",
            eggSpeed = 160f, bruiserFan = false, startWeapon = 0,
            waves = listOf(
                wave("Early birds", Pattern.STRAIGHT, 2, 5, 0, 2.3f, birds),
                wave("Rush-hour roost", Pattern.PINCER, 2, 6, 0, 2.0f, birds),
                wave("Side-order swoop", Pattern.SWOOP, 1, 9, 0, 1.7f, birdsAndGliders),
                wave("Roundabout regulars", Pattern.ORBIT, 2, 6, 0, 1.6f, birdsAndGliders),
                wave("Crate expectations", Pattern.VEE, 1, 11, 0, 1.5f, birdsAndBruisers),
            ),
            boss = BossDef(
                "MOTHER GOOSE", hp = 165, fan = 1, volleyEvery = 2.5f,
                specials = listOf(Special.RADIAL, Special.SWEEP), specialEvery = 5.2f,
                burst = 10, drift = 0.6f, range = 230f,
            ),
        ),
        SectorDef(
            name = "FEATHER BELT",
            subtitle = "Please mind the moulting.",
            joke = "Courier log: eggs again. Sending them the invoice.",
            eggSpeed = 168f, bruiserFan = false, startWeapon = 1,
            waves = listOf(
                wave("Morning commuters", Pattern.SERPENTINE, 2, 7, 1, 1.5f, birdsAndGliders),
                wave("Ring for service", Pattern.RING, 1, 13, 1, 1.4f, birdsAndGliders),
                wave("Express delivery", Pattern.DIVE, 2, 7, 1, 1.5f, birds),
                wave("Fragile, this way up", Pattern.BELT, 2, 8, 0, 9f, birds),
                wave("The noodle route", Pattern.COLUMNS, 4, 4, 1, 1.3f, gliders),
            ),
            boss = BossDef(
                "CARGO GANDER", hp = 220, fan = 1, volleyEvery = 2.3f,
                specials = listOf(Special.RADIAL), specialEvery = 3.7f,
                burst = 14, drift = 0.65f, range = 180f,
            ),
        ),
        SectorDef(
            name = "STATIC FIELDS",
            subtitle = "Reception poor. Reception hostile.",
            joke = "Courier log: static ate my radio. The honking remains.",
            eggSpeed = 175f, bruiserFan = false, startWeapon = 1,
            waves = listOf(
                wave("Return to sender", Pattern.PINCER, 2, 8, 1, 1.35f, birdsAndBruisers),
                wave("Dropped calls", Pattern.DIVE, 3, 6, 1, 1.4f, birdsAndGliders),
                wave("Soup turbulence", Pattern.SWOOP, 2, 8, 1, 1.3f, gliders),
                wave("Goose crossing", Pattern.ORBIT, 3, 6, 1, 1.25f, everyone),
                wave("Interference pattern", Pattern.SERPENTINE, 3, 6, 1, 1.2f, birdsAndGliders, diveEvery = 5f),
            ),
            boss = BossDef(
                "ROOSTER REGENT", hp = 225, fan = 1, volleyEvery = 2.1f,
                specials = listOf(Special.CHARGE, Special.RADIAL), specialEvery = 4.2f,
                burst = 14, drift = 0.8f, range = 240f,
            ),
        ),
        SectorDef(
            name = "THE LONG HAUL",
            subtitle = "Eight hundred parsecs. One rest stop.",
            joke = "Courier log: four sectors in. The meter is running.",
            eggSpeed = 182f, bruiserFan = true, startWeapon = 2,
            waves = listOf(
                wave("Weigh station", Pattern.COLUMNS, 5, 4, 2, 1.15f, birdsAndBruisers),
                wave("Royal roadworks", Pattern.STRAIGHT, 3, 7, 1, 1.2f, everyone, diveEvery = 6f),
                wave("Convoy of inconvenience", Pattern.VEE, 1, 15, 2, 1.1f, birdsAndGliders, diveEvery = 5f),
                wave("Double booked", Pattern.PINCER, 3, 6, 2, 1.15f, glidersAndBruisers),
                wave("Overtime flock", Pattern.DIVE, 3, 7, 2, 1.2f, birdsAndGliders),
            ),
            boss = BossDef(
                "HONK ENGINE", hp = 270, fan = 2, volleyEvery = 2.2f,
                specials = listOf(Special.SUMMON, Special.SWEEP), specialEvery = 4.2f,
                burst = 14, drift = 0.55f, range = 230f, minions = 4,
            ),
        ),
        SectorDef(
            name = "STORM FRONT",
            subtitle = "Scattered showers, mostly eggs.",
            joke = "Courier log: storm front. Package stays dry. I do not.",
            eggSpeed = 189f, bruiserFan = true, startWeapon = 2,
            waves = listOf(
                wave("Scattered feathers", Pattern.DIVE, 3, 7, 2, 1.1f, birdsAndGliders),
                wave("Contents may shift", Pattern.BELT, 3, 7, 1, 9f, birds),
                wave("Gravy gravity", Pattern.SWOOP, 3, 7, 2, 1.05f, glidersAndBruisers),
                wave("Spatula spiral", Pattern.RING, 2, 14, 2, 1.0f, birdsAndGliders),
                wave("Headwind, tail feathers", Pattern.SERPENTINE, 3, 7, 2, 1.0f, everyone, diveEvery = 4.5f),
            ),
            boss = BossDef(
                "THE BROILER", hp = 300, fan = 2, volleyEvery = 2.1f,
                specials = listOf(Special.CHARGE, Special.SWEEP, Special.CHARGE, Special.RADIAL), specialEvery = 3.6f,
                burst = 16, drift = 0.8f, range = 250f, embers = true,
            ),
        ),
        SectorDef(
            name = "NIGHT LANE",
            subtitle = "After hours. Still no signature.",
            joke = "Courier log: night lane. Only the owls saw me.",
            eggSpeed = 196f, bruiserFan = true, startWeapon = 3,
            waves = listOf(
                wave("After-hours drop", Pattern.SWOOP, 3, 8, 2, 0.95f, birdsAndGliders),
                wave("Signature required", Pattern.COLUMNS, 5, 5, 2, 0.9f, everyone),
                wave("Priority poultry", Pattern.DIVE, 3, 8, 2, 1.0f, glidersAndBruisers),
                wave("Owls excepted", Pattern.ORBIT, 3, 8, 2, 0.9f, everyone, diveEvery = 4.5f),
                wave("Night shift, no breaks", Pattern.PINCER, 3, 8, 2, 0.9f, everyone, diveEvery = 4f),
            ),
            boss = BossDef(
                "SKY MARSHAL", hp = 310, fan = 2, volleyEvery = 1.9f,
                specials = listOf(Special.SWEEP, Special.RADIAL, Special.SPIRAL), specialEvery = 3.5f,
                burst = 16, drift = 0.95f, range = 260f,
            ),
        ),
        SectorDef(
            name = "LAST DELIVERY",
            subtitle = "One parcel left. It ticks. Probably a clock.",
            joke = "Courier log: last delivery. Signature required: theirs.",
            eggSpeed = 203f, bruiserFan = true, startWeapon = 3,
            waves = listOf(
                wave("Final notice", Pattern.VEE, 1, 19, 3, 0.85f, birdsAndBruisers, diveEvery = 3.6f),
                wave("The whisk express", Pattern.SERPENTINE, 3, 8, 3, 0.85f, everyone, diveEvery = 4f),
                wave("Customs inspection", Pattern.BELT, 4, 7, 2, 9f, birds),
                wave("Palace patrol", Pattern.DIVE, 4, 7, 3, 0.9f, everyone),
                wave("Crown interchange", Pattern.RING, 2, 16, 3, 0.8f, everyone, diveEvery = 4f),
            ),
            boss = BossDef(
                "CONVOY QUEEN", hp = 350, fan = 2, volleyEvery = 1.9f,
                specials = listOf(Special.SUMMON, Special.RADIAL, Special.SWEEP), specialEvery = 3.3f,
                burst = 18, drift = 0.6f, range = 230f, minions = 6,
            ),
        ),
        SectorDef(
            name = "CLUCK HORIZON",
            subtitle = "No signature. No surrender.",
            joke = "Courier log: the horizon itself filed a complaint.",
            eggSpeed = 210f, bruiserFan = true, startWeapon = 3,
            waves = listOf(
                wave("Returns department", Pattern.RING, 2, 17, 4, 0.78f, everyone, diveEvery = 3.6f),
                wave("No forwarding address", Pattern.SWOOP, 3, 9, 4, 0.75f, everyone, diveEvery = 4f),
                wave("Storage fees apply", Pattern.COLUMNS, 6, 5, 4, 0.72f, everyone),
                wave("Everyone's supervisor", Pattern.STRAIGHT, 4, 8, 4, 0.72f, everyone, diveEvery = 3.2f),
                wave("Final delivery", Pattern.DIVE, 4, 8, 4, 0.72f, everyone),
            ),
            boss = BossDef(
                "DISPATCHER PRIME", hp = 440, fan = 2, volleyEvery = 1.8f,
                specials = listOf(Special.CHARGE, Special.SUMMON, Special.SPIRAL, Special.RADIAL, Special.SWEEP),
                specialEvery = 3.0f, burst = 18, drift = 0.85f, range = 260f, minions = 5, embers = true,
            ),
        ),
    )

    /** Formations plus the commander. */
    fun encountersIn(sector: Int): Int = sectors[sector].waves.size + 1
}
