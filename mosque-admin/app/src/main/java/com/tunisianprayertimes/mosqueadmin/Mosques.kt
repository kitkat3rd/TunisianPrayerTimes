package com.tunisianprayertimes.mosqueadmin

/** A mosque as the admin sees it: the TVs that share its id, or one TV alone before it has one. */
internal data class MosqueGroup(val key: String, val screens: List<SavedScreen>) {
    /** The mosque's name; «مسجد دون اسم» once a TV knows its place but not its name. */
    val title: String
        get() = screens.firstNotNullOfOrNull { it.mosqueName.takeIf(String::isNotBlank) }
            ?: if (place.isNotEmpty()) "مسجد دون اسم" else screens.first().name

    val place: String get() = screens.firstNotNullOfOrNull { it.place.takeIf(String::isNotBlank) }.orEmpty()

    /** True once the mosque has an id its TVs share, so a new TV can join it. */
    val joinable: Boolean get() = !key.startsWith("tv:")

    /** A TV's label, or «التلفاز 2» by its place in the list. */
    fun labelOf(screen: SavedScreen): String =
        screen.label.ifBlank { "التلفاز ${screens.indexOfFirst { it.pin == screen.pin } + 1}" }

    /** The next default label, for a TV that joins this mosque. */
    val nextLabel: String get() = "التلفاز ${screens.size + 1}"

    val countText: String get() = tvCount(screens.size)
}

/** The phone's TVs by mosque, by name. */
internal fun mosquesOf(screens: List<SavedScreen>): List<MosqueGroup> =
    screens.groupBy(SavedScreen::mosqueKey)
        .map { (key, tvs) -> MosqueGroup(key, tvs.sortedWith(compareBy({ it.label.isBlank() }, { it.label }, { it.pin }))) }
        .sortedBy(MosqueGroup::title)

/** «تلفاز واحد», «تلفازان», «3 تلفازات», «11 تلفازًا». */
internal fun tvCount(count: Int): String = when {
    count <= 1 -> "تلفاز واحد"
    count == 2 -> "تلفازان"
    count in 3..10 -> "$count تلفازات"
    else -> "$count تلفازًا"
}
