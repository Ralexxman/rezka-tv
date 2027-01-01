package dev.alaev.rezkatv.rezka

import android.content.Context
import android.os.SystemClock
import android.util.Log
import android.util.LruCache
import dev.alaev.rezkatv.rezka.login.LoginResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.jsoup.Jsoup
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.zip.GZIPInputStream

class NotLoggedInException : IOException("rezka: not logged in")

class RezkaClient private constructor(context: Context, val baseUrl: String) {

    private val cookies = CookieJar(context)
    private val disk = PageCache(File(context.cacheDir, "pages"))
    private val pages = LruCache<String, PageCache.Entry<Page>>(24)
    private val details = LruCache<String, PageCache.Entry<Details>>(30)

    val isLoggedIn get() = cookies.has(LOGIN_COOKIE)

    fun shelfUrl(shelf: Shelf) = resolve(shelf.path)
    fun categoryUrl(category: Category, sort: Sort) = resolve(category.path(sort))
    fun searchUrl(query: String) = resolve("/search/?do=search&subaction=search&q=" + URLEncoder.encode(query, "UTF-8"))

    fun cachedPage(url: String): PageCache.Entry<Page>? =
        pages.get(url) ?: disk.page(url)?.also { pages.put(url, it) }

    fun page(url: String): Page {
        val html = fetch(url)
        val parsed = timed("parse ${path(url)}") {
            if (url.contains("/continue/")) RezkaParser.continueWatching(html, url) else RezkaParser.cards(html, url)
        }
        val page = parsed.nextUrl?.takeIf { parsed.cards.isEmpty() }?.let { page(it) } ?: parsed
        pages.put(url, PageCache.Entry(page, System.currentTimeMillis()))
        disk.putPage(url, page)
        return page
    }

    fun cachedDetails(url: String): PageCache.Entry<Details>? {
        val key = url.substringBefore('#')
        return details.get(key) ?: disk.details(key)?.also { details.put(key, it) }
    }

    fun details(url: String): Details {
        val key = url.substringBefore('#')
        val html = fetch(key)
        val parsed = timed("parse details") { RezkaParser.details(html, key) }
        details.put(key, PageCache.Entry(parsed, System.currentTimeMillis()))
        disk.putDetails(key, parsed)
        return parsed
    }

    fun recentDetails(url: String): Details =
        cachedDetails(url)?.takeIf { it.age() < RECENT_MS }?.value ?: details(url)

    fun streams(d: Details, translator: Translator, episode: Episode?): Streams {
        val params = mutableListOf("id" to d.id, "translator_id" to translator.id)
        if (episode != null) {
            params += listOf("season" to "${episode.season}", "episode" to "${episode.episode}", "action" to "get_stream")
        } else {
            params += listOf(
                "is_camrip" to translator.camrip.flag(), "is_ads" to translator.ads.flag(),
                "is_director" to translator.director.flag(), "action" to "get_movie",
            )
        }
        params += "favs" to d.favs.orEmpty()
        val json = post(ajax("get_cdn_series"), form(params), d.url)
        return StreamParser.streams(StreamParser.response(json))
    }

    fun translatorEpisodes(d: Details, translator: Translator): List<Episode> {
        val params = listOf("id" to d.id, "translator_id" to translator.id, "favs" to d.favs.orEmpty(), "action" to "get_episodes")
        val obj = StreamParser.response(post(ajax("get_cdn_series"), form(params), d.url))
        return RezkaParser.episodes(obj.optString("episodes"))
    }

    fun thumbnails(path: String): List<Tile> {
        val url = resolve(path)
        return StreamParser.thumbnails(request(url, null, null), url)
    }

    fun liveChannels(): List<LiveChannel> = RezkaParser.liveChannels(request(resolve("/live/"), null, null))

    fun liveSchedule(channelId: String): List<LiveProgram> = RezkaParser.liveSchedule(livePage(channelId))

    fun livePage(channelId: String): String = request(resolve("/live/$channelId/"), null, null)

    fun livePost(channelId: String, params: List<Pair<String, String>>): String =
        post(resolve("/live/"), form(params), resolve("/live/$channelId/"))

    fun liveChatTicket(channelId: String, event: String, csrf: String): String {
        val headers = mapOf("Content-Type" to "application/json", "X-CSRF-Token" to csrf)
        val body = JSONObject().put("event", event).toString()
        return request(resolve("/ajax/live-chat/ticket/"), body, resolve("/live/$channelId/"), headers)
    }

    fun saveProgress(d: Details, translatorId: String, episode: Episode?, positionMs: Long, durationMs: Long) {
        val body = Progress.saveForm(d.id, translatorId, episode?.season ?: 0, episode?.episode ?: 0, positionMs, durationMs)
        post(ajax("send_save"), body, d.url)
    }

    fun toggleBookmark(d: Details, folderId: String) {
        favorites(d, listOf("post_id" to d.id, "cat_id" to folderId, "action" to "add_post"))
    }

    fun addBookmarkFolder(d: Details, name: String): BookmarkFolder {
        val obj = favorites(d, listOf("name" to name, "action" to "add_cat"))
        return BookmarkFolder(obj.getString("id"), obj.getString("name"), holds = false)
    }

    private fun favorites(d: Details, params: List<Pair<String, String>>): JSONObject {
        val obj = JSONObject(post(ajax("favorites"), form(params), d.url))
        if (!obj.optBoolean("success")) throw IOException("favorites: " + obj.optString("message"))
        return obj
    }

    fun login(email: String, password: String): LoginResult {
        val body = form(listOf("login_name" to email, "login_password" to password, "login_not_save" to "0"))
        val result = LoginResult.parse(request(resolve("/ajax/login/"), body, baseUrl))
        if (!result.success) return result
        if (!cookies.has(LOGIN_COOKIE)) return LoginResult(false, LoginResult.DEFAULT_ERROR)
        clearCaches()
        return result
    }

    fun clearCaches() {
        pages.evictAll()
        details.evictAll()
        disk.clear()
    }

    fun logout() {
        cookies.clear()
        clearCaches()
    }

    fun exportCookiesToWebView() = cookies.exportToWebView(baseUrl)

    fun importCookiesFromWebView() = cookies.importFromWebView(baseUrl)

    private fun ajax(name: String) = resolve("/ajax/$name/?t=${System.currentTimeMillis()}")

    fun resolve(path: String) = URL(URL(baseUrl), path).toString()

    private fun fetch(url: String): String {
        val html = request(url, null, null)
        if (RezkaParser.isLoginPage(html)) throw NotLoggedInException()
        return html
    }

    private fun post(url: String, body: String, referer: String) = request(url, body, referer)

    private fun request(
        url: String,
        body: String?,
        referer: String?,
        headers: Map<String, String> = emptyMap(),
    ): String = timed("net ${path(url)}") {
        val html = requestOnce(url, body, referer, headers)
        val challenge = if (isSiteUrl(url)) Anubis.challenge(html) else null
        if (challenge == null) {
            html
        } else {
            passAnubis(challenge, url)
            requestOnce(url, body, referer, headers)
        }
    }

    private fun passAnubis(challenge: AnubisChallenge, url: String) {
        val (nonce, hash) = Anubis.solve(challenge.randomData, challenge.difficulty)
        val query = form(
            listOf(
                "id" to challenge.id,
                "response" to hash,
                "nonce" to nonce.toString(),
                "redir" to url,
                "elapsedTime" to PASS_ELAPSED_MS,
            ),
        )
        val conn = URL(resolve(Anubis.PASS_PATH + "?" + query)).openConnection() as HttpURLConnection
        conn.connectTimeout = TIMEOUT_MS
        conn.readTimeout = TIMEOUT_MS
        conn.instanceFollowRedirects = false
        conn.setRequestProperty("User-Agent", USER_AGENT)
        conn.setRequestProperty("Referer", url)
        cookies.header()?.let { conn.setRequestProperty("Cookie", it) }
        try {
            if (conn.responseCode >= ERROR_STATUS) throw IOException("HTTP ${conn.responseCode} for anubis")
            cookies.update(conn.headerFields["Set-Cookie"].orEmpty())
        } finally {
            conn.disconnect()
        }
    }

    private fun requestOnce(url: String, body: String?, referer: String?, headers: Map<String, String>): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = TIMEOUT_MS
        conn.readTimeout = TIMEOUT_MS
        conn.setRequestProperty("User-Agent", USER_AGENT)
        if (isSiteUrl(url)) cookies.header()?.let { conn.setRequestProperty("Cookie", it) }
        if (body != null) {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("X-Requested-With", "XMLHttpRequest")
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            conn.setRequestProperty("Origin", baseUrl.trimEnd('/'))
            referer?.let { conn.setRequestProperty("Referer", it) }
            headers.forEach(conn::setRequestProperty)
            conn.outputStream.use { it.write(body.toByteArray()) }
        }
        return try {
            if (isSiteUrl(url)) cookies.update(conn.headerFields["Set-Cookie"].orEmpty())
            if (conn.responseCode !in OK_STATUS until REDIRECT_STATUS) {
                throw HttpStatusException(conn.responseCode, path(url), conn.errorStream?.let(::decode).orEmpty())
            }
            decode(conn.inputStream)
        } finally {
            conn.disconnect()
        }
    }

    private fun decode(input: InputStream): String {
        val stream = BufferedInputStream(input)
        stream.mark(2)
        val gzip = stream.read() == 0x1f && stream.read() == 0x8b
        stream.reset()
        return (if (gzip) GZIPInputStream(stream) else stream).bufferedReader().use { it.readText() }
    }

    private inline fun <T> timed(what: String, block: () -> T): T {
        val start = SystemClock.elapsedRealtime()
        return block().also { Log.d(TAG, "$what: ${SystemClock.elapsedRealtime() - start} ms") }
    }

    private fun isSiteUrl(url: String): Boolean {
        val host = URL(url).host.lowercase()
        val site = URL(baseUrl).host.lowercase().removePrefix("www.")
        return host == site || host.endsWith(".$site")
    }

    private fun path(url: String) = url.substringAfter("://").substringAfter('/').take(60)

    private fun Boolean.flag() = if (this) "1" else "0"

    private fun form(params: List<Pair<String, String>>) =
        params.joinToString("&") { (k, v) -> k + "=" + URLEncoder.encode(v, "UTF-8") }

    companion object {
        const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/138.0.0.0 Safari/537.36"
        const val DEFAULT_BASE = "https://rezka.ag/"
        private const val TAG = "RezkaTv"
        private const val TIMEOUT_MS = 20_000
        private const val OK_STATUS = 200
        private const val REDIRECT_STATUS = 300
        private const val ERROR_STATUS = 400
        private const val PASS_ELAPSED_MS = "1000"
        private const val RECENT_MS = 5 * 60_000L
        private const val LOGIN_COOKIE = "dle_user_id"

        val io = Dispatchers.IO.limitedParallelism(3)

        @Volatile private var instance: RezkaClient? = null

        fun baseUrl(context: Context): String = Settings(context).baseUrl

        fun setBaseUrl(context: Context, url: String) {
            Settings(context).setBaseUrl(url)
            instance = null
        }

        fun get(context: Context): RezkaClient {
            val base = baseUrl(context)
            instance?.takeIf { it.baseUrl == base }?.let { return it }
            return RezkaClient(context.applicationContext, base).also {
                if (it.cookies.isEmpty()) it.importCookiesFromWebView()
                instance = it
                CoroutineScope(io).launch { Jsoup.parseBodyFragment("<p>&nbsp;</p>") }
            }
        }
    }
}
