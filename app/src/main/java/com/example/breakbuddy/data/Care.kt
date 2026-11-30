package com.example.breakbuddy.data

/**
 * The four care areas of the Care Wheel. Each one is a petal with its own color.
 * [color] is the petal color, [soft] a light version for cards and tiles.
 */
enum class CareArea(val label: String, val color: Long, val soft: Long, val emoji: String) {
    Me("Me", 0xFFF9D66B, 0xFFFFF5D1, "💛"),
    People("My people", 0xFFF79B9B, 0xFFFFE8E8, "🧡"),
    Home("My home", 0xFF84C5F4, 0xFFE6F3FD, "💙"),
    Pets("My pets", 0xFFB8A4F5, 0xFFEFEAFF, "💜");

    /** "Me" is always part of the wheel: you matter too. */
    val alwaysOn: Boolean get() = this == Me
}

/**
 * One small care moment for a break.
 * [icon] is a short key (see ui/components/CareIcons.kt), [repeatEveryMinutes] e.g. 60 = "every 1 h".
 */
data class Mission(
    val id: String,
    val area: CareArea,
    val name: String,
    val icon: String,
    val minutes: Int,
    val repeatEveryMinutes: Int? = null,
    val custom: Boolean = false
) {
    /** "1 min" or "1 min · every 1 h". */
    val detail: String
        get() = "$minutes min" + (repeatEveryMinutes?.let { " · every ${repeatText(it)}" } ?: "")

    companion object {
        fun repeatText(minutes: Int): String = if (minutes % 60 == 0) "${minutes / 60} h" else "$minutes min"
    }
}

/** The 4 built-in suggestions per area (as in the "Fill your Care Wheel" design). */
object CareSuggestions {
    val all: List<Mission> = listOf(
        Mission("me_water", CareArea.Me, "Drink water", "water", 1),
        Mission("me_stretch", CareArea.Me, "Stretch", "stretch", 3),
        Mission("me_read", CareArea.Me, "Read 5 pages", "book", 5),
        Mission("me_snack", CareArea.Me, "Healthy snack", "snack", 5),
        Mission("people_kids", CareArea.People, "Check on the kids", "kids", 3),
        Mission("people_hug", CareArea.People, "Hug someone", "hug", 1),
        Mission("people_call", CareArea.People, "Call family", "call", 10),
        Mission("people_message", CareArea.People, "Message a friend", "chat", 2),
        Mission("home_dishes", CareArea.Home, "Dishes", "dishes", 10),
        Mission("home_laundry", CareArea.Home, "Laundry", "laundry", 15),
        Mission("home_cook", CareArea.Home, "Cook", "cook", 15),
        Mission("home_tidy", CareArea.Home, "Tidy one spot", "tidy", 5),
        Mission("pets_feed", CareArea.Pets, "Feed", "feed", 3),
        Mission("pets_water", CareArea.Pets, "Fresh water", "water", 1, repeatEveryMinutes = 60),
        Mission("pets_play", CareArea.Pets, "Play", "play", 5),
        Mission("pets_walk", CareArea.Pets, "Short walk", "walk", 15)
    )

    fun forArea(area: CareArea): List<Mission> = all.filter { it.area == area }
}

/**
 * The user's Care Wheel choices, saved on the phone.
 * [areas] = who you care for today (Me is always in), [picked] = ids of chosen missions,
 * [custom] = missions the user typed in ("＋ Add your own").
 */
data class CareSetup(
    val areas: Set<CareArea> = setOf(CareArea.Me),
    val picked: Set<String> = emptySet(),
    val custom: List<Mission> = emptyList()
) {
    /** All missions you can pick: suggestions + your own, for the chosen areas. */
    val available: List<Mission>
        get() = (CareSuggestions.all + custom).filter { it.area in activeAreas }

    /** Chosen missions, in area order (Me first). */
    val missions: List<Mission>
        get() = available.filter { it.id in picked }.sortedBy { it.area.ordinal }

    val activeAreas: Set<CareArea> get() = areas + CareArea.Me

    fun pickedIn(area: CareArea): Int = missions.count { it.area == area }

    fun toggleArea(area: CareArea): CareSetup =
        if (area.alwaysOn) this else copy(areas = if (area in areas) areas - area else areas + area)

    fun toggleMission(id: String): CareSetup =
        copy(picked = if (id in picked) picked - id else picked + id)

    /** Adds a typed mission to [area] and picks it. Ignores empty text and duplicates in that area. */
    fun addCustom(name: String, area: CareArea, minutes: Int = 5): CareSetup {
        val clean = name.trim().take(UserSettings.MAX_CUSTOM_LENGTH)
        if (clean.isEmpty()) return this
        if ((CareSuggestions.all + custom).any { it.area == area && it.name.equals(clean, ignoreCase = true) }) return this
        val id = "custom_" + (custom.maxOfOrNull { it.id.removePrefix("custom_").toIntOrNull() ?: 0 } ?: 0).plus(1)
        val mission = Mission(id, area, clean, defaultIcon(area), minutes, custom = true)
        return copy(custom = custom + mission, picked = picked + id, areas = areas + area)
    }

    fun removeCustom(id: String): CareSetup = copy(custom = custom.filterNot { it.id == id }, picked = picked - id)

    companion object {
        fun defaultIcon(area: CareArea): String = when (area) {
            CareArea.Me -> "heart"
            CareArea.People -> "people"
            CareArea.Home -> "home"
            CareArea.Pets -> "paw"
        }

        // ---------- saving as plain text (one custom mission per line) ----------

        fun encodeCustom(list: List<Mission>): String = list.joinToString("\n") { m ->
            listOf(m.id, m.area.name, m.name.replace("|", " ").replace("\n", " "), m.icon, m.minutes, m.repeatEveryMinutes ?: "")
                .joinToString("|")
        }

        fun decodeCustom(text: String?): List<Mission> = text.orEmpty().lines().mapNotNull { line ->
            val p = line.split("|")
            if (p.size < 5) return@mapNotNull null
            val area = CareArea.entries.find { it.name == p[1] } ?: return@mapNotNull null
            Mission(p[0], area, p[2], p[3], p[4].toIntOrNull() ?: 5, p.getOrNull(5)?.toIntOrNull(), custom = true)
        }
    }
}

/** Keyword fallback for "＋ Add your own": guesses the area from words in the text. Unknown → Me. */
object CareSorter {
    private val words: Map<CareArea, List<String>> = mapOf(
        CareArea.Pets to listOf("cat", "dog", "pet", "puppy", "kitten", "litter", "fish", "bird", "hamster", "rabbit", "bunny", "aquarium", "vet", "leash"),
        CareArea.People to listOf("mom", "mum", "dad", "kid", "child", "baby", "son", "daughter", "friend", "family", "partner", "wife", "husband",
            "grandma", "grandpa", "sister", "brother", "call", "text", "message", "hug", "visit", "neighbor", "neighbour"),
        CareArea.Home to listOf("dish", "laundry", "cook", "clean", "tidy", "vacuum", "plant", "trash", "garbage", "bed", "fold", "iron",
            "sweep", "mop", "grocer", "dinner", "lunch", "kitchen", "room", "desk", "fridge", "window", "garden", "bathroom"),
        CareArea.Me to listOf("water", "drink", "stretch", "read", "snack", "breathe", "meditat", "yoga", "nap", "journal", "music",
            "walk", "exercise", "eye", "tea", "coffee", "sun", "air", "pray", "rest")
    )

    fun byKeywords(text: String): CareArea {
        val t = text.lowercase()
        // Pets and people first: "walk the dog" is a pet mission, "call mom" is a people mission.
        return listOf(CareArea.Pets, CareArea.People, CareArea.Home, CareArea.Me)
            .firstOrNull { area -> words.getValue(area).any { it in t } } ?: CareArea.Me
    }
}

/** What Mochi says when a mission in this area is done (bubble + voice). */
val CareArea.affirmation: String
    get() = when (this) {
        CareArea.Me -> "Your body thanks you 🌿"
        CareArea.People -> "You took care of someone you love 💛"
        CareArea.Home -> "Your home feels lighter ✨"
        CareArea.Pets -> "Your pet is happy 🐾"
    }

/** Break log id for a done mission: "care:Pets:Feed" (area + name, so Stats can count per area). */
fun Mission.logId(): String = "care:${area.name}:$name"

/** Care moments per area from a break log's activities ("care:Pets:Feed" = 2 → My pets +2). */
fun careCounts(activities: Map<String, Int>): Map<CareArea, Int> {
    val counts = CareArea.entries.associateWith { 0 }.toMutableMap()
    activities.forEach { (id, n) ->
        val area = id.split(":").takeIf { it.size >= 3 && it[0] == "care" }?.get(1)
            ?.let { name -> CareArea.entries.find { it.name == name } } ?: return@forEach
        counts[area] = counts.getValue(area) + n
    }
    return counts
}
