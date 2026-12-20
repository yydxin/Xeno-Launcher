/*
 * Folia - Copyright (C) chthollyphile and contributors
 * https://github.com/chthollyphile/folia-major
 *
 * Navidrome / local library / FnMusic source support adapted for
 * XenoLauncher (Android) from Folia's multi-platform design.
 * Folia is distributed under the GNU Affero General Public License
 * version 3 (AGPL-3.0); this file is distributed under the same terms.
 * Server credentials are stored only in the app's private storage.
 */

package me.sorihiko.dango.music

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import me.sorihiko.dango.lyrics.LyricLine
import me.sorihiko.dango.lyrics.Lyrics
import me.sorihiko.dango.lyrics.LyricsProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/** Folia 多平台音源的配置与初始化（Navidrome / 本地 / 飞牛）。 */
object FoliaSources {
    @Volatile var appContext: Context? = null
        private set

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    private fun prefs() = appContext?.getSharedPreferences("folia_sources", Context.MODE_PRIVATE)

    // ---- Navidrome ----
    var navidromeServer: String
        get() = prefs()?.getString("navi_server", "") ?: ""
        set(value) { prefs()?.edit()?.putString("navi_server", value.trim())?.apply() }
    var navidromeUser: String
        get() = prefs()?.getString("navi_user", "") ?: ""
        set(value) { prefs()?.edit()?.putString("navi_user", value.trim())?.apply() }
    var navidromePassword: String
        get() = prefs()?.getString("navi_pass", "") ?: ""
        set(value) { prefs()?.edit()?.putString("navi_pass", value)?.apply() }
    val navidromeConfigured: Boolean
        get() = navidromeServer.isNotBlank() && navidromeUser.isNotBlank()

    fun clearNavidrome() {
        prefs()?.edit()?.remove("navi_server")?.remove("navi_user")?.remove("navi_pass")?.apply()
    }

    // ---- 飞牛音乐 ----
    var fnServer: String
        get() = prefs()?.getString("fn_server", "") ?: ""
        set(value) { prefs()?.edit()?.putString("fn_server", value.trim())?.apply() }
    var fnUser: String
        get() = prefs()?.getString("fn_user", "") ?: ""
        set(value) { prefs()?.edit()?.putString("fn_user", value.trim())?.apply() }
    var fnToken: String
        get() = prefs()?.getString("fn_token", "") ?: ""
        set(value) { prefs()?.edit()?.putString("fn_token", value)?.apply() }
    val fnConfigured: Boolean get() = fnServer.isNotBlank() && fnToken.isNotBlank()

    fun fnDeviceId(): String {
        val existing = prefs()?.getString("fn_device", "") ?: ""
        if (existing.length == 32) return existing
        val bytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val id = bytes.joinToString("") { "%02x".format(it) }
        prefs()?.edit()?.putString("fn_device", id)?.apply()
        return id
    }

    fun clearFn() {
        prefs()?.edit()?.remove("fn_server")?.remove("fn_user")?.remove("fn_token")?.apply()
    }
}

private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

private fun md5Hex(text: String): String =
    MessageDigest.getInstance("MD5").digest(text.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

private fun sha256Hex(text: String): String =
    MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

/** 局域网自建服务器（Navidrome/飞牛 NAS）常用自签名证书：仅对私网地址放行校验。 */
private fun isPrivateHost(host: String): Boolean {
    if (host == "localhost" || host.endsWith(".local")) return true
    val parts = host.split(".").mapNotNull { it.toIntOrNull() }
    if (parts.size != 4) return false
    return parts[0] == 10 || parts[0] == 127 ||
        (parts[0] == 172 && parts[1] in 16..31) ||
        (parts[0] == 192 && parts[1] == 168)
}

private fun openConnection(url: String): HttpURLConnection {
    val conn = URL(url).openConnection() as HttpURLConnection
    if (conn is HttpsURLConnection && isPrivateHost(conn.url.host)) {
        val trustAll = arrayOf<TrustManager>(object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        })
        val ssl = SSLContext.getInstance("TLS").apply { init(null, trustAll, SecureRandom()) }
        conn.sslSocketFactory = ssl.socketFactory
        conn.hostnameVerifier = javax.net.ssl.HostnameVerifier { _, _ -> true }
    }
    conn.connectTimeout = 8000
    conn.readTimeout = 15000
    conn.setRequestProperty("User-Agent", "XenoLauncher")
    return conn
}

private fun httpJson(
    url: String,
    method: String = "GET",
    body: String? = null,
    headers: Map<String, String> = emptyMap()
): JsonObject {
    val conn = openConnection(url)
    try {
        conn.requestMethod = method
        headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
        if (body != null) {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.use { String(it.readBytes(), Charsets.UTF_8) } ?: ""
        if (code !in 200..299) throw SourceAccessException("服务器返回 HTTP $code")
        val parsed = JsonParser().parse(text)
        if (!parsed.isJsonObject) throw SourceAccessException("服务器响应无法解析")
        return parsed.asJsonObject
    } finally {
        conn.disconnect()
    }
}

private fun JsonObject.objOrNull(key: String): JsonObject? =
    get(key)?.takeIf { it.isJsonObject }?.asJsonObject

private fun JsonObject.arrOrNull(key: String): JsonArray? =
    get(key)?.takeIf { it.isJsonArray }?.asJsonArray

/** 歌单/专辑的 Long id -> 原生 id 映射（UI 层用 Long id） */
private object PlaylistIdMap {
    private val map = ConcurrentHashMap<Long, String>()
    fun register(source: MusicSource, kind: String, nativeId: String): Long {
        val id = MusicSources.stableId(source, "$kind:$nativeId")
        map[id] = "$kind:$nativeId"
        return id
    }
    fun lookup(id: Long): Pair<String, String>? =
        map[id]?.let { it.substringBefore(':') to it.substringAfter(':') }
}

// ---------------------------------------------------------------- Navidrome

/** Navidrome（Subsonic / OpenSubsonic API），用户填自己的服务器地址与账号。 */
object NavidromeSource : MusicSourceApi {
    override val source = MusicSource.NAVIDROME

    private fun base(): String {
        val server = FoliaSources.navidromeServer.trim().trimEnd('/')
        if (server.isBlank()) throw SourceAccessException("还没有配置 Navidrome 服务器")
        val withScheme = if (server.startsWith("http://") || server.startsWith("https://")) {
            server
        } else "http://$server"
        return "$withScheme/rest"
    }

    private fun authParams(): String {
        val salt = (1..8).map { "abcdefghijklmnopqrstuvwxyz0123456789".random() }.joinToString("")
        val token = md5Hex(FoliaSources.navidromePassword + salt)
        return "u=${enc(FoliaSources.navidromeUser)}&t=$token&s=$salt&v=1.16.1&c=XenoLauncher&f=json"
    }

    private fun api(path: String, params: String = ""): JsonObject {
        val root = httpJson("${base()}/$path?${authParams()}${if (params.isEmpty()) "" else "&$params"}")
        val resp = root.objOrNull("subsonic-response")
            ?: throw SourceAccessException("Navidrome 响应无法解析")
        if (resp.text("status") != "ok") {
            val message = resp.objOrNull("error")?.text("message")?.ifBlank { null }
            throw SourceAccessException(message ?: "Navidrome 请求失败（检查服务器/账号/密码）")
        }
        return resp
    }

    /** 配置后测试连接（UI 保存时调用，后台线程） */
    fun testConnection(): Boolean = runCatching { api("ping.view"); true }.getOrDefault(false)

    private fun coverUrl(coverArt: String): String =
        if (coverArt.isBlank()) "" else runCatching {
            "${base()}/getCoverArt.view?id=${enc(coverArt)}&size=300&${authParams()}"
        }.getOrDefault("")

    private fun parseTrack(song: JsonObject): NeteaseTrack? {
        val nativeId = song.text("id").ifBlank { return null }
        return NeteaseTrack(
            id = MusicSources.stableId(source, nativeId),
            name = song.text("title").ifBlank { "未知歌曲" },
            artists = listOf(song.text("artist").ifBlank { "未知歌手" }),
            durationMs = song.number("duration") * 1000,
            coverUrl = coverUrl(song.text("coverArt")),
            source = source,
            nativeId = nativeId,
            albumId = song.text("albumId")
        ).apply {
            albumName = song.text("album")
            artistIds = listOf(song.text("artistId"))
        }
    }

    private fun parseTracks(array: JsonArray?): List<NeteaseTrack> =
        array?.mapNotNull { if (it.isJsonObject) parseTrack(it.asJsonObject) else null } ?: emptyList()

    private fun parseAlbum(album: JsonObject): NeteasePlaylist? {
        val nativeId = album.text("id").ifBlank { return null }
        return NeteasePlaylist(
            id = PlaylistIdMap.register(source, "album", nativeId),
            name = album.text("name").ifBlank { "未知专辑" },
            trackCount = album.number("songCount").toInt(),
            coverUrl = coverUrl(album.text("coverArt")),
            owned = false,
            album = true
        )
    }

    override fun search(query: String): List<NeteaseTrack> {
        val resp = api("search3.view", "query=${enc(query)}&songCount=50&albumCount=0&artistCount=0")
        return parseTracks(resp.objOrNull("searchResult3")?.arrOrNull("song"))
    }

    override fun songUrl(track: NeteaseTrack): NeteaseApi.SongUrl =
        NeteaseApi.SongUrl(
            "${base()}/stream.view?id=${enc(track.nativeId)}&${authParams()}",
            trialOnly = false
        )

    override fun lyrics(track: NeteaseTrack): Lyrics? {
        // OpenSubsonic 结构化歌词
        runCatching {
            val resp = api("getLyricsBySongId.view", "id=${enc(track.nativeId)}")
            val structured = resp.objOrNull("lyricsList")?.arrOrNull("structuredLyrics")
                ?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
            val lines = structured?.arrOrNull("line")?.mapNotNull { element ->
                if (!element.isJsonObject) return@mapNotNull null
                val line = element.asJsonObject
                val text = line.text("value").trim()
                if (text.isEmpty()) null else LyricLine(line.number("start"), text)
            }.orEmpty()
            if (lines.isNotEmpty()) return Lyrics(lines, "Navidrome")
        }
        // 旧版 getLyrics（按歌手+歌名）
        val resp = api(
            "getLyrics.view",
            "artist=${enc(track.artists.firstOrNull().orEmpty())}&title=${enc(track.name)}"
        )
        val value = resp.objOrNull("lyrics")?.text("value").orEmpty()
        if (value.isBlank()) return null
        val lines = LyricsProvider.parseLrc(value)
        return if (lines.isEmpty()) null else Lyrics(lines, "Navidrome")
    }

    override fun recommend(): List<NeteasePlaylist> {
        val resp = api("getAlbumList2.view", "type=newest&size=50")
        return resp.objOrNull("albumList2")?.arrOrNull("album")
            ?.mapNotNull { if (it.isJsonObject) parseAlbum(it.asJsonObject) else null } ?: emptyList()
    }

    override fun charts(): List<NeteasePlaylist> {
        val resp = api("getAlbumList2.view", "type=frequent&size=50")
        return resp.objOrNull("albumList2")?.arrOrNull("album")
            ?.mapNotNull { if (it.isJsonObject) parseAlbum(it.asJsonObject) else null } ?: emptyList()
    }

    override fun playlists(): List<NeteasePlaylist> {
        val resp = api("getPlaylists.view")
        return resp.objOrNull("playlists")?.arrOrNull("playlist")?.mapNotNull { element ->
            if (!element.isJsonObject) return@mapNotNull null
            val playlist = element.asJsonObject
            val nativeId = playlist.text("id").ifBlank { return@mapNotNull null }
            NeteasePlaylist(
                id = PlaylistIdMap.register(source, "playlist", nativeId),
                name = playlist.text("name").ifBlank { "未命名歌单" },
                trackCount = playlist.number("songCount").toInt(),
                coverUrl = coverUrl(playlist.text("coverArt")),
                owned = true
            )
        } ?: emptyList()
    }

    override fun playlistTracks(id: Long): List<NeteaseTrack> {
        val (kind, nativeId) = PlaylistIdMap.lookup(id) ?: return emptyList()
        return if (kind == "album") {
            parseTracks(api("getAlbum.view", "id=${enc(nativeId)}").objOrNull("album")?.arrOrNull("song"))
        } else {
            parseTracks(api("getPlaylist.view", "id=${enc(nativeId)}").objOrNull("playlist")?.arrOrNull("entry"))
        }
    }

    override val hasArtists get() = true

    override fun artist(id: String): SourceArtist? {
        val resp = api("getArtist.view", "id=${enc(id)}")
        val artist = resp.objOrNull("artist") ?: return null
        val name = artist.text("name")
        val hot = runCatching {
            parseTracks(api("getTopSongs.view", "artist=${enc(name)}&count=50").objOrNull("topSongs")?.arrOrNull("song"))
        }.getOrDefault(emptyList())
        return SourceArtist(
            source = source,
            id = id,
            name = name,
            picUrl = coverUrl(artist.text("coverArt")),
            alias = emptyList(),
            brief = "",
            songCount = hot.size,
            albumCount = artist.number("albumCount").toInt(),
            hotSongs = hot
        )
    }

    override fun artistAlbums(id: String): List<NeteasePlaylist> {
        val resp = api("getArtist.view", "id=${enc(id)}")
        return resp.objOrNull("artist")?.arrOrNull("album")
            ?.mapNotNull { if (it.isJsonObject) parseAlbum(it.asJsonObject) else null } ?: emptyList()
    }

    override fun findArtist(name: String): String {
        val resp = api("search3.view", "query=${enc(name)}&songCount=0&albumCount=0&artistCount=5")
        val artists = resp.objOrNull("searchResult3")?.arrOrNull("artist") ?: return ""
        val first = artists.firstOrNull { it.isJsonObject }?.asJsonObject ?: return ""
        return first.text("id")
    }

    override fun albumOf(track: NeteaseTrack): NeteasePlaylist? {
        if (track.source != source || track.albumId.isBlank()) return null
        return NeteasePlaylist(
            PlaylistIdMap.register(source, "album", track.albumId),
            MusicSources.albumTitle(track), 0, track.coverUrl, false, album = true
        )
    }

    override val canLike get() = FoliaSources.navidromeConfigured

    override fun likedState(track: NeteaseTrack): Boolean =
        api("getSong.view", "id=${enc(track.nativeId)}").objOrNull("song")?.text("starred")?.isNotBlank() == true

    override fun setLiked(track: NeteaseTrack, like: Boolean) {
        api(if (like) "star.view" else "unstar.view", "id=${enc(track.nativeId)}")
    }
}

// ---------------------------------------------------------------- 本地音乐

/** 本地音乐库（MediaStore），不需要登录。 */
object LocalMusicSource : MusicSourceApi {
    override val source = MusicSource.LOCAL

    private data class LocalEntry(val track: NeteaseTrack, val album: String, val path: String)

    @Volatile private var cache: List<LocalEntry>? = null

    fun invalidate() { cache = null }

    private fun entries(): List<LocalEntry> {
        cache?.let { return it }
        val context = FoliaSources.appContext ?: return emptyList()
        // 无权限时不查 MediaStore 也不缓存空结果：授权后切回来能立即读到，
        // 避免无权限状态残留导致切音源后列表/计数异常
        val permission = if (android.os.Build.VERSION.SDK_INT >= 33) {
            android.Manifest.permission.READ_MEDIA_AUDIO
        } else android.Manifest.permission.READ_EXTERNAL_STORAGE
        if (context.checkSelfPermission(permission) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return emptyList()
        val result = mutableListOf<LocalEntry>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA
        )
        val queried = runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                "${MediaStore.Audio.Media.IS_MUSIC} != 0",
                null,
                "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, mediaId
                    ).toString()
                    val albumId = cursor.getLong(albumIdCol)
                    val album = cursor.getString(albumCol).orEmpty()
                    val artist = cursor.getString(artistCol).orEmpty()
                        .takeIf { it.isNotBlank() && it != "<unknown>" } ?: "未知歌手"
                    val track = NeteaseTrack(
                        id = MusicSources.stableId(source, uri),
                        name = cursor.getString(titleCol).orEmpty().ifBlank { "未知歌曲" },
                        artists = listOf(artist),
                        durationMs = cursor.getLong(durationCol),
                        coverUrl = if (albumId > 0) {
                            "content://media/external/audio/albumart/$albumId"
                        } else "",
                        source = source,
                        nativeId = uri,
                        albumId = album.ifBlank { "未知专辑" }
                    ).apply {
                        albumName = album
                        artistIds = listOf(artist)
                    }
                    result += LocalEntry(
                        track = track,
                        album = album.ifBlank { "未知专辑" },
                        path = if (dataCol >= 0) cursor.getString(dataCol).orEmpty() else ""
                    )
                }
            }
        }
        // 查询失败不缓存，下次切回本地音源时重试
        if (queried.isSuccess) cache = result
        return result
    }

    fun trackCount(): Int = entries().size

    override fun search(query: String): List<NeteaseTrack> {
        val keyword = query.trim().lowercase()
        if (keyword.isEmpty()) return emptyList()
        return entries().filter { entry ->
            entry.track.name.lowercase().contains(keyword) ||
                entry.track.artists.any { it.lowercase().contains(keyword) } ||
                entry.album.lowercase().contains(keyword)
        }.map { it.track }
    }

    override fun songUrl(track: NeteaseTrack): NeteaseApi.SongUrl =
        NeteaseApi.SongUrl(track.nativeId, trialOnly = false)

    override fun lyrics(track: NeteaseTrack): Lyrics? {
        // 同目录同名 .lrc 歌词文件
        val path = entries().firstOrNull { it.track.nativeId == track.nativeId }?.path.orEmpty()
        if (path.isBlank()) return null
        val lrcFile = File(path.substringBeforeLast('.') + ".lrc")
        if (!lrcFile.isFile) return null
        val lines = runCatching {
            LyricsProvider.parseLrc(lrcFile.readText(Charsets.UTF_8))
        }.getOrDefault(emptyList())
        return if (lines.isEmpty()) null else Lyrics(lines, "Local")
    }

    private fun albumPlaylists(): List<NeteasePlaylist> =
        entries().groupBy { it.album }.map { (album, songs) ->
            NeteasePlaylist(
                id = PlaylistIdMap.register(source, "album", album),
                name = album,
                trackCount = songs.size,
                coverUrl = songs.first().track.coverUrl,
                owned = false,
                album = true
            )
        }.sortedBy { it.name.lowercase() }

    override fun recommend(): List<NeteasePlaylist> {
        val all = entries()
        if (all.isEmpty()) return emptyList()
        val allPlaylist = NeteasePlaylist(
            id = PlaylistIdMap.register(source, "all", "all"),
            name = "全部本地歌曲",
            trackCount = all.size,
            coverUrl = all.first().track.coverUrl,
            owned = false
        )
        return listOf(allPlaylist) + albumPlaylists()
    }

    override fun playlists(): List<NeteasePlaylist> = albumPlaylists()

    override fun playlistTracks(id: Long): List<NeteaseTrack> {
        val (kind, nativeId) = PlaylistIdMap.lookup(id) ?: return emptyList()
        return when (kind) {
            "all" -> entries().map { it.track }
            else -> entries().filter { it.album == nativeId }.map { it.track }
        }
    }

    override val hasArtists get() = true

    override fun artist(id: String): SourceArtist? {
        val songs = entries().filter { it.track.artists.firstOrNull() == id }
        if (songs.isEmpty()) return null
        return SourceArtist(
            source = source,
            id = id,
            name = id,
            picUrl = songs.first().track.coverUrl,
            alias = emptyList(),
            brief = "",
            songCount = songs.size,
            albumCount = songs.map { it.album }.distinct().size,
            hotSongs = songs.map { it.track }
        )
    }

    override fun artistAlbums(id: String): List<NeteasePlaylist> =
        entries().filter { it.track.artists.firstOrNull() == id }
            .groupBy { it.album }
            .map { (album, songs) ->
                NeteasePlaylist(
                    PlaylistIdMap.register(source, "album", album),
                    album, songs.size, songs.first().track.coverUrl, false, album = true
                )
            }

    override fun findArtist(name: String): String =
        if (entries().any { it.track.artists.firstOrNull() == name }) name else ""

    override fun albumOf(track: NeteaseTrack): NeteasePlaylist? {
        if (track.source != source) return null
        return NeteasePlaylist(
            PlaylistIdMap.register(source, "album", track.albumId),
            MusicSources.albumTitle(track), 0, track.coverUrl, false, album = true
        )
    }
}

// ---------------------------------------------------------------- 飞牛音乐

/** 飞牛音乐（fnOS NAS 自建服务，协议见 Folia sources/fnmusic/PROTOCOL.md）。 */
object FnMusicSource : MusicSourceApi {
    override val source = MusicSource.FNMUSIC

    /** 服务器地址归一化：局域网 IP / 带协议地址 / 纯 FN ID */
    fun normalizeServer(input: String): String {
        val value = input.trim().trimEnd('/')
        if (value.isBlank()) return ""
        if (value.startsWith("http://") || value.startsWith("https://")) return value
        val host = value.substringBefore(':').substringBefore('/')
        return if (host.contains('.') || value.contains(':')) "http://$value"
        else "https://$value.5ddd.com"
    }

    private fun base(): String {
        val server = normalizeServer(FoliaSources.fnServer)
        if (server.isBlank()) throw SourceAccessException("还没有配置飞牛音乐服务器")
        return "$server/music/api/v1"
    }

    /** 登录并保存 token（UI 调用，后台线程）；成功返回昵称 */
    fun login(server: String, username: String, password: String): String {
        val origin = normalizeServer(server)
        val body = JsonObject().apply {
            addProperty("username", username.trim())
            addProperty("password", sha256Hex(password))
            addProperty("deviceId", FoliaSources.fnDeviceId())
        }.toString()
        val root = httpJson("$origin/music/api/v1/user/password-login", "POST", body)
        val data = envelope(root)
        val token = data.text("userToken").ifBlank {
            throw SourceAccessException("飞牛音乐登录失败（检查服务器/账号/密码）")
        }
        FoliaSources.fnServer = origin
        FoliaSources.fnUser = username.trim()
        FoliaSources.fnToken = token
        return data.objOrNull("user")?.text("nickname")?.ifBlank { null }
            ?: data.objOrNull("user")?.text("username")?.ifBlank { null }
            ?: username.trim()
    }

    fun logout() {
        runCatching { request("/user/logout", "POST", "{}") }
        FoliaSources.clearFn()
    }

    private fun envelope(root: JsonObject): JsonObject {
        val code = root.number("code")
        if (code != 0L && code != 200L) {
            throw SourceAccessException(root.text("msg").ifBlank { "飞牛音乐请求失败（code=$code）" })
        }
        return root.objOrNull("data") ?: JsonObject()
    }

    private fun request(path: String, method: String = "GET", body: String? = null): JsonObject {
        if (FoliaSources.fnToken.isBlank()) throw SourceAccessException("还没有登录飞牛音乐")
        return envelope(
            httpJson(
                base() + path, method, body,
                mapOf("Cookie" to "music-token=${FoliaSources.fnToken}")
            )
        )
    }

    private fun coverUrl(coverId: String): String =
        if (coverId.isBlank()) "" else runCatching {
            "${base()}/static/cover?coverId=${enc(coverId)}"
        }.getOrDefault("")

    private fun parseTrack(song: JsonObject): NeteaseTrack? {
        val guid = song.text("guid").ifBlank { return null }
        val artistArray = song.arrOrNull("artists")
        val artists = artistArray?.mapNotNull {
            if (it.isJsonObject) it.asJsonObject.text("name").ifBlank { null } else null
        }.orEmpty()
        val artistIds = artistArray?.map {
            if (it.isJsonObject) it.asJsonObject.text("guid") else ""
        }.orEmpty()
        val album = song.objOrNull("album")
        return NeteaseTrack(
            id = MusicSources.stableId(source, guid),
            name = song.text("title").ifBlank { "未知歌曲" },
            artists = artists.ifEmpty { listOf("未知歌手") },
            durationMs = song.number("duration"),
            coverUrl = coverUrl(song.text("coverId").ifBlank { album?.text("coverId").orEmpty() }),
            source = source,
            nativeId = guid,
            albumId = album?.text("guid").orEmpty()
        ).apply {
            albumName = album?.text("name").orEmpty()
            this.artistIds = artistIds
        }
    }

    /** 响应里找歌曲数组（list/tracks/songs 等字段，递归一层） */
    private fun extractTracks(data: JsonObject): List<NeteaseTrack> {
        fun fromArray(array: JsonArray?): List<NeteaseTrack> =
            array?.mapNotNull { if (it.isJsonObject) parseTrack(it.asJsonObject) else null }
                ?.filter { it.name != "未知歌曲" || it.durationMs > 0 } ?: emptyList()
        for (key in listOf("list", "tracks", "songs", "items")) {
            val tracks = fromArray(data.arrOrNull(key))
            if (tracks.isNotEmpty()) return tracks
        }
        for ((_, value) in data.entrySet()) {
            if (value.isJsonObject) {
                val tracks = extractTracks(value.asJsonObject)
                if (tracks.isNotEmpty()) return tracks
            }
        }
        return emptyList()
    }

    private fun parseAlbum(album: JsonObject): NeteasePlaylist? {
        val guid = album.text("guid").ifBlank { return null }
        return NeteasePlaylist(
            id = PlaylistIdMap.register(source, "album", guid),
            name = album.text("name").ifBlank { "未知专辑" },
            trackCount = album.number("trackCount").toInt(),
            coverUrl = coverUrl(album.text("coverId")),
            owned = false,
            album = true
        )
    }

    override fun search(query: String): List<NeteaseTrack> =
        extractTracks(request("/search/track?q=${enc(query)}&page=1&size=50"))

    override fun songUrl(track: NeteaseTrack): NeteaseApi.SongUrl =
        NeteaseApi.SongUrl(
            url = "${base()}/track/stream?guid=${enc(track.nativeId)}",
            trialOnly = false,
            headers = mapOf("Cookie" to "music-token=${FoliaSources.fnToken}")
        )

    override fun lyrics(track: NeteaseTrack): Lyrics? {
        val data = request("/lyric/list?trackGUID=${enc(track.nativeId)}")
        val list = data.arrOrNull("list")?.takeIf { it.size() > 0 } ?: return null
        val preferred = data.number("preferred").toInt()
        val item = list.get(preferred.coerceIn(0, (list.size() - 1).coerceAtLeast(0)))?.takeIf { it.isJsonObject }?.asJsonObject
            ?: list.firstOrNull { it.isJsonObject }?.asJsonObject ?: return null
        val text = listOf("lyric", "lyrics", "content", "text")
            .firstNotNullOfOrNull { key -> item.text(key).ifBlank { null } } ?: return null
        val lines = LyricsProvider.parseLrc(text)
        return if (lines.isEmpty()) null else Lyrics(lines, "FnMusic")
    }

    override fun recommend(): List<NeteasePlaylist> {
        val data = request("/album/list?page=1&size=50")
        return data.arrOrNull("list")?.mapNotNull {
            if (it.isJsonObject) parseAlbum(it.asJsonObject) else null
        } ?: emptyList()
    }

    override fun playlists(): List<NeteasePlaylist> {
        val data = request("/playlist/list?page=1&size=50")
        return data.arrOrNull("list")?.mapNotNull { element ->
            if (!element.isJsonObject) return@mapNotNull null
            val playlist = element.asJsonObject
            val guid = playlist.text("guid").ifBlank { return@mapNotNull null }
            NeteasePlaylist(
                id = PlaylistIdMap.register(source, "playlist", guid),
                name = playlist.text("name").ifBlank { "未命名歌单" },
                trackCount = playlist.number("trackCount").toInt(),
                coverUrl = coverUrl(playlist.text("coverId")),
                owned = true
            )
        } ?: emptyList()
    }

    override fun playlistTracks(id: Long): List<NeteaseTrack> {
        val (kind, nativeId) = PlaylistIdMap.lookup(id) ?: return emptyList()
        val path = if (kind == "album") "/album/detail?id=${enc(nativeId)}"
        else "/playlist/detail?id=${enc(nativeId)}"
        return extractTracks(request(path))
    }

    override val hasArtists get() = true

    override fun artist(id: String): SourceArtist? {
        val data = request("/artist/detail?id=${enc(id)}")
        val artist = data.objOrNull("artist") ?: data
        val name = artist.text("name").ifBlank { return null }
        return SourceArtist(
            source = source,
            id = id,
            name = name,
            picUrl = coverUrl(artist.text("coverId")),
            alias = emptyList(),
            brief = "",
            songCount = artist.number("trackCount").toInt(),
            albumCount = artist.number("albumCount").toInt(),
            hotSongs = extractTracks(data)
        )
    }

    override fun findArtist(name: String): String {
        val data = request("/search/artist?q=${enc(name)}&page=1&size=5")
        val first = data.arrOrNull("list")?.firstOrNull { it.isJsonObject }?.asJsonObject ?: return ""
        return first.text("guid")
    }

    override fun albumOf(track: NeteaseTrack): NeteasePlaylist? {
        if (track.source != source || track.albumId.isBlank()) return null
        return NeteasePlaylist(
            PlaylistIdMap.register(source, "album", track.albumId),
            MusicSources.albumTitle(track), 0, track.coverUrl, false, album = true
        )
    }

    override val canLike get() = FoliaSources.fnConfigured

    override fun likedState(track: NeteaseTrack): Boolean =
        extractTracks(request("/favorite-track/list?page=1&size=200"))
            .any { it.nativeId == track.nativeId }

    override fun setLiked(track: NeteaseTrack, like: Boolean) {
        val body = JsonObject().apply { addProperty("trackGUID", track.nativeId) }.toString()
        request(if (like) "/favorite-track/create" else "/favorite-track/delete", "POST", body)
    }
}
