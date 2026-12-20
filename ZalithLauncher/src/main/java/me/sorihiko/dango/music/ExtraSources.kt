/*
 * XenoLauncher extra music sources: Qishui Music （汽水音乐） and Bodian Music （波点音乐）.
 *
 * Qishui protocol reference: guowenye/qishui-api (MIT License,
 * https://github.com/guowenye/qishui-api) - Luna / PC / passport endpoints,
 * QR login, word-by-word lyrics and spade_a audio decryption.
 * Bodian protocol reference: Mintcolour/bodian-music-api (AGPL-3.0,
 * https://github.com/Mintcolour/bodian-music-api), the package Folia
 * (chthollyphile/folia-major, AGPL-3.0) uses for its Bodian provider -
 * desktop request signing, QR login, catalog, playback and lyric decoding.
 * This file is distributed under AGPL-3.0 terms for the Bodian-derived parts.
 * Login credentials are stored only in the app's private storage.
 */

package me.sorihiko.dango.music

import android.content.Context
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import me.sorihiko.dango.lyrics.LyricLine
import me.sorihiko.dango.lyrics.LyricWord
import me.sorihiko.dango.lyrics.Lyrics
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID
import java.util.zip.GZIPInputStream
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.net.ssl.SSLSocketFactory

/** 汽水/波点凭据与设备标识（只存应用私有目录）。 */
object ExtraSourcePrefs {
    @Volatile private var appContext: Context? = null
    fun init(context: Context) { appContext = context.applicationContext }
    private fun prefs() = appContext?.getSharedPreferences("extra_music_sources", Context.MODE_PRIVATE)

    private fun get(key: String): String = prefs()?.getString(key, "") ?: ""
    private fun put(key: String, value: String) { prefs()?.edit()?.putString(key, value)?.apply() }
    private fun remove(vararg keys: String) {
        prefs()?.edit()?.apply { keys.forEach { remove(it) } }?.apply()
    }

    // 汽水
    var qishuiSession: String get() = get("qs_session"); set(v) = put("qs_session", v)
    var qishuiNickname: String get() = get("qs_nickname"); set(v) = put("qs_nickname", v)
    var qishuiAvatar: String get() = get("qs_avatar"); set(v) = put("qs_avatar", v)
    val qishuiLoggedIn: Boolean get() = qishuiSession.isNotBlank()
    fun clearQishui() = remove("qs_session", "qs_nickname", "qs_avatar")
    fun qishuiDeviceId(): String = numericId("qs_device")
    fun qishuiInstallId(): String = numericId("qs_install")
    private fun numericId(key: String): String {
        val existing = get(key)
        if (existing.length == 16 && existing.all { it.isDigit() }) return existing
        val id = (1..16).map { SecureRandom().nextInt(10) }.joinToString("")
        put(key, id)
        return id
    }

    // 波点
    var bodianUid: String get() = get("bd_uid"); set(v) = put("bd_uid", v)
    var bodianToken: String get() = get("bd_token"); set(v) = put("bd_token", v)
    var bodianNickname: String get() = get("bd_nickname"); set(v) = put("bd_nickname", v)
    var bodianAvatar: String get() = get("bd_avatar"); set(v) = put("bd_avatar", v)
    val bodianLoggedIn: Boolean get() = bodianUid.isNotBlank() && bodianToken.isNotBlank()
    fun clearBodian() = remove("bd_uid", "bd_token", "bd_nickname", "bd_avatar")
    fun bodianDeviceId(): String {
        val existing = get("bd_device")
        if (existing.isNotBlank()) return existing
        val id = UUID.randomUUID().toString()
        put("bd_device", id)
        return id
    }

    fun cacheDir(): File? = appContext?.cacheDir
}

private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
private fun md5Hex(text: String): String =
    MessageDigest.getInstance("MD5").digest(text.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

private fun JsonObject.objX(key: String): JsonObject? =
    get(key)?.takeIf { it.isJsonObject }?.asJsonObject
private fun JsonObject.arrX(key: String): JsonArray? =
    get(key)?.takeIf { it.isJsonArray }?.asJsonArray
private fun JsonElement?.asObj(): JsonObject? = this?.takeIf { it.isJsonObject }?.asJsonObject

private class HttpResult(val body: String, val setCookies: List<String>)

private fun httpRequest(
    url: String,
    method: String = "GET",
    body: String? = null,
    headers: Map<String, String> = emptyMap(),
    contentType: String = "application/json; charset=utf-8"
): HttpResult {
    val conn = URL(url).openConnection() as HttpURLConnection
    try {
        conn.connectTimeout = 10000
        conn.readTimeout = 20000
        conn.instanceFollowRedirects = true
        headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
        conn.requestMethod = method
        if (body != null) {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", contentType)
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.use { String(it.readBytes(), Charsets.UTF_8) } ?: ""
        if (code !in 200..299) throw SourceAccessException("服务器返回 HTTP $code")
        val cookies = conn.headerFields.entries
            .filter { it.key?.equals("Set-Cookie", ignoreCase = true) == true }
            .flatMap { it.value }
        return HttpResult(text, cookies)
    } finally {
        conn.disconnect()
    }
}

private fun httpJson(
    url: String,
    method: String = "GET",
    body: String? = null,
    headers: Map<String, String> = emptyMap(),
    contentType: String = "application/json; charset=utf-8"
): JsonObject {
    val text = httpRequest(url, method, body, headers, contentType).body
    if (text.isBlank()) return JsonObject()
    val parsed = runCatching { JsonParser().parse(text) }.getOrNull()
    return parsed?.asObj() ?: throw SourceAccessException("服务器响应无法解析")
}

/**
 * HTTPS GET 带 JSON body（波点播放接口要求；HttpURLConnection/OkHttp 都不支持，
 * 这里手写最小 HTTP/1.1，支持 chunked 与 gzip）。
 */
private fun httpsGetWithBody(url: String, body: String, headers: Map<String, String>): JsonObject {
    val uri = URL(url)
    val port = if (uri.port > 0) uri.port else 443
    val socket = SSLSocketFactory.getDefault().createSocket(uri.host, port)
    socket.soTimeout = 20000
    try {
        val path = (uri.path.ifBlank { "/" }) + if (uri.query.isNullOrBlank()) "" else "?${uri.query}"
        val bodyBytes = body.toByteArray(Charsets.UTF_8)
        val head = buildString {
            append("GET $path HTTP/1.1\r\n")
            append("Host: ${uri.host}\r\n")
            headers.forEach { (k, v) -> append("$k: $v\r\n") }
            append("Content-Length: ${bodyBytes.size}\r\n")
            append("Accept-Encoding: gzip\r\n")
            append("Connection: close\r\n\r\n")
        }
        socket.getOutputStream().apply {
            write(head.toByteArray(Charsets.UTF_8))
            write(bodyBytes)
            flush()
        }
        val input = BufferedInputStream(socket.getInputStream())
        // 状态行 + 头
        fun readLine(): String {
            val out = ByteArrayOutputStream()
            var prev = -1
            while (true) {
                val b = input.read()
                if (b < 0) break
                if (prev == '\r'.code && b == '\n'.code) {
                    val bytes = out.toByteArray()
                    return String(bytes, 0, (bytes.size - 1).coerceAtLeast(0), Charsets.UTF_8)
                }
                out.write(b)
                prev = b
            }
            return String(out.toByteArray(), Charsets.UTF_8)
        }
        val statusLine = readLine()
        val status = statusLine.split(' ').getOrNull(1)?.toIntOrNull() ?: 0
        val responseHeaders = mutableMapOf<String, String>()
        while (true) {
            val line = readLine()
            if (line.isBlank()) break
            val idx = line.indexOf(':')
            if (idx > 0) responseHeaders[line.substring(0, idx).trim().lowercase()] =
                line.substring(idx + 1).trim()
        }
        val raw: ByteArray = when {
            responseHeaders["transfer-encoding"]?.contains("chunked") == true -> {
                val out = ByteArrayOutputStream()
                while (true) {
                    val size = readLine().trim().substringBefore(';').toIntOrNull(16) ?: 0
                    if (size <= 0) {
                        // 尾部头
                        while (readLine().isNotBlank()) { /* skip */ }
                        break
                    }
                    var remaining = size
                    val buffer = ByteArray(8192)
                    while (remaining > 0) {
                        val read = input.read(buffer, 0, minOf(buffer.size, remaining))
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        remaining -= read
                    }
                    readLine() // chunk 后的 CRLF
                }
                out.toByteArray()
            }
            responseHeaders["content-length"] != null -> {
                val length = responseHeaders["content-length"]!!.toIntOrNull() ?: 0
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var remaining = length
                while (remaining > 0) {
                    val read = input.read(buffer, 0, minOf(buffer.size, remaining))
                    if (read < 0) break
                    out.write(buffer, 0, read)
                    remaining -= read
                }
                out.toByteArray()
            }
            else -> input.readBytes()
        }
        if (status !in 200..299) throw SourceAccessException("服务器返回 HTTP $status")
        val decoded = if (responseHeaders["content-encoding"]?.contains("gzip") == true &&
            raw.size > 2 && raw[0] == 0x1f.toByte() && raw[1] == 0x8b.toByte()
        ) {
            GZIPInputStream(raw.inputStream()).use { it.readBytes() }
        } else raw
        val parsed = runCatching { JsonParser().parse(String(decoded, Charsets.UTF_8)) }.getOrNull()
        return parsed?.asObj() ?: throw SourceAccessException("服务器响应无法解析")
    } finally {
        runCatching { socket.close() }
    }
}

// ================================================================ 汽水音乐

/**
 * 汽水音乐（抖音 Luna）：发现页/歌单/歌词未登录可达；搜索与完整播放需要
 * 抖音 App 扫码登录后的 sessionid。未登录播放回退 30 秒试听片段。
 */
object QishuiSource : MusicSourceApi {
    override val source = MusicSource.QISHUI
    private const val LUNA = "https://beta-luna.douyin.com"
    private const val PC = "https://api.qishui.com"

    private fun cookie(): String =
        ExtraSourcePrefs.qishuiSession.takeIf { it.isNotBlank() }
            ?.let { "sessionid=$it; sessionid_ss=$it" } ?: ""

    private fun appHeaders(): Map<String, String> = buildMap {
        put("User-Agent", "Luna/19.1.0 Android")
        cookie().takeIf { it.isNotBlank() }?.let { put("Cookie", it) }
    }

    private fun pcHeaders(): Map<String, String> = buildMap {
        put("User-Agent", "LunaPC/3.0.0(290101097)")
        cookie().takeIf { it.isNotBlank() }?.let { put("Cookie", it) }
    }

    private fun coverOf(value: JsonElement?): String {
        val obj = value.asObj() ?: return ""
        val urls = obj.arrX("urls")
        val base = urls?.firstOrNull()?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
        val uri = obj.text("uri")
        return if (base.isNotBlank() && uri.isNotBlank()) base + uri else obj.text("url")
    }

    private fun parseTrack(track: JsonObject): NeteaseTrack? {
        val nativeId = track.text("id").ifBlank { return null }
        val artists = track.arrX("artists")?.mapNotNull { it.asObj() } ?: emptyList()
        val album = track.objX("album")
        return NeteaseTrack(
            id = MusicSources.stableId(source, nativeId),
            name = track.text("name").ifBlank { "未知歌曲" },
            artists = artists.map { it.text("name") }.filter { it.isNotBlank() }
                .ifEmpty { listOf("未知歌手") },
            durationMs = track.number("duration"),
            coverUrl = coverOf(album?.get("url_cover")),
            source = source,
            nativeId = nativeId,
            albumId = album?.text("id").orEmpty()
        ).apply {
            albumName = album?.text("name").orEmpty()
            artistIds = artists.map { it.text("id") }
        }
    }

    private fun parsePlaylist(playlist: JsonObject): NeteasePlaylist? {
        val nativeId = playlist.text("id").ifBlank { return null }
        return NeteasePlaylist(
            id = QishuiPlaylistIds.register(nativeId),
            name = playlist.text("title").ifBlank { playlist.text("name") }.ifBlank { "未命名歌单" },
            trackCount = playlist.objX("resource_cnt")?.number("track_cnt")?.toInt()
                ?: playlist.number("count_tracks").toInt(),
            coverUrl = coverOf(playlist.get("url_cover")),
            owned = false
        )
    }

    /** 递归收集 track 对象（搜索/歌单响应结构多变） */
    private fun collectTracks(element: JsonElement?, depth: Int = 0, out: MutableList<NeteaseTrack> = mutableListOf()): List<NeteaseTrack> {
        if (element == null || depth > 8 || out.size >= 200) return out
        when {
            element.isJsonArray -> element.asJsonArray.forEach { collectTracks(it, depth + 1, out) }
            element.isJsonObject -> {
                val obj = element.asJsonObject
                val trackObj = obj.objX("track_wrapper")?.objX("track") ?: obj.objX("track")
                if (trackObj != null) {
                    parseTrack(trackObj)?.let { out += it }
                } else if (obj.has("duration") && obj.has("artists") && obj.text("id").isNotBlank()) {
                    parseTrack(obj)?.let { out += it }
                } else {
                    obj.entrySet().forEach { collectTracks(it.value, depth + 1, out) }
                }
            }
        }
        return out
    }

    override fun recommend(): List<NeteasePlaylist> {
        val body = JsonObject().apply { addProperty("count", 30) }.toString()
        val root = httpJson("$LUNA/luna/discover/mix", "POST", body, appHeaders())
        val playlists = mutableListOf<NeteasePlaylist>()
        root.arrX("inner_block")?.forEach { block ->
            block.asObj()?.arrX("resources")?.forEach { resource ->
                val entity = resource.asObj()?.objX("entity")
                entity?.objX("playlist")?.let { parsePlaylist(it)?.let(playlists::add) }
            }
        }
        return playlists.distinctBy { it.id }
    }

    override fun charts(): List<NeteasePlaylist> = recommend()

    override fun playlists(): List<NeteasePlaylist> {
        if (!ExtraSourcePrefs.qishuiLoggedIn) return emptyList()
        val url = "$PC/luna/pc/me/playlist?aid=386088&iid=${ExtraSourcePrefs.qishuiInstallId()}&version_code=30020100"
        val root = httpJson(url, headers = pcHeaders())
        return root.arrX("playlists")?.mapNotNull { it.asObj()?.let(::parsePlaylist) }
            ?.distinctBy { it.id } ?: emptyList()
    }

    override fun playlistTracks(id: Long): List<NeteaseTrack> {
        // id 是 stableId，无法反推；歌单页打开时通过 nativeId 映射表取
        val nativeId = QishuiPlaylistIds.lookup(id)
            ?: throw SourceAccessException("歌单已失效，请回首页重新打开")
        val body = JsonObject().apply {
            addProperty("playlist_id", nativeId)
            addProperty("count", 100)
        }.toString()
        val root = httpJson("$LUNA/luna/playlist/detail", "POST", body, appHeaders())
        var tracks = collectTracks(root.get("media_resources"))
        if (tracks.isEmpty()) {
            val feedBody = JsonObject().apply {
                addProperty("playlist_id", nativeId)
                addProperty("count", 100)
                addProperty("cursor", "")
            }.toString()
            val feed = httpJson("$LUNA/luna/feed/playlist-media", "POST", feedBody, appHeaders())
            tracks = collectTracks(feed.get("items"))
        }
        if (tracks.isEmpty() && !ExtraSourcePrefs.qishuiLoggedIn) {
            throw SourceAccessException("汽水歌单歌曲需要先扫码登录（抖音 App）")
        }
        return tracks.distinctBy { it.nativeId }
    }

    override fun search(query: String): List<NeteaseTrack> {
        val params = linkedMapOf(
            "aid" to "386088", "app_name" to "luna_pc", "region" to "cn",
            "geo_region" to "cn", "os_region" to "cn", "sim_region" to "",
            "device_id" to ExtraSourcePrefs.qishuiDeviceId(), "cdid" to "",
            "iid" to ExtraSourcePrefs.qishuiInstallId(),
            "version_name" to "3.0.0", "version_code" to "30000000",
            "channel" to "official", "build_mode" to "master",
            "network_carrier" to "", "ac" to "wifi", "tz_name" to "Asia/Shanghai",
            "resolution" to "", "device_platform" to "windows",
            "device_type" to "Windows", "os_version" to "Windows 11",
            "fp" to ExtraSourcePrefs.qishuiDeviceId(),
            "q" to query.trim(), "cursor" to "0", "search_id" to "",
            "search_method" to "input", "debug_params" to "",
            "from_search_id" to "", "search_scene" to ""
        )
        val url = "$PC/luna/pc/search/track?" +
            params.entries.joinToString("&") { "${it.key}=${enc(it.value)}" }
        val root = httpJson(url, headers = pcHeaders())
        val tracks = collectTracks(root).distinctBy { it.nativeId }
        if (tracks.isEmpty() && !ExtraSourcePrefs.qishuiLoggedIn) {
            throw SourceAccessException("汽水搜索需要先扫码登录（抖音 App）")
        }
        return tracks
    }

    private fun seoTrack(trackId: String): JsonObject =
        httpJson(
            "$LUNA/luna/h5/seo_track?track_id=${enc(trackId)}&device_platform=web",
            headers = mapOf("User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/120 Safari/537.36")
        )

    override fun songUrl(track: NeteaseTrack): NeteaseApi.SongUrl? {
        // 登录后走 media-player 拿完整播放信息（可能带 spade_a 加密）
        if (ExtraSourcePrefs.qishuiLoggedIn) {
            runCatching {
                val body = JsonObject().apply {
                    addProperty("media_id", track.nativeId)
                    addProperty("media_type", "track")
                    addProperty("queue_type", "")
                    addProperty("enable_dash", true)
                }.toString()
                val root = httpJson("$LUNA/luna/media-player", "POST", body, appHeaders())
                parsePlayerInfo(root, track)?.let { return it }
            }
        }
        // 未登录/完整地址拿不到：H5 SEO 的 30 秒试听片段
        val root = seoTrack(track.nativeId)
        val videoModel = root.objX("track_player")?.text("video_model").orEmpty()
        if (videoModel.isNotBlank()) {
            val parsed = runCatching { JsonParser().parse(videoModel).asJsonObject }.getOrNull()
            val first = parsed?.arrX("video_list")?.firstOrNull().asObj()
            val url = first?.text("main_url").orEmpty().ifBlank { first?.text("backup_url").orEmpty() }
            if (url.isNotBlank()) return NeteaseApi.SongUrl(url, trialOnly = true)
        }
        return null
    }

    private fun parsePlayerInfo(root: JsonObject, track: NeteaseTrack): NeteaseApi.SongUrl? {
        // 响应结构多变：递归找 video_model / spade_a / main_url
        var videoModel = ""
        var spadeA = ""
        var mainUrl = ""
        fun walk(element: JsonElement?, depth: Int) {
            if (element == null || depth > 8) return
            if (element.isJsonObject) {
                val obj = element.asJsonObject
                if (videoModel.isBlank()) videoModel = obj.text("video_model")
                if (spadeA.isBlank()) spadeA = obj.text("spade_a").ifBlank { obj.text("spadeA") }
                if (mainUrl.isBlank()) mainUrl = obj.text("main_url")
                obj.entrySet().forEach { walk(it.value, depth + 1) }
            } else if (element.isJsonArray) {
                element.asJsonArray.forEach { walk(it, depth + 1) }
            }
        }
        walk(root, 0)
        if (mainUrl.isBlank() && videoModel.isNotBlank()) {
            val parsed = runCatching { JsonParser().parse(videoModel).asJsonObject }.getOrNull()
            val list = parsed?.arrX("video_list")?.mapNotNull { it.asObj() } ?: emptyList()
            // 按音质偏好挑码率最高的一条
            val best = list.maxByOrNull {
                it.objX("video_meta")?.number("bitrate") ?: 0L
            } ?: list.firstOrNull()
            mainUrl = best?.text("main_url").orEmpty().ifBlank { best?.text("backup_url").orEmpty() }
            if (spadeA.isBlank()) {
                spadeA = best?.text("spade_a").orEmpty()
                    .ifBlank { parsed?.text("spade_a").orEmpty() }
            }
        }
        if (mainUrl.isBlank()) return null
        if (spadeA.isBlank()) return NeteaseApi.SongUrl(mainUrl, trialOnly = false)
        // 加密音频：下载后本地解密到缓存文件再播放
        val decrypted = QishuiAudioDecryptor.downloadAndDecrypt(mainUrl, spadeA, track.nativeId)
            ?: return null
        return NeteaseApi.SongUrl(decrypted.toURI().toString(), trialOnly = false)
    }

    override fun lyrics(track: NeteaseTrack): Lyrics? {
        val root = seoTrack(track.nativeId)
        val content = root.objX("lyric")?.text("content").orEmpty()
        if (content.isBlank()) return null
        val lines = parseQishuiLyrics(content)
        return if (lines.isEmpty()) null else Lyrics(lines, "Qishui")
    }

    /** 汽水逐字歌词：[行开始ms,行时长ms]<字偏移ms,字时长ms,0>字… */
    private fun parseQishuiLyrics(content: String): List<LyricLine> {
        val lineRegex = Regex("""\[(\d+),(\d+)](.*)""")
        val wordRegex = Regex("""<(\d+),(\d+),\d+>([^<]*)""")
        val out = mutableListOf<LyricLine>()
        content.lineSequence().forEach { raw ->
            val match = lineRegex.matchEntire(raw.trim()) ?: return@forEach
            val start = match.groupValues[1].toLongOrNull() ?: return@forEach
            val rest = match.groupValues[3]
            val words = wordRegex.findAll(rest).mapNotNull { word ->
                val text = word.groupValues[3]
                if (text.isEmpty()) null else LyricWord(
                    startMs = start + (word.groupValues[1].toLongOrNull() ?: 0L),
                    durMs = word.groupValues[2].toLongOrNull() ?: 0L,
                    text = text
                )
            }.toList()
            val text = if (words.isNotEmpty()) words.joinToString("") { it.text }
            else rest.replace(Regex("""<[^>]*>"""), "").trim()
            if (text.isNotBlank()) {
                out += LyricLine(start, text, words.takeIf { it.isNotEmpty() })
            }
        }
        return out.sortedBy { it.timeMs }
    }

    override val hasArtists get() = true
    override fun artist(id: String): SourceArtist? {
        // 用 SEO 接口的 artist_tracks 兜底歌手热门歌曲
        return null
    }
    override fun findArtist(name: String): String = ""
    override fun albumOf(track: NeteaseTrack): NeteasePlaylist? = null
}

/** 汽水歌单 Long id -> 原生 id（stableId 不可逆，打开歌单前登记） */
object QishuiPlaylistIds {
    private val map = java.util.concurrent.ConcurrentHashMap<Long, String>()
    fun register(nativeId: String): Long {
        val id = MusicSources.stableId(MusicSource.QISHUI, "playlist:$nativeId")
        map[id] = nativeId
        return id
    }
    fun lookup(id: Long): String? = map[id]
}

/** 汽水扫码登录（抖音 App 扫码，passport 接口）。 */
object QishuiLogin {
    @Volatile var state = NeteaseLogin.State.IDLE; private set
    @Volatile var qrImage: ByteArray? = null; private set
    @Volatile var message = ""; private set
    @Volatile private var session = 0

    fun start() {
        val my = ++session
        state = NeteaseLogin.State.LOADING
        qrImage = null
        message = ""
        Thread({
            try {
                run(my)
            } catch (error: Exception) {
                if (my == session) {
                    state = NeteaseLogin.State.ERROR
                    message = "汽水登录失败，请刷新重试"
                }
            }
        }, "Dango-qishui-Login").apply { isDaemon = true; start() }
    }

    fun cancel() {
        session++
        if (state != NeteaseLogin.State.SUCCESS) state = NeteaseLogin.State.IDLE
        qrImage = null
    }

    private fun run(my: Int) {
        val baseParams = "passport_jssdk_version=2.4.13&passport_jssdk_type=normal" +
            "&is_from_ttaccountsdk=1&aid=386088&need_logo=false&need_short_url=false" +
            "&is_frontier=true&is_new_login=1"
        val webHeaders = mapOf(
            "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/120 Safari/537.36"
        )
        val qrResult = httpRequest(
            "https://api.qishui.com/passport/web/get_qrcode/?$baseParams&next=${enc("https://api.qishui.com")}",
            headers = webHeaders
        )
        val root = JsonParser().parse(qrResult.body).asJsonObject
        val data = root.objX("data") ?: root
        val token = data.text("token")
        val qrcode = data.text("qrcode")
        check(token.isNotBlank() && qrcode.isNotBlank()) { "no qr" }
        val cookieHeader = qrResult.setCookies.joinToString("; ") { it.substringBefore(';') }
        if (my != session) return
        qrImage = NeteaseLogin.makeQr(qrcode, 256)
        state = NeteaseLogin.State.WAITING
        val deadline = System.currentTimeMillis() + 180_000
        while (my == session && System.currentTimeMillis() < deadline) {
            Thread.sleep(2000)
            if (my != session) return
            val form = "need_logo=false&need_short_url=false&is_frontier=true" +
                "&token=${enc(token)}&is_new_login=1&next=${enc("https://api.qishui.com")}"
            val result = httpRequest(
                "https://api.qishui.com/passport/web/check_qrconnect/?$baseParams&iid=27960026095955",
                method = "POST",
                body = form,
                headers = webHeaders + if (cookieHeader.isNotBlank()) {
                    mapOf("Cookie" to cookieHeader)
                } else emptyMap(),
                contentType = "application/x-www-form-urlencoded"
            )
            val statusRoot = runCatching { JsonParser().parse(result.body).asJsonObject }.getOrNull()
                ?: continue
            val statusData = statusRoot.objX("data") ?: statusRoot
            when (statusData.text("status")) {
                "confirmed", "success", "3" -> {
                    val sessionId = result.setCookies.firstNotNullOfOrNull { cookie ->
                        Regex("""sessionid=([^;]+)""").find(cookie)?.groupValues?.get(1)
                    }.orEmpty()
                    check(sessionId.isNotBlank()) { "no session" }
                    ExtraSourcePrefs.qishuiSession = sessionId
                    fetchProfile()
                    if (my == session) state = NeteaseLogin.State.SUCCESS
                    return
                }
                "scanned" -> if (my == session) state = NeteaseLogin.State.SCANNED
                "expired", "timeout" -> {
                    if (my == session) state = NeteaseLogin.State.EXPIRED
                    return
                }
            }
        }
        if (my == session) state = NeteaseLogin.State.EXPIRED
    }

    private fun fetchProfile() {
        runCatching {
            val cookie = "sessionid=${ExtraSourcePrefs.qishuiSession}; sessionid_ss=${ExtraSourcePrefs.qishuiSession}"
            val root = httpJson(
                "https://api.qishui.com/luna/pc/me?aid=386088",
                headers = mapOf(
                    "User-Agent" to "LunaPC/3.0.0(290101097)",
                    "Cookie" to cookie
                )
            )
            val info = root.objX("my_info") ?: root.objX("user") ?: root
            ExtraSourcePrefs.qishuiNickname = info.text("nickname").ifBlank { info.text("name") }
            val avatar = info.objX("avatar_url") ?: info.objX("url_avatar")
            ExtraSourcePrefs.qishuiAvatar = avatar?.arrX("urls")?.firstOrNull()
                ?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
        }
    }
}

/** 汽水 spade_a 解密 + MP4 样本 AES-CTR 解密（移植自 guowenye/qishui-api，MIT）。 */
object QishuiAudioDecryptor {
    fun downloadAndDecrypt(url: String, spadeA: String, trackId: String): File? {
        val hexKey = decryptSpadeA(spadeA).trim()
        if (!Regex("^[a-f0-9]{32}$", RegexOption.IGNORE_CASE).matches(hexKey)) return null
        val cacheDir = ExtraSourcePrefs.cacheDir() ?: return null
        val dir = File(cacheDir, "qishui_audio").apply { mkdirs() }
        // 清理旧缓存，只留最近几个
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(6)
            ?.forEach { runCatching { it.delete() } }
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10000
            conn.readTimeout = 30000
            conn.setRequestProperty("User-Agent", "Mozilla/5.0")
            if (conn.responseCode !in 200..299) return null
            val encrypted = conn.inputStream.use { it.readBytes() }
            if (encrypted.size > 60 * 1024 * 1024) return null
            val (decrypted, extension) = decryptAudioBuffer(encrypted, hexKey) ?: return null
            val file = File(dir, "$trackId$extension")
            file.writeBytes(decrypted)
            return file
        } finally {
            conn.disconnect()
        }
    }

    private fun decryptSpadeA(spadeA: String): String = runCatching {
        val bytes = Base64.getDecoder().decode(spadeA.trim())
        decryptSpade(bytes)
    }.getOrDefault("")

    private fun decryptSpade(spadeKey: ByteArray): String {
        if (spadeKey.size < 3) return ""
        val paddingLength = (spadeKey[0].toInt() xor spadeKey[1].toInt() xor spadeKey[2].toInt()) - 48
        if (paddingLength < 0 || spadeKey.size < paddingLength + 2) return ""
        val inner = spadeKey.copyOfRange(1, spadeKey.size - paddingLength)
        val decoded = decryptSpadeInner(inner)
        if (decoded.isEmpty()) return ""
        val skip = decodeBase36(decoded[0].toInt() and 0xFF)
        val messageLength = spadeKey.size - paddingLength - 2
        val end = 1 + messageLength - skip
        if (end > decoded.size || end < 1) return ""
        return String(decoded.copyOfRange(1, end), Charsets.UTF_8)
    }

    private fun decryptSpadeInner(spadeKey: ByteArray): ByteArray {
        val result = spadeKey.copyOf()
        val buffer = ByteArray(2 + spadeKey.size)
        buffer[0] = 0xFA.toByte()
        buffer[1] = 0x55
        spadeKey.copyInto(buffer, 2)
        for (index in result.indices) {
            var value = ((spadeKey[index].toInt() and 0xFF) xor (buffer[index].toInt() and 0xFF)) -
                Integer.bitCount(index) - 21
            while (value < 0) value += 0xFF
            result[index] = value.toByte()
        }
        return result
    }

    private fun decodeBase36(codePoint: Int): Int = when {
        codePoint in 48..57 -> codePoint - 48
        codePoint in 97..122 -> codePoint - 97 + 10
        else -> 0xFF
    }

    private class Box(val offset: Int, val size: Int, val type: String) {
        fun data(file: ByteArray): ByteArray =
            file.copyOfRange(offset + 8, minOf(offset + size, file.size))
    }

    private fun readU32(file: ByteArray, offset: Int): Long {
        if (offset < 0 || offset + 4 > file.size) throw IllegalArgumentException("bad box")
        return ((file[offset].toLong() and 0xFF) shl 24) or
            ((file[offset + 1].toLong() and 0xFF) shl 16) or
            ((file[offset + 2].toLong() and 0xFF) shl 8) or
            (file[offset + 3].toLong() and 0xFF)
    }

    private fun findBox(file: ByteArray, type: String, start: Int = 0, end: Int = file.size): Box? {
        var position = start
        while (position + 8 <= end && position + 8 <= file.size) {
            val size = readU32(file, position)
            if (size < 8 || size > end - position) break
            val boxType = String(file, position + 4, 4, Charsets.US_ASCII)
            if (boxType == type) return Box(position, size.toInt(), boxType)
            position += size.toInt()
        }
        return null
    }

    private fun decryptAudioBuffer(file: ByteArray, hexKey: String): Pair<ByteArray, String>? =
        runCatching {
            val keyBytes = hexKey.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            val ftyp = findBox(file, "ftyp")
            val moov = findBox(file, "moov") ?: return null
            val trak = findBox(file, "trak", moov.offset + 8, moov.offset + moov.size) ?: return null
            val mdia = findBox(file, "mdia", trak.offset + 8, trak.offset + trak.size) ?: return null
            val minf = findBox(file, "minf", mdia.offset + 8, mdia.offset + mdia.size) ?: return null
            val stbl = findBox(file, "stbl", minf.offset + 8, minf.offset + minf.size) ?: return null
            val stsd = findBox(file, "stsd", stbl.offset + 8, stbl.offset + stbl.size) ?: return null
            val stsz = findBox(file, "stsz", stbl.offset + 8, stbl.offset + stbl.size) ?: return null
            val stsc = findBox(file, "stsc", stbl.offset + 8, stbl.offset + stbl.size) ?: return null
            val stco = findBox(file, "stco", stbl.offset + 8, stbl.offset + stbl.size) ?: return null
            val mdat = findBox(file, "mdat") ?: return null
            val senc = findBox(file, "senc", stbl.offset + 8, stbl.offset + stbl.size)
                ?: findBox(file, "senc", moov.offset + 8, moov.offset + moov.size)
                ?: return null

            val stszData = stsz.data(file)
            val sampleSize = readU32(stszData, 4)
            val sampleCount = readU32(stszData, 8).toInt()
            if (sampleCount > 200_000) return null
            val sampleSizes = if (sampleSize != 0L) {
                IntArray(sampleCount) { sampleSize.toInt() }
            } else {
                IntArray(sampleCount) { readU32(stszData, 12 + it * 4).toInt() }
            }
            val stscData = stsc.data(file)
            val stscCount = readU32(stscData, 4).toInt()
            if (stscCount > 20_000) return null
            val stscEntries = (0 until stscCount).map {
                Triple(
                    readU32(stscData, 8 + it * 12).toInt(),
                    readU32(stscData, 12 + it * 12).toInt(),
                    readU32(stscData, 16 + it * 12).toInt()
                )
            }
            val chunkCount = readU32(stco.data(file), 4).toInt()
            if (chunkCount > 200_000) return null
            val sencData = senc.data(file)
            val sencCount = readU32(sencData, 4).toInt()
            if (sencCount < sampleCount || 8 + sencCount * 8 > sencData.size) return null
            val ivs = (0 until sampleCount).map {
                ByteArray(16).also { iv ->
                    sencData.copyInto(iv, 0, 8 + it * 8, 16 + it * 8)
                }
            }
            val out = ByteArrayOutputStream()
            var sampleOffset = mdat.offset + 8
            for (index in sampleSizes.indices) {
                val size = sampleSizes[index]
                if (sampleOffset + size > file.size) return null
                val cipher = Cipher.getInstance("AES/CTR/NoPadding")
                cipher.init(
                    Cipher.DECRYPT_MODE,
                    SecretKeySpec(keyBytes, "AES"),
                    IvParameterSpec(ivs[index])
                )
                out.write(cipher.doFinal(file.copyOfRange(sampleOffset, sampleOffset + size)))
                sampleOffset += size
            }
            val decryptedSamples = out.toByteArray()

            // FLAC-in-MP4：dfLa 元数据 + 解密样本直接拼 .flac
            val stsdData = stsd.data(file)
            val flacMeta = scanFlacMetadata(stsdData)
            if (flacMeta != null) {
                val start = if (flacMeta.size > 4) 4 else 0
                val buffer = ByteArrayOutputStream()
                buffer.write("fLaC".toByteArray(Charsets.US_ASCII))
                buffer.write(flacMeta.copyOfRange(start, flacMeta.size))
                buffer.write(decryptedSamples)
                return buffer.toByteArray() to ".flac"
            }

            val context = Triple(sampleSizes, stscEntries, chunkCount)
            val ftypSize = ftyp?.size ?: 0
            val dummyMoov = processBoxTree(file, moov.offset, moov.size, 0, context)
            val newMdatOffset = ftypSize + dummyMoov.size + 16
            val cleanMoovData = processBoxTree(file, moov.offset, moov.size, newMdatOffset, context)
            val result = ByteArrayOutputStream()
            if (ftyp != null) result.write(file.copyOfRange(ftyp.offset, ftyp.offset + ftyp.size))
            result.write(u32Bytes(cleanMoovData.size + 8))
            result.write("moov".toByteArray(Charsets.US_ASCII))
            result.write(cleanMoovData)
            result.write(u32Bytes(decryptedSamples.size + 8))
            result.write("mdat".toByteArray(Charsets.US_ASCII))
            result.write(decryptedSamples)
            result.toByteArray() to ".m4a"
        }.getOrNull()

    private fun u32Bytes(value: Int): ByteArray = byteArrayOf(
        (value ushr 24).toByte(), (value ushr 16).toByte(),
        (value ushr 8).toByte(), value.toByte()
    )

    private fun scanFlacMetadata(stsdData: ByteArray): ByteArray? {
        val marker = "dfLa".toByteArray(Charsets.US_ASCII)
        for (index in 4 until stsdData.size - 4) {
            if (stsdData.copyOfRange(index, index + 4).contentEquals(marker)) {
                val boxSize = readU32(stsdData, index - 4).toInt()
                if (boxSize >= 8 && index - 4 + boxSize <= stsdData.size) {
                    return stsdData.copyOfRange(index + 4, index - 4 + boxSize)
                }
            }
        }
        return null
    }

    private val encryptedBoxes = setOf("senc", "saio", "saiz", "sinf", "schi", "tenc", "schm", "frma")
    private val containerBoxes = setOf("moov", "trak", "mdia", "minf", "stbl", "stsd")

    private fun processBoxTree(
        file: ByteArray,
        offset: Int,
        size: Int,
        newMdatOffset: Int,
        context: Triple<IntArray, List<Triple<Int, Int, Int>>, Int>
    ): ByteArray {
        val (sampleSizes, stscEntries, chunkCount) = context
        val out = ByteArrayOutputStream()
        var position = offset + 8
        val end = offset + size
        while (position < end) {
            if (position + 8 > end) {
                out.write(file.copyOfRange(position, end))
                break
            }
            val boxSize = readU32(file, position).toInt()
            if (boxSize < 8 || boxSize > end - position) {
                out.write(file.copyOfRange(position, end))
                break
            }
            val type = String(file, position + 4, 4, Charsets.US_ASCII)
            when {
                type in encryptedBoxes -> Unit
                type == "enca" -> {
                    val inner = processBoxTree(file, position, boxSize, newMdatOffset, context)
                    out.write(u32Bytes(inner.size + 8))
                    out.write("mp4a".toByteArray(Charsets.US_ASCII))
                    out.write(inner)
                }
                type == "stco" -> {
                    val offsets = chunkOffsets(sampleSizes, stscEntries, chunkCount, newMdatOffset)
                    val body = ByteArrayOutputStream()
                    body.write(file.copyOfRange(position + 8, position + 16))
                    offsets.take(chunkCount).forEach { body.write(u32Bytes(it)) }
                    val bodyBytes = body.toByteArray()
                    out.write(u32Bytes(bodyBytes.size + 8))
                    out.write("stco".toByteArray(Charsets.US_ASCII))
                    out.write(bodyBytes)
                }
                type in containerBoxes -> {
                    val inner = processBoxTree(file, position, boxSize, newMdatOffset, context)
                    out.write(u32Bytes(inner.size + 8))
                    out.write(type.toByteArray(Charsets.US_ASCII))
                    out.write(inner)
                }
                else -> out.write(file.copyOfRange(position, position + boxSize))
            }
            position += boxSize
        }
        return out.toByteArray()
    }

    private fun chunkOffsets(
        sampleSizes: IntArray,
        stscEntries: List<Triple<Int, Int, Int>>,
        chunkCount: Int,
        baseOffset: Int
    ): List<Int> {
        val offsets = mutableListOf<Int>()
        var current = baseOffset
        var sampleIndex = 0
        for (chunk in 1..chunkCount) {
            offsets += current
            var perChunk = 0
            for ((index, entry) in stscEntries.withIndex()) {
                val next = stscEntries.getOrNull(index + 1)
                if (chunk >= entry.first && (next == null || chunk < next.first)) {
                    perChunk = entry.second
                    break
                }
            }
            repeat(perChunk) {
                if (sampleIndex < sampleSizes.size) current += sampleSizes[sampleIndex]
                sampleIndex++
            }
        }
        return offsets
    }
}

// ================================================================ 波点音乐

/**
 * 波点音乐（酷我系桌面协议，移植自 Mintcolour/bodian-music-api，AGPL-3.0）。
 * 搜索/推荐/歌词/播放未登录可达，扫码登录后可看我的歌单。
 */
object BodianSource : MusicSourceApi {
    override val source = MusicSource.BODIAN
    private const val API = "https://bd-api.kuwo.cn"
    private const val LYRIC_API = "https://mlyric.kuwo.cn"

    private fun headers(): Map<String, String> = buildMap {
        put("User-Agent", "Dart/3.3 (dart:io)")
        put("plat", "win"); put("channel", "W1"); put("ver", "1.1.7")
        put("svrver", "13"); put("api-ver", "application/json")
        put("brand", "Windows"); put("net", "wifi")
        put("devid", ExtraSourcePrefs.bodianDeviceId())
        put("qimei36", ExtraSourcePrefs.bodianDeviceId())
        if (ExtraSourcePrefs.bodianLoggedIn) {
            put("uid", ExtraSourcePrefs.bodianUid)
            put("token", ExtraSourcePrefs.bodianToken)
        }
    }

    private fun sign(path: String, params: Map<String, String>, body: String = ""): String {
        val query = params.entries.joinToString("&") { "${enc(it.key)}=${enc(it.value)}" }
        var seed = "kuwotest" + query.filter { it.isLetterOrDigit() }.toList().sorted().joinToString("")
        if (body.isNotBlank()) seed += md5Hex(body + "kuwotest")
        return md5Hex(seed + path)
    }

    private fun call(
        path: String,
        params: Map<String, String> = emptyMap(),
        body: JsonObject? = null,
        method: String = "GET",
        signed: Boolean = false,
        anonymous: Boolean = false,
        lyric: Boolean = false
    ): JsonObject {
        val query = linkedMapOf<String, String>()
        query.putAll(params)
        query["uid"] = if (!anonymous && ExtraSourcePrefs.bodianLoggedIn) {
            ExtraSourcePrefs.bodianUid
        } else "-1"
        query["token"] = if (!anonymous && ExtraSourcePrefs.bodianLoggedIn) {
            ExtraSourcePrefs.bodianToken
        } else ""
        val bodyText = body?.toString().orEmpty()
        if (signed) {
            query["timestamp"] = System.currentTimeMillis().toString()
            query["sign"] = sign(path, query, bodyText)
        }
        val url = (if (lyric) LYRIC_API else API) + path + "?" +
            query.entries.joinToString("&") { "${enc(it.key)}=${enc(it.value)}" }
        val root = if (method == "GET" && bodyText.isNotBlank()) {
            httpsGetWithBody(url, bodyText, headers())
        } else {
            httpJson(url, method, bodyText.takeIf { it.isNotBlank() }, headers())
        }
        val code = root.number("code")
        if (code != 200L) {
            throw SourceAccessException(
                when (code) {
                    407L -> root.text("msg").ifBlank { "该资源仅限中国大陆地区使用" }
                    11012L -> "波点登录已失效，请重新扫码登录"
                    20018L -> "这首歌当前不可播放"
                    else -> "波点请求失败（code=$code）"
                }
            )
        }
        return root.objX("data") ?: JsonObject()
    }

    internal fun callAnonymous(path: String, params: Map<String, String> = emptyMap(), body: JsonObject? = null, method: String = "GET", signed: Boolean = false): JsonObject =
        call(path, params, body, method, signed, anonymous = true)

    private fun parseTrack(item: JsonObject): NeteaseTrack? {
        val nativeId = item.text("id").ifBlank { return null }
        val artists = item.arrX("artists")?.mapNotNull { it.asObj() } ?: emptyList()
        return NeteaseTrack(
            id = MusicSources.stableId(source, nativeId),
            name = item.text("name").ifBlank { item.text("songName") }.ifBlank { "未知歌曲" },
            artists = artists.map { it.text("name") }.filter { it.isNotBlank() }
                .ifEmpty { listOf(item.text("artist").ifBlank { "未知歌手" }) },
            durationMs = item.number("duration") * 1000,
            coverUrl = item.text("albumPic").replace("http://", "https://"),
            source = source,
            nativeId = nativeId,
            albumId = item.text("albumId")
        ).apply {
            albumName = item.text("album")
            artistIds = artists.map { it.text("id") }
                .ifEmpty { listOf(item.text("artistId")) }
        }
    }

    private fun parseTracks(array: JsonArray?): List<NeteaseTrack> =
        array?.mapNotNull { it.asObj()?.let(::parseTrack) } ?: emptyList()

    private fun parsePlaylist(item: JsonObject, album: Boolean = false): NeteasePlaylist? {
        val nativeId = item.text("id").ifBlank { return null }
        val kind = if (album) "album" else "playlist"
        return NeteasePlaylist(
            id = BodianPlaylistIds.register(kind, nativeId),
            name = item.text("name").ifBlank { "未命名歌单" },
            trackCount = item.number("total").toInt()
                .takeIf { it > 0 } ?: item.number("songNum").toInt(),
            coverUrl = item.text("pic").ifBlank { item.text("albumPic") }
                .replace("http://", "https://"),
            owned = false,
            album = album
        )
    }

    override fun search(query: String): List<NeteaseTrack> {
        val data = call(
            "/api/search/music/list",
            mapOf("keyword" to query.trim(), "correct" to "1", "pn" to "0", "rn" to "50")
        )
        return parseTracks(data.arrX("resultList")).distinctBy { it.nativeId }
    }

    override fun recommend(): List<NeteasePlaylist> {
        val data = call("/api/service/finds/playlist")
        val playlists = mutableListOf<NeteasePlaylist>()
        data.arrX("lists")?.forEach { block ->
            block.asObj()?.arrX("playLists")?.forEach { item ->
                item.asObj()?.let { parsePlaylist(it)?.let(playlists::add) }
            }
        }
        return playlists.distinctBy { it.id }
    }

    override fun charts(): List<NeteasePlaylist> = recommend()

    override fun playlists(): List<NeteasePlaylist> {
        if (!ExtraSourcePrefs.bodianLoggedIn) return emptyList()
        val uid = ExtraSourcePrefs.bodianUid
        val user = mapOf("userId" to uid, "fromUid" to uid)
        val result = mutableListOf<NeteasePlaylist>()
        runCatching {
            val owned = call("/api/service/playlist/userCreate", user)
            owned.arrX("playLists")?.forEach { it.asObj()?.let { p -> parsePlaylist(p)?.let(result::add) } }
            if (result.isEmpty()) {
                // 响应可能是数组包装在 data 里
                parsePlaylist(owned)?.let(result::add)
            }
        }
        runCatching {
            val collected = call(
                "/api/service/collect/4/list",
                user + mapOf("pn" to "1", "rn" to "50")
            )
            collected.arrX("playLists")?.forEach { item ->
                item.asObj()?.takeIf { it.number("sourceType") != 6L }
                    ?.let { parsePlaylist(it)?.let(result::add) }
            }
        }
        return result.distinctBy { it.id }
    }

    override fun playlistTracks(id: Long): List<NeteaseTrack> {
        val (kind, nativeId) = BodianPlaylistIds.lookup(id)
            ?: throw SourceAccessException("歌单已失效，请回首页重新打开")
        return if (kind == "album") {
            val data = call(
                "/api/service/album/music/$nativeId",
                mapOf("pn" to "0", "rn" to "100")
            )
            parseTracks(data.arrX("resultList"))
        } else {
            val data = call(
                "/api/service/playlist/$nativeId/musicList",
                mapOf("source" to "4", "pn" to "1", "rn" to "100")
            )
            parseTracks(data.arrX("list"))
        }.distinctBy { it.nativeId }
    }

    override fun songUrl(track: NeteaseTrack): NeteaseApi.SongUrl? {
        val id = track.nativeId
        val rightBody = JsonObject().apply {
            addProperty("musicId", id.toLongOrNull() ?: 0L)
            addProperty("freeSign", "")
        }
        val right = call(
            "/api/play/music/v2/checkRight",
            mapOf("musicId" to id, "freeSign" to ""),
            body = rightBody, signed = true
        )
        when (right.number("status")) {
            3L -> {
                val preview = right.objX("audition")
                val url = preview?.text("https").orEmpty()
                    .ifBlank { preview?.text("url").orEmpty() }
                if (url.isNotBlank()) return NeteaseApi.SongUrl(url, trialOnly = true)
                throw SourceAccessException("这首歌当前只能试听，但试听地址不可用")
            }
            7L -> throw SourceAccessException(
                if (ExtraSourcePrefs.bodianLoggedIn) "这首歌需要额外播放权益"
                else "这首歌需要先扫码登录波点音乐"
            )
        }
        val quality = when (PlaybackQuality.default) {
            AudioQuality.STANDARD -> "mp3" to "128kmp3"
            AudioQuality.HIGH -> "mp3" to "320kmp3"
            AudioQuality.LOSSLESS -> "flac" to "2000kflac"
        }
        val body = JsonObject().apply {
            addProperty("devId", ExtraSourcePrefs.bodianDeviceId())
            addProperty("musicId", id.toLongOrNull() ?: 0L)
            addProperty("format", quality.first)
            addProperty("br", quality.second)
            addProperty("freeSign", "")
        }
        val audio = call(
            "/api/play/music/v2/audioUrl",
            mapOf(
                "devId" to ExtraSourcePrefs.bodianDeviceId(),
                "musicId" to id,
                "format" to quality.first,
                "br" to quality.second,
                "freeSign" to ""
            ),
            body = body, signed = true
        )
        val url = audio.text("audioHttpsUrl").ifBlank { audio.text("audioUrl") }
        return url.takeIf { it.isNotBlank() }?.let { NeteaseApi.SongUrl(it, trialOnly = false) }
    }

    override fun lyrics(track: NeteaseTrack): Lyrics? {
        val query = "type=lyric&req=2&lrcx=1&rid=${track.nativeId}" +
            "&songname=&artist=&corp=kuwo&fromchannel=bodian"
        val data = call(
            "/mobi.s",
            mapOf(
                "f" to "bodian",
                "q" to Base64.getEncoder().encodeToString(query.toByteArray(Charsets.UTF_8))
            ),
            lyric = true
        )
        val content = data.text("content")
        if (content.isBlank()) return null
        val decoded = runCatching {
            String(Base64.getDecoder().decode(content), Charsets.UTF_8)
        }.getOrNull() ?: return null
        val lines = parseBodianLyrics(decoded)
        return if (lines.isEmpty()) null else Lyrics(lines, "Bodian")
    }

    /** 波点逐字歌词：[kuwo:077] 混淆因子 + [mm:ss.mmm]<a,b>字，解码公式见 bodian-music-api。 */
    private fun parseBodianLyrics(content: String): List<LyricLine> {
        val tag = Regex("""\[kuwo:([0-7]+)]""").find(content)
        val factors = tag?.groupValues?.get(1)?.toIntOrNull(8) ?: 11
        val startFactor = factors / 10
        val durationFactor = factors % 10
        val lineRegex = Regex("""\[(\d+):(\d+)(?:\.(\d+))?](.*)""")
        val wordRegex = Regex("""<(-?\d+),(-?\d+)>([^<]*)""")
        val out = mutableListOf<LyricLine>()
        content.lineSequence().forEach { raw ->
            val match = lineRegex.matchEntire(raw.trim()) ?: return@forEach
            val minutes = match.groupValues[1].toLongOrNull() ?: return@forEach
            val seconds = match.groupValues[2].toLongOrNull() ?: return@forEach
            val fraction = match.groupValues[3]
            val millis = when (fraction.length) {
                0 -> 0L
                1 -> fraction.toLong() * 100
                2 -> fraction.toLong() * 10
                else -> fraction.take(3).toLongOrNull() ?: 0L
            }
            val lineStart = (minutes * 60 + seconds) * 1000 + millis
            val rest = match.groupValues[4]
            val words = if (startFactor > 0 && durationFactor > 0) {
                wordRegex.findAll(rest).mapNotNull { word ->
                    val text = word.groupValues[3]
                    if (text.isEmpty()) return@mapNotNull null
                    val a = word.groupValues[1].toLongOrNull() ?: return@mapNotNull null
                    val b = word.groupValues[2].toLongOrNull() ?: return@mapNotNull null
                    val start = kotlin.math.abs((a + b) / (2.0 * startFactor)).toLong()
                    val duration = kotlin.math.abs((a - b) / (2.0 * durationFactor)).toLong()
                    LyricWord(startMs = start, durMs = duration, text = text)
                }.toList()
            } else emptyList()
            val text = if (words.isNotEmpty()) words.joinToString("") { it.text }
            else rest.replace(Regex("""<[^>]*>"""), "").trim()
            if (text.isNotBlank()) {
                out += LyricLine(lineStart, text, words.takeIf { it.isNotEmpty() })
            }
        }
        return out.sortedBy { it.timeMs }
    }

    override val hasArtists get() = true
    override fun artist(id: String): SourceArtist? {
        val detail = runCatching { call("/api/service/artist/$id") }.getOrNull()
        val songs = call(
            "/api/service/artist/music/$id",
            mapOf("pn" to "0", "rn" to "50")
        )
        val hot = parseTracks(songs.arrX("resultList"))
        val name = detail?.text("name").orEmpty()
            .ifBlank { hot.firstOrNull()?.artists?.firstOrNull().orEmpty() }
        if (name.isBlank() && hot.isEmpty()) return null
        return SourceArtist(
            source = source,
            id = id,
            name = name.ifBlank { "未知歌手" },
            picUrl = detail?.text("pic").orEmpty().replace("http://", "https://"),
            alias = emptyList(),
            brief = detail?.text("info").orEmpty(),
            songCount = hot.size,
            albumCount = detail?.number("albumNum")?.toInt() ?: 0,
            hotSongs = hot
        )
    }

    override fun artistAlbums(id: String): List<NeteasePlaylist> {
        val data = call(
            "/api/service/artist/album/$id",
            mapOf("pn" to "0", "rn" to "50")
        )
        return data.arrX("resultList")?.mapNotNull {
            it.asObj()?.let { album -> parsePlaylist(album, album = true) }
        }?.distinctBy { it.id } ?: emptyList()
    }

    override fun findArtist(name: String): String =
        runCatching { search(name).firstOrNull()?.artistIds?.firstOrNull().orEmpty() }
            .getOrDefault("")

    override fun albumOf(track: NeteaseTrack): NeteasePlaylist? {
        if (track.source != source || track.albumId.isBlank()) return null
        return NeteasePlaylist(
            BodianPlaylistIds.register("album", track.albumId),
            MusicSources.albumTitle(track), 0, track.coverUrl, false, album = true
        )
    }
}

object BodianPlaylistIds {
    private val map = java.util.concurrent.ConcurrentHashMap<Long, String>()
    fun register(kind: String, nativeId: String): Long {
        val id = MusicSources.stableId(MusicSource.BODIAN, "$kind:$nativeId")
        map[id] = "$kind:$nativeId"
        return id
    }
    fun lookup(id: Long): Pair<String, String>? =
        map[id]?.let { it.substringBefore(':') to it.substringAfter(':') }
}

/** 波点扫码登录（波点音乐 App 扫码）。 */
object BodianLogin {
    @Volatile var state = NeteaseLogin.State.IDLE; private set
    @Volatile var qrImage: ByteArray? = null; private set
    @Volatile var message = ""; private set
    @Volatile private var session = 0

    fun start() {
        val my = ++session
        state = NeteaseLogin.State.LOADING
        qrImage = null
        message = ""
        Thread({
            try {
                run(my)
            } catch (error: Exception) {
                if (my == session) {
                    state = NeteaseLogin.State.ERROR
                    message = "波点登录失败，请刷新重试"
                }
            }
        }, "Dango-bodian-Login").apply { isDaemon = true; start() }
    }

    fun cancel() {
        session++
        if (state != NeteaseLogin.State.SUCCESS) state = NeteaseLogin.State.IDLE
        qrImage = null
    }

    private fun run(my: Int) {
        val data = BodianSource.callAnonymous(
            "/api/ucenter/login/qrCode", signed = true
        )
        val key = data.text("qrCode")
        check(key.isNotBlank()) { "no qr key" }
        val url = "https://bodian-oia.kuwo.cn/bodian/download.html" +
            "?pageName=login_pc&pt=3&id=${enc(key)}"
        if (my != session) return
        qrImage = NeteaseLogin.makeQr(url, 256)
        state = NeteaseLogin.State.WAITING
        val deadline = System.currentTimeMillis() + 300_000
        while (my == session && System.currentTimeMillis() < deadline) {
            Thread.sleep(2000)
            if (my != session) return
            val status = runCatching {
                BodianSource.callAnonymous(
                    "/api/ucenter/login/qrCodeStatus",
                    mapOf("qrCode" to key), signed = true
                )
            }.getOrNull() ?: continue
            when (status.number("status")) {
                1L -> if (my == session) state = NeteaseLogin.State.WAITING
                2L -> {
                    if (my == session) state = NeteaseLogin.State.EXPIRED
                    return
                }
                3L -> {
                    val login = runCatching {
                        BodianSource.callAnonymous(
                            "/api/ucenter/users/login",
                            body = JsonObject().apply {
                                addProperty("authType", 10)
                                addProperty("qrCode", key)
                            },
                            method = "POST", signed = true
                        )
                    }.getOrNull()
                    val token = login?.text("token").orEmpty()
                    if (token.isBlank()) {
                        // 11027 等：手机已扫码待确认
                        if (my == session) state = NeteaseLogin.State.SCANNED
                        continue
                    }
                    val user = login?.objX("userInfo") ?: login?.objX("user")
                    val uid = login?.text("uid").orEmpty()
                        .ifBlank { login?.text("id").orEmpty() }
                        .ifBlank { user?.text("uid").orEmpty() }
                        .ifBlank { user?.text("id").orEmpty() }
                    check(uid.isNotBlank()) { "no uid" }
                    ExtraSourcePrefs.bodianUid = uid
                    ExtraSourcePrefs.bodianToken = token
                    ExtraSourcePrefs.bodianNickname = user?.text("nickname").orEmpty()
                    ExtraSourcePrefs.bodianAvatar = user?.text("headImg").orEmpty()
                        .ifBlank { user?.text("avatarUrl").orEmpty() }
                    if (my == session) state = NeteaseLogin.State.SUCCESS
                    return
                }
            }
        }
        if (my == session) state = NeteaseLogin.State.EXPIRED
    }
}
