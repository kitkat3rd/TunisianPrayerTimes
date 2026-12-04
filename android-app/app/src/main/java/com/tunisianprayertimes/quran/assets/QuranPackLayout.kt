package com.tunisianprayertimes.quran.assets

import android.content.Context
import org.json.JSONObject
import java.io.FileNotFoundException

/** One file of a pack, at the same relative path as a bundled asset (e.g. quran/audio/hosary/001.mp3). */
data class QuranPackFile(val path: String, val bytes: Long, val sha256: String? = null)

/** The zip the quran-cdn Worker serves for a pack; its key is content-addressed and never reused. */
data class QuranPackArchive(val key: String, val bytes: Long, val sha256: String)

/**
 * Media the base app does not carry. Every install can download a pack's archive from the
 * quran-cdn Worker; Google Play also delivers [Delivery.Play] packs to Play installs.
 */
data class QuranPack(
    val name: String,
    val kind: Kind,
    val delivery: Delivery,
    /** For recitations: whose, and which consecutive chapters. */
    val reciterId: String?,
    val surahs: IntRange?,
    val bytes: Long,
    val archive: QuranPackArchive,
    val files: List<QuranPackFile>,
    val cdnPublished: Boolean = true,
) {
    val tafsirBookId: String?
        get() = if (kind == Kind.Tafsir && name.startsWith(TAFSIR_PREFIX)) name.removePrefix(TAFSIR_PREFIX) else null

    /**
     * Pages: the page scans. Book: the mushaf in the print's own type (quran/book: its fonts, plates and page layouts).
     * Vector: the print drawn in vectors (quran/vector: its shared drawings, one file a page, and the verses' places on
     * its pages). Each holds the Quran's pages alone, no appendix. Audio: a recitation's chapters.
     */
    enum class Kind { Pages, Book, Vector, Audio, Tafsir }

    enum class Delivery {
        /** Available through Play Asset Delivery on Play installs, and through the CDN when published. */
        Play,
        /** Only the quran-cdn Worker serves it, on Play installs too. */
        Cdn,
    }

    companion object {
        const val TAFSIR_PREFIX = "quran_tafsir_"
    }
}

/** quran/packs.json, written by scripts/quran_assets.py layout. */
class QuranPackLayout(
    /** Base URL of the quran-cdn Worker, ending with a slash. */
    val cdn: String,
    val packs: List<QuranPack>,
) {
    private val byPath = packs.flatMap { pack -> pack.files.map { it.path to pack } }.toMap()

    val pages: QuranPack? = packs.firstOrNull { it.kind == QuranPack.Kind.Pages }

    val book: QuranPack? = packs.firstOrNull { it.kind == QuranPack.Kind.Book }

    val vector: QuranPack? = packs.firstOrNull { it.kind == QuranPack.Kind.Vector }

    val tafsirPacks: List<QuranPack> = packs.filter { it.kind == QuranPack.Kind.Tafsir }

    fun tafsir(bookId: String): QuranPack? = tafsirPacks.firstOrNull { it.tafsirBookId == bookId }

    /** The same layout limited to the packs Google Play delivers. */
    fun playPacks(): QuranPackLayout = QuranPackLayout(cdn, packs.filter { it.delivery == QuranPack.Delivery.Play })

    fun packOf(assetPath: String): QuranPack? = byPath[assetPath]

    fun audioPacks(reciterId: String): List<QuranPack> = packs.filter { it.kind == QuranPack.Kind.Audio && it.reciterId == reciterId }

    /** The packs holding chapters [surahs] of [reciterId]'s recitation, in order. */
    fun audioPacks(reciterId: String, surahs: IntRange): List<QuranPack> =
        audioPacks(reciterId).filter { pack -> pack.surahs?.let { it.first <= surahs.last && surahs.first <= it.last } == true }

    fun archiveUrl(pack: QuranPack): String = cdn + pack.archive.key

    companion object {
        const val ASSET = "quran/packs.json"
        val tafsirTitles: Map<String, String> = mapOf(
            "muyassar" to "التفسير الميسّر",
            "mukhtasar" to "المختصر في تفسير القرآن الكريم",
            "gharib" to "الميسّر في غريب القرآن الكريم",
            "juzayy" to "التسهيل لعلوم التنزيل",
            "ashur" to "التحرير والتنوير",
        )

        fun tafsirAsset(bookId: String): String {
            require(bookId in tafsirTitles) { "Unknown tafsir book $bookId" }
            return "quran/tafsir/$bookId.db"
        }

        @Volatile private var cached: Result<QuranPackLayout?>? = null

        /** Null when this build carries every Quran file itself (no packs.json). Call on IO. */
        fun load(context: Context): QuranPackLayout? = (cached ?: synchronized(this) {
            cached ?: runCatching {
                try {
                    parse(context.assets.open(ASSET).bufferedReader().use { it.readText() })
                } catch (_: FileNotFoundException) {
                    null
                }
            }.also { cached = it }
        }).getOrThrow()

        fun parse(json: String): QuranPackLayout {
            val source = JSONObject(json)
            require(source.getInt("version") == 1) { "Unknown Quran pack layout" }
            val cdn = source.getString("cdn").let { if (it.endsWith('/')) it else "$it/" }
            require(cdn.startsWith("https://") || cdn.startsWith("http://")) { "Invalid Quran CDN" }
            val items = source.getJSONArray("packs")
            val packs = List(items.length()) { index ->
                val item = items.getJSONObject(index)
                val archive = item.getJSONObject("archive")
                val files = item.getJSONArray("files")
                val range = item.optJSONArray("surahs")
                QuranPack(
                    name = item.getString("name"),
                    kind = when (val kind = item.getString("kind")) {
                        "pages" -> QuranPack.Kind.Pages
                        "book" -> QuranPack.Kind.Book
                        "vector" -> QuranPack.Kind.Vector
                        "audio" -> QuranPack.Kind.Audio
                        "tafsir" -> QuranPack.Kind.Tafsir
                        else -> error("Unknown Quran pack kind $kind")
                    },
                    delivery = when (val delivery = item.optString("delivery", "play")) {
                        "play" -> QuranPack.Delivery.Play
                        "cdn" -> QuranPack.Delivery.Cdn
                        else -> error("Unknown Quran pack delivery $delivery")
                    },
                    reciterId = item.optString("reciterId").takeIf { it.isNotEmpty() },
                    surahs = range?.let { it.getInt(0)..it.getInt(1) },
                    bytes = item.getLong("bytes"),
                    archive = QuranPackArchive(archive.getString("key"), archive.getLong("bytes"), archive.getString("sha256")),
                    files = List(files.length()) {
                        val file = files.getJSONObject(it)
                        QuranPackFile(file.getString("path"), file.getLong("bytes"), file.optString("sha256").takeIf(String::isNotEmpty))
                    },
                    cdnPublished = item.optBoolean("cdnPublished", true),
                )
            }
            packs.forEach { pack ->
                require(pack.name.matches(PACK_NAME)) { "Invalid Quran pack name ${pack.name}" }
                require(pack.archive.key.matches(ARCHIVE_KEY)) { "Invalid Quran pack archive ${pack.archive.key}" }
                require(pack.files.isNotEmpty() && pack.files.all { it.path.startsWith("quran/") && ".." !in it.path.split('/') }) {
                    "Invalid Quran pack files in ${pack.name}"
                }
                require((pack.kind == QuranPack.Kind.Audio) == (pack.reciterId != null && pack.surahs != null)) {
                    "Quran pack ${pack.name} does not say which recitation it holds"
                }
                require(pack.kind != QuranPack.Kind.Book || pack.files.all { it.path.startsWith("quran/book/") }) {
                    "Quran pack ${pack.name} holds files that are not the book's"
                }
                require(pack.kind != QuranPack.Kind.Vector || pack.files.all { it.path.startsWith("quran/vector/") }) {
                    "Quran pack ${pack.name} holds files that are not the vector book's"
                }
                if (pack.kind == QuranPack.Kind.Tafsir) {
                    val database = pack.files.singleOrNull()
                    val id = requireNotNull(pack.tafsirBookId) { "Invalid tafsir pack name ${pack.name}" }
                    require(database?.path == tafsirAsset(id) && database.sha256?.matches(SHA256) == true &&
                        database.bytes > 0 && pack.bytes == database.bytes && pack.archive.bytes > 0 &&
                        pack.archive.sha256.matches(SHA256) &&
                        pack.archive.key == "v1/packs/${pack.name}-${pack.archive.sha256.take(12)}.zip" &&
                        pack.reciterId == null && pack.surahs == null) { "Invalid tafsir pack ${pack.name}" }
                } else {
                    require(!pack.name.startsWith(QuranPack.TAFSIR_PREFIX) && pack.files.none { it.path.startsWith("quran/tafsir/") }) {
                        "Tafsir asset or reserved name in ${pack.name}"
                    }
                }
            }
            require(packs.map { it.name }.toSet().size == packs.size) { "Duplicate Quran pack names" }
            return QuranPackLayout(cdn, packs)
        }

        private val PACK_NAME = Regex("[a-z][a-z0-9_]*")
        private val SHA256 = Regex("[0-9a-f]{64}")
        private val ARCHIVE_KEY = Regex("v1/packs/[a-z][a-z0-9_]*-[0-9a-f]{12}\\.zip")
    }
}
