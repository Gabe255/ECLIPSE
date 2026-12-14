package com.eclipse.launcher.core.art

import com.eclipse.launcher.BuildConfig
import com.eclipse.launcher.core.data.GameEntity
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * ScreenScraper (screenscraper.fr): art plus game info (description, genre, year, developer, players).
 * It needs two logins: a developer login for the app, built in from a GitHub secret (never in the code),
 * and the user's own free account, typed in Settings and stored encrypted.
 */
class ScreenScraper(
    private val user: String?, private val password: String?,
    devId: String? = null, devPassword: String? = null,
) {
    /** The app's developer login: the one built in from GitHub secrets, or else one typed into Settings. */
    private val devId = BuildConfig.SS_DEVID.ifEmpty { devId.orEmpty() }
    private val devPassword = if (BuildConfig.SS_DEVID.isNotEmpty()) BuildConfig.SS_DEVPASSWORD else devPassword.orEmpty()

    data class Result(
        val cover: String?, val hero: String?, val logo: String?,
        val description: String?, val genre: String?, val year: Int?, val developer: String?, val players: String?,
    )

    companion object {
        val devConfigured get() = BuildConfig.SS_DEVID.isNotEmpty() && BuildConfig.SS_DEVPASSWORD.isNotEmpty()

        /** ECLIPSE system id → ScreenScraper system id. */
        val systems = mapOf(
            "nes" to 3, "snes" to 4, "n64" to 14, "gc" to 13, "wii" to 16, "wiiu" to 18, "switch" to 225,
            "gb" to 9, "gbc" to 10, "gba" to 12, "nds" to 15, "3ds" to 17,
            "psx" to 57, "ps2" to 58, "ps3" to 59, "psp" to 61, "psvita" to 62,
            "xbox" to 32, "xbox360" to 33,
            "genesis" to 1, "sms" to 2, "gg" to 21, "segacd" to 20, "32x" to 19, "saturn" to 22, "dreamcast" to 23,
            "arcade" to 75, "pce" to 31, "atari2600" to 26, "lynx" to 28, "ngp" to 82, "ws" to 45, "dos" to 135,
            "amiga" to 64, "c64" to 66, "3do" to 29, "virtualboy" to 11, "pokemini" to 211, "gameandwatch" to 52, "neogeo" to 142, "neogeocd" to 70,
            "sg1000" to 109, "atari5200" to 40, "atari7800" to 41, "jaguar" to 27, "atarist" to 42, "colecovision" to 48, "intellivision" to 115,
            "vectrex" to 102, "msx" to 113, "zxspectrum" to 76, "scummvm" to 123,
        )
        private const val API = "https://api.screenscraper.fr/api2"
    }

    val usable get() = devId.isNotEmpty() && devPassword.isNotEmpty()

    private fun auth(): String {
        val b = StringBuilder("devid=${enc(devId)}&devpassword=${enc(devPassword)}&softname=ECLIPSE&output=json")
        if (!user.isNullOrBlank() && !password.isNullOrBlank()) b.append("&ssid=${enc(user)}&sspassword=${enc(password)}")
        return b.toString()
    }

    /** Checks both logins against ScreenScraper and says plainly what happened. Never throws. */
    fun check(): String {
        if (!usable) return "Add a developer ID and password first."
        return try {
            val body = get("$API/ssuserInfos.php?${auth()}") ?: return "ScreenScraper didn't answer."
            val u = JSONObject(body).optJSONObject("response")?.optJSONObject("ssuser")
            when {
                u == null -> "Developer login works."
                user.isNullOrBlank() -> "Developer login works. Sign in with your own account for more lookups a day."
                else -> "Connected as ${u.optString("id", user)}. Lookups today: ${u.optString("requeststoday", "0")} of ${u.optString("maxrequestsperday", "?")}."
            }
        } catch (e: org.json.JSONException) {
            "ScreenScraper said the login is wrong. Check the user name and password."
        } catch (e: Exception) {
            e.message ?: "Couldn't reach ScreenScraper."
        }
    }

    /** Looks a game up by file name and size, then by title. Null when ScreenScraper doesn't know it. */
    fun lookup(g: GameEntity): Result? {
        val sys = systems[g.systemId] ?: return null
        val params = auth() + "&systemeid=$sys"
        val byFile = "$params&romtype=rom&romnom=${enc(g.fileName)}" + (if (g.sizeBytes > 0) "&romtaille=${g.sizeBytes}" else "")
        val body = get("$API/jeuInfos.php?$byFile") ?: get("$API/jeuInfos.php?$params&romtype=rom&romnom=${enc(g.title)}") ?: return null
        val jeu = runCatching { JSONObject(body) }.getOrNull()?.optJSONObject("response")?.optJSONObject("jeu") ?: return null
        return parse(jeu, g.region)
    }

    private fun parse(jeu: JSONObject, region: String?): Result {
        val lang = Locale.getDefault().language
        val regions = listOfNotNull(regionCode(region), "us", "wor", "eu", "ss", "jp")
        val medias = jeu.optJSONArray("medias") ?: JSONArray()
        fun media(vararg types: String): String? {
            for (t in types) {
                val list = (0 until medias.length()).map { medias.getJSONObject(it) }.filter { it.optString("type") == t }
                if (list.isEmpty()) continue
                val pick = regions.firstNotNullOfOrNull { r -> list.firstOrNull { it.optString("region") == r } } ?: list.first()
                pick.optString("url").takeIf { it.startsWith("https://") }?.let { return it }
            }
            return null
        }
        fun texts(key: String): String? {
            val arr = jeu.optJSONArray(key) ?: return null
            val all = (0 until arr.length()).map { arr.getJSONObject(it) }
            return (all.firstOrNull { it.optString("langue") == lang } ?: all.firstOrNull { it.optString("langue") == "en" } ?: all.firstOrNull())
                ?.optString("text")?.trim()?.takeIf { it.isNotEmpty() }
        }
        val genre = jeu.optJSONArray("genres")?.let { arr ->
            (0 until minOf(arr.length(), 2)).mapNotNull { i ->
                val noms = arr.getJSONObject(i).optJSONArray("noms") ?: return@mapNotNull null
                val all = (0 until noms.length()).map { noms.getJSONObject(it) }
                (all.firstOrNull { it.optString("langue") == lang } ?: all.firstOrNull { it.optString("langue") == "en" })?.optString("text")
            }.filter { it.isNotBlank() }.joinToString(", ").ifEmpty { null }
        }
        val year = jeu.optJSONArray("dates")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.getJSONObject(it).optString("text").take(4).toIntOrNull() }.minOrNull()
        }
        return Result(
            cover = media("box-2D"), hero = media("fanart", "ss"), logo = media("wheel-hd", "wheel"),
            description = texts("synopsis"), genre = genre, year = year,
            developer = jeu.optJSONObject("developpeur")?.optString("text")?.takeIf { it.isNotBlank() },
            players = jeu.optJSONObject("joueurs")?.optString("text")?.takeIf { it.isNotBlank() },
        )
    }

    private fun regionCode(r: String?) = when (r?.lowercase()) {
        "usa", "us" -> "us"; "europe", "eu" -> "eu"; "japan", "jp" -> "jp"; "world" -> "wor"; else -> null
    }

    fun download(url: String): ByteArray? = getBytes(url)

    private fun get(url: String): String? = getBytes(url)?.let { String(it) }

    private fun getBytes(url: String): ByteArray? {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000; c.readTimeout = 30_000
        c.setRequestProperty("User-Agent", "ECLIPSE-launcher")
        return try {
            when (c.responseCode) {
                200 -> c.inputStream.use { it.readBytes() }
                404 -> null
                401 -> error("ScreenScraper is closed to apps right now. Try again later.")
                403 -> error("ScreenScraper refused the login. Check the developer ID, user name and passwords.")
                423 -> error("ScreenScraper's servers are down. Try again later.")
                426 -> error("ScreenScraper blocked this app version.")
                429, 430, 431 -> error("ScreenScraper's limit for today is used up. Try again tomorrow.")
                else -> error("ScreenScraper error ${c.responseCode}")
            }
        } finally { c.disconnect() }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}
