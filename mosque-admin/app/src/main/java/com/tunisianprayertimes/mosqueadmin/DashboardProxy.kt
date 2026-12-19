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

/** Serves the shared dashboard assets locally and keeps the TV's paired key out of JavaScript. */
internal class DashboardProxy(
    private val connection: ScreenConnection, private val key: String, private val assets: AssetManager,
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
        return try {
            connection.request(key, request.method, request.path, query, request.body, request.headers["content-type"])
        } catch (_: Exception) {
            HttpResponse.json(502, """{"error":"تعذّر الاتصال بتلفاز المسجد"}""")
        }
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
        val PAGE = Regex("""/|/(app\.js|formula\.js|style\.css|views/[a-z0-9-]+\.js|fonts/[a-z-]+\.ttf)""")
    }
}
