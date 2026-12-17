package com.tunisianprayertimes.quran

/**
 * Page 603 (al-Ikhlas, al-Falaq and an-Nas, under their headings and basmalas) as the vector book's rows take it
 * (vectorRowsPage): each unit, what it is, its verse, its printed line and its ink's box, in the frame of the vector
 * page's raster, and the lines' baselines. Made from the book quran_vector carries (VectorRowsFixtureTest); the rows'
 * tests read it without the book. Nothing of it is drawn.
 */
internal class QuranRowsFixture(
    override val width: Int,
    override val height: Int,
    override val units: List<RowUnit>,
    private val baselines: Map<Int, Float>,
) : QuranRowsPage {
    override fun baseline(line: Int): Float? = baselines[line]

    /** A unit as the vector page's rows have it, without its drawings. */
    class RowUnit(
        override val kind: QuranUnitKind,
        override val surah: Int,
        override val ayah: Int,
        override val line: Int,
        override val tied: Boolean,
        override val drawn: Boolean,
        override val left: Int,
        override val top: Int,
        override val right: Int,
        override val bottom: Int,
    ) : QuranRowUnit

    companion object {
        const val RESOURCE = "quran-rows/page_603.tsv"

        /** The page read from its resource. */
        fun page603(): QuranRowsFixture =
            parse(checkNotNull(QuranRowsFixture::class.java.classLoader?.getResourceAsStream(RESOURCE)) { "no $RESOURCE" }
                .use { it.readBytes().decodeToString() })

        /**
         * [page] as text, a line each: "page", its width and height; "baseline", a line and where its words sit; then
         * each unit: its kind, surah, verse, line, tied and drawn (1 or 0), left, top, right, bottom.
         */
        fun write(page: QuranRowsPage): String = buildString {
            append("page\t${page.width}\t${page.height}\n")
            for (line in page.units.map { it.line }.filter { it >= 0 }.toSortedSet()) {
                page.baseline(line)?.let { append("baseline\t$line\t$it\n") }
            }
            for (u in page.units) {
                append(listOf(u.kind.name, u.surah, u.ayah, u.line, if (u.tied) 1 else 0, if (u.drawn) 1 else 0, u.left, u.top, u.right, u.bottom)
                    .joinToString("\t"))
                append('\n')
            }
        }

        fun parse(text: String): QuranRowsFixture {
            val rows = text.lines().filter { it.isNotBlank() }.map { it.split('\t') }
            val head = rows.first()
            require(head[0] == "page") { "not a page of rows" }
            val baselines = rows.filter { it[0] == "baseline" }.associate { it[1].toInt() to it[2].toFloat() }
            val units = rows.drop(1).filter { it[0] != "baseline" }.map { c ->
                RowUnit(
                    QuranUnitKind.valueOf(c[0]), c[1].toInt(), c[2].toInt(), c[3].toInt(), c[4] == "1", c[5] == "1",
                    c[6].toInt(), c[7].toInt(), c[8].toInt(), c[9].toInt(),
                )
            }
            return QuranRowsFixture(head[1].toInt(), head[2].toInt(), units, baselines)
        }
    }
}
