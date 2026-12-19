package com.tunisianprayertimes.mosqueadmin

import android.content.res.AssetManager
import com.tunisianprayertimes.tv.remote.Admission
import com.tunisianprayertimes.tv.remote.CompanionProtocol
import com.tunisianprayertimes.tv.remote.DashboardServer
import com.tunisianprayertimes.tv.remote.HttpRequest
import com.tunisianprayertimes.tv.remote.HttpResponse
import com.tunisianprayertimes.tv.remote.RequestHead
import java.io.Closeable
import java.io.IOException
import java.net.InetAddress
import java.net.URLEncoder
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject

/** Another TV of the same mosque, which a save for the whole mosque reaches too. */
internal class OtherTv(val label: String, val connection: ScreenConnection, val key: String)

/**
 * Serves the shared dashboard assets locally and keeps the TV's paired key out of JavaScript. With [others], every
 * save that the TV shown accepts goes to the mosque's other TVs as well; [missed] gets the labels it did not reach.
 */
internal class DashboardProxy(
    private val connection: ScreenConnection, private val key: String, private val assets: AssetManager,
    private val others: List<OtherTv> = emptyList(),
    private val missed: (List<String>) -> Unit = {},
) : Closeable {
    private val session = CompanionProtocol.newSecret()
    private val server = DashboardServer(::admit, ::handle)
    private val port = try {
        // A stable local origin lets the existing editor recover unapplied drafts.
        server.start(18765, InetAddress.getByName("127.0.0.1"))
    } catch (e: Exception) {
        server.stop()
        throw e
    }

    val origin = "http://127.0.0.1:$port"
    fun url(section: String, fontScale: Float): String {
        val setup = if (section == "mosque") "&setup=1" else ""
        return "$origin/?t=$session&companion=1$setup&fontScale=$fontScale#$section"
    }

    private fun admit(head: RequestHead): Admission {
        val api = head.path.startsWith("/api/")
        if ((api || head.path == "/") && !MessageDigest.isEqual(
                head.query["t"].orEmpty().toByteArray(), session.toByteArray(),
            )
        ) return Admission.Reject(HttpResponse.text(403, ""))
        val bytes = when (head.method to head.path) {
            "POST" to "/api/image" -> 15 * 1024 * 1024
            "POST" to "/api/preview", "POST" to "/api/apply" -> 2 * 1024 * 1024
            "POST" to "/api/clock" -> 256
            "POST" to "/api/update", "POST" to "/api/image/delete" -> 0
            else -> if (head.method == "GET" && (api || PAGE.matches(head.path))) 0
                else return Admission.Reject(HttpResponse.text(404, ""))
        }
        return Admission.Accept(bytes)
    }

    private fun handle(request: HttpRequest): HttpResponse {
        if (request.method == "GET" && PAGE.matches(request.path) && !request.path.startsWith("/fonts/")) {
            return page(request.path)
        }
        val query = request.query.filterKeys { it != "t" }.takeIf { it.isNotEmpty() }?.entries?.joinToString("&") {
            "${escape(it.key)}=${escape(it.value)}"
        }
        val spread = others.isNotEmpty() && request.method == "POST" && request.path in SPREAD
        return try {
            val before = if (spread && request.path == "/api/apply") announcements(connection, key) else null
            val response = connection.request(key, request.method, request.path, query, request.body, request.headers["content-type"])
            if (spread && accepted(request.path, response)) {
                missed(others.filterNot { other -> runCatching { spreadTo(other, request, query, before) }.getOrDefault(false) }.map { it.label })
            }
            response
        } catch (_: Exception) {
            HttpResponse.json(502, """{"error":"تعذّر الاتصال بتلفاز المسجد"}""")
        }
    }

    private fun accepted(path: String, response: HttpResponse): Boolean = response.status == 200 &&
        (path != "/api/apply" || runCatching { JSONObject(response.body.decodeToString()).optBoolean("ok") }.getOrDefault(false))

    /**
     * The same save on [other]. The announcements come as the whole list of the TV shown: the other TV gets its own
     * list with only what this save added or removed, so a TV's own announcements (women only, men only) stay.
     */
    private fun spreadTo(other: OtherTv, request: HttpRequest, query: String?, before: JSONArray?): Boolean {
        var body = request.body
        if (request.path == "/api/apply") {
            val change = JSONObject(request.body.decodeToString())
            val after = change.optJSONArray("announcements")
            if (after != null && before != null) {
                val removed = items(before).keys - items(after).keys
                val added = items(after).filterKeys { it !in items(before).keys }.values
                val own = items(announcements(other.connection, other.key))
                change.put("announcements", JSONArray(own.filterKeys { it !in removed }.values + added))
            }
            body = change.toString().encodeToByteArray()
        }
        val response = other.connection.request(other.key, request.method, request.path, query, body, request.headers["content-type"])
        return accepted(request.path, response)
    }

    /** A TV's written announcements, from the settings file its state carries. */
    private fun announcements(link: ScreenConnection, key: String): JSONArray {
        val state = link.request(key, "GET", "/api/state")
        if (state.status != 200) throw IOException("state")
        val file = JSONObject(state.body.decodeToString()).optString("settingsFile").ifBlank { "{}" }
        return JSONObject(file).optJSONArray("announcements") ?: JSONArray()
    }

    /** Announcements by their content, the same whatever the order of their fields. */
    private fun items(list: JSONArray): Map<String, Any> =
        (0 until list.length()).associateBy({ canonical(list.get(it)) }, { list.get(it) })

    private fun canonical(value: Any?): String = when (value) {
        is JSONObject -> value.keys().asSequence().sorted().joinToString(",", "{", "}") { "$it:${canonical(value.get(it))}" }
        is JSONArray -> (0 until value.length()).joinToString(",", "[", "]") { canonical(value.get(it)) }
        is String -> JSONObject.quote(value)
        else -> JSONObject.wrap(value).toString()
    }

    private fun page(path: String): HttpResponse {
        val name = if (path == "/") "index.html" else path.removePrefix("/")
        val type = when (name.substringAfterLast('.')) {
            "html" -> "text/html; charset=utf-8"
            "js" -> "text/javascript; charset=utf-8"
            else -> "text/css; charset=utf-8"
        }
        return try {
            HttpResponse(200, type, assets.open("dashboard/$name").use { it.readBytes() })
        } catch (_: IOException) {
            HttpResponse.text(404, "")
        }
    }

    override fun close() = server.stop()

    private fun escape(part: String) = URLEncoder.encode(part, "UTF-8")

    private companion object {
        /** What a save for the whole mosque repeats on its other TVs. */
        val SPREAD = setOf("/api/apply", "/api/image", "/api/image/delete")
        val PAGE = Regex("""/|/(app\.js|formula\.js|style\.css|views/[a-z0-9-]+\.js|fonts/[a-z-]+\.ttf)""")
    }
}
