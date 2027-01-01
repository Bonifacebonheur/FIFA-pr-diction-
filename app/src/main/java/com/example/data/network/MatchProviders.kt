package com.example.data.network

import com.example.data.model.ApiProviderType
import com.example.data.model.MatchDataset
import com.example.data.model.MatchItem
import com.example.data.model.MatchStatus
import com.example.data.model.ProviderOptions
import com.example.data.model.RawAppConfig
import com.example.data.model.TeamScore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

interface MatchProvider {
    suspend fun fetchData(): MatchDataset
}

private val SCORE_REGEX = Regex("""^(\d+)\s*[-:]\s*(\d+)$""")

fun parseScoreString(raw: String?): TeamScore? {
    if (raw.isNullOrBlank()) return null
    val match = SCORE_REGEX.matchEntire(raw.trim()) ?: return null
    val h = match.groupValues[1].toIntOrNull() ?: return null
    val a = match.groupValues[2].toIntOrNull() ?: return null
    return TeamScore(h, a)
}

fun parseIsoTimestampMillis(raw: String?): Long {
    if (raw.isNullOrBlank()) return System.currentTimeMillis()
    val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd HH:mm:ss"
    )
    for (pattern in patterns) {
        try {
            val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                if (pattern.endsWith("'Z'") || !pattern.contains("X")) {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
            }
            val parsed = sdf.parse(raw)
            if (parsed != null) return parsed.time
        } catch (_: Exception) {
            // try next pattern
        }
    }
    return System.currentTimeMillis()
}

private fun buildHttpClient(): OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(20, TimeUnit.SECONDS)
    .build()

/**
 * Adaptateur BetsAPI (v3) pour Esoccer / FIFA Virtual.
 */
class BetsApiProvider(
    private val apiKey: String,
    private val options: ProviderOptions,
    private val client: OkHttpClient = buildHttpClient()
) : MatchProvider {

    private val baseUrl = "https://api.b365api.com/v3/events"

    private suspend fun fetchEvents(endpoint: String): JSONArray = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) throw IOException("Clé API BetsAPI manquante.")
        val urlBuilder = "$baseUrl/$endpoint".toHttpUrlOrNull()?.newBuilder()
            ?: throw IOException("URL BetsAPI invalide.")
        urlBuilder.addQueryParameter("sport_id", "1")
        urlBuilder.addQueryParameter("token", apiKey)
        if (options.betsapiLeagueId.isNotBlank()) {
            urlBuilder.addQueryParameter("league_id", options.betsapiLeagueId.trim())
        }

        val request = Request.Builder()
            .url(urlBuilder.build())
            .header("Accept", "application/json")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Erreur BetsAPI HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty()
            val json = JSONObject(body)
            if (json.optInt("success", 0) != 1) {
                val errMsg = json.optString("error").ifBlank { "Réponse invalide de BetsAPI" }
                throw IOException(errMsg)
            }
            json.optJSONArray("results") ?: JSONArray()
        }
    }

    private fun normalize(raw: JSONObject, status: MatchStatus): MatchItem {
        val scoreFT = if (status == MatchStatus.FINISHED) parseScoreString(raw.optString("ss")) else null
        var scoreHT: TeamScore? = null
        if (status == MatchStatus.FINISHED) {
            val scoresObj = raw.optJSONObject("scores")
            val firstHalf = scoresObj?.optJSONObject("1")
            if (firstHalf != null) {
                val h = firstHalf.optString("home").toIntOrNull()
                val a = firstHalf.optString("away").toIntOrNull()
                if (h != null && a != null) scoreHT = TeamScore(h, a)
            }
        }
        val unixSec = raw.optLong("time", 0L)
        val kickoff = if (unixSec > 0L) unixSec * 1000L else System.currentTimeMillis()
        val leagueName = raw.optJSONObject("league")?.optString("name").orEmpty()
            .ifBlank { "FIFA Virtual" }
        val homeName = raw.optJSONObject("home")?.optString("name").orEmpty()
            .ifBlank { "Domicile" }
        val awayName = raw.optJSONObject("away")?.optString("name").orEmpty()
            .ifBlank { "Extérieur" }

        return MatchItem(
            id = "betsapi_${raw.optString("id")}",
            league = leagueName,
            kickoffMillis = kickoff,
            status = status,
            homeTeam = homeName,
            awayTeam = awayName,
            scoreFT = scoreFT,
            scoreHT = scoreHT
        )
    }

    private fun shouldKeep(raw: JSONObject): Boolean {
        if (options.betsapiLeagueId.isNotBlank()) return true
        val league = raw.optJSONObject("league")?.optString("name").orEmpty().lowercase(Locale.US)
        return league.contains("esoccer") || league.contains("fifa") || league.contains("virtual")
    }

    override suspend fun fetchData(): MatchDataset = coroutineScope {
        val upDef = async { fetchEvents("upcoming") }
        val endDef = async { fetchEvents("ended") }
        val upcomingRaw = upDef.await()
        val endedRaw = endDef.await()

        val upcoming = buildList {
            for (i in 0 until upcomingRaw.length()) {
                val item = upcomingRaw.optJSONObject(i) ?: continue
                if (shouldKeep(item)) add(normalize(item, MatchStatus.UPCOMING))
            }
        }
        val finished = buildList {
            for (i in 0 until endedRaw.length()) {
                val item = endedRaw.optJSONObject(i) ?: continue
                if (shouldKeep(item)) add(normalize(item, MatchStatus.FINISHED))
            }
        }
        MatchDataset(upcoming, finished)
    }
}

/**
 * Adaptateur API-Football (API-Sports v3).
 */
class ApiFootballProvider(
    private val apiKey: String,
    private val options: ProviderOptions,
    private val client: OkHttpClient = buildHttpClient()
) : MatchProvider {

    private val baseUrl = "https://v3.football.api-sports.io/fixtures"

    private suspend fun fetchFixtures(extraParam: Pair<String, String>): JSONArray =
        withContext(Dispatchers.IO) {
            if (apiKey.isBlank()) throw IOException("Clé API-Football manquante.")
            if (options.apiFootballLeagueId.isBlank()) {
                throw IOException("Veuillez indiquer l’ID de ligue virtuelle dans la configuration API-Football.")
            }
            val urlBuilder = baseUrl.toHttpUrlOrNull()?.newBuilder()
                ?: throw IOException("URL API-Football invalide.")
            urlBuilder.addQueryParameter("league", options.apiFootballLeagueId.trim())
            urlBuilder.addQueryParameter("season", options.apiFootballSeason.trim().ifBlank { "2026" })
            urlBuilder.addQueryParameter(extraParam.first, extraParam.second)

            val request = Request.Builder()
                .url(urlBuilder.build())
                .header("x-apisports-key", apiKey)
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Erreur API-Football HTTP ${response.code}")
                }
                val json = JSONObject(response.body?.string().orEmpty())
                val errors = json.opt("errors")
                if (errors is JSONObject && errors.length() > 0) {
                    val firstKey = errors.keys().next()
                    throw IOException(errors.optString(firstKey, "Erreur API-Football"))
                } else if (errors is JSONArray && errors.length() > 0) {
                    throw IOException(errors.optString(0, "Erreur API-Football"))
                }
                json.optJSONArray("response") ?: JSONArray()
            }
        }

    private fun normalize(item: JSONObject): MatchItem {
        val fixture = item.optJSONObject("fixture") ?: JSONObject()
        val short = fixture.optJSONObject("status")?.optString("short").orEmpty()
        val isFinished = short in setOf("FT", "AET", "PEN")
        val status = if (isFinished) MatchStatus.FINISHED else MatchStatus.UPCOMING

        val goals = item.optJSONObject("goals")
        val scoreFT = if (isFinished && goals != null && !goals.isNull("home") && !goals.isNull("away")) {
            TeamScore(goals.optInt("home"), goals.optInt("away"))
        } else null

        val halftime = item.optJSONObject("score")?.optJSONObject("halftime")
        val scoreHT = if (isFinished && halftime != null && !halftime.isNull("home") && !halftime.isNull("away")) {
            TeamScore(halftime.optInt("home"), halftime.optInt("away"))
        } else null

        val teams = item.optJSONObject("teams")
        return MatchItem(
            id = "apifootball_${fixture.optLong("id")}",
            league = item.optJSONObject("league")?.optString("name").orEmpty().ifBlank { "FIFA Virtual" },
            kickoffMillis = parseIsoTimestampMillis(fixture.optString("date")),
            status = status,
            homeTeam = teams?.optJSONObject("home")?.optString("name").orEmpty().ifBlank { "Domicile" },
            awayTeam = teams?.optJSONObject("away")?.optString("name").orEmpty().ifBlank { "Extérieur" },
            scoreFT = scoreFT,
            scoreHT = scoreHT
        )
    }

    override suspend fun fetchData(): MatchDataset = coroutineScope {
        val upDef = async { fetchFixtures("next" to "30") }
        val finDef = async { fetchFixtures("last" to "60") }
        val upArr = upDef.await()
        val finArr = finDef.await()

        val upcoming = buildList {
            for (i in 0 until upArr.length()) {
                upArr.optJSONObject(i)?.let { add(normalize(it)) }
            }
        }
        val finished = buildList {
            for (i in 0 until finArr.length()) {
                finArr.optJSONObject(i)?.let { add(normalize(it)) }
            }
        }
        MatchDataset(upcoming, finished)
    }
}

/**
 * Adaptateur générique REST JSON configurable par l'utilisateur.
 */
class CustomJsonProvider(
    private val apiKey: String,
    private val options: ProviderOptions,
    private val client: OkHttpClient = buildHttpClient()
) : MatchProvider {

    private suspend fun fetchJsonArray(url: String): JSONArray = withContext(Dispatchers.IO) {
        if (url.isBlank()) throw IOException("URL personnalisée manquante dans la configuration.")
        val parsedUrl = url.toHttpUrlOrNull() ?: throw IOException("URL personnalisée invalide : $url")
        if (parsedUrl.scheme != "https") {
            throw IOException("Pour votre sécurité, l’URL personnalisée doit utiliser HTTPS.")
        }

        val reqBuilder = Request.Builder()
            .url(parsedUrl)
            .header("Accept", "application/json")
        if (apiKey.isNotBlank()) {
            val headerName = options.customAuthHeader.trim().ifBlank { "x-api-key" }
            val headerValue = if (headerName.equals("Authorization", ignoreCase = true) && !apiKey.startsWith("Bearer ", ignoreCase = true)) {
                "Bearer $apiKey"
            } else {
                apiKey
            }
            reqBuilder.header(headerName, headerValue)
        }

        client.newCall(reqBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Erreur fournisseur personnalisé HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty().trim()
            if (body.startsWith("[")) {
                JSONArray(body)
            } else {
                val obj = JSONObject(body)
                obj.optJSONArray("matches") ?: obj.optJSONArray("results") ?: JSONArray()
            }
        }
    }

    private fun parseScore(raw: JSONObject, objKey: String, strKey: String): TeamScore? {
        val obj = raw.optJSONObject(objKey)
        if (obj != null && obj.has("home") && obj.has("away") && !obj.isNull("home") && !obj.isNull("away")) {
            return TeamScore(obj.optInt("home"), obj.optInt("away"))
        }
        return parseScoreString(raw.optString(strKey))
    }

    private fun normalize(raw: JSONObject, fallbackStatus: MatchStatus): MatchItem {
        val statusStr = raw.optString("status").uppercase(Locale.US)
        val status = when (statusStr) {
            "FINISHED", "FT", "ENDED" -> MatchStatus.FINISHED
            "LIVE", "IN_PLAY" -> MatchStatus.LIVE
            "UPCOMING", "NS", "SCHEDULED" -> MatchStatus.UPCOMING
            else -> fallbackStatus
        }
        return MatchItem(
            id = "custom_${raw.optString("id")}",
            league = raw.optString("league").ifBlank { "FIFA Virtual" },
            kickoffMillis = parseIsoTimestampMillis(raw.optString("kickoff").ifBlank { raw.optString("date") }),
            status = status,
            homeTeam = raw.optString("homeTeam").ifBlank { "Domicile" },
            awayTeam = raw.optString("awayTeam").ifBlank { "Extérieur" },
            scoreFT = parseScore(raw, "scoreFT", "score"),
            scoreHT = parseScore(raw, "scoreHT", "halftimeScore")
        )
    }

    override suspend fun fetchData(): MatchDataset = coroutineScope {
        val upDef = async { fetchJsonArray(options.customUpcomingUrl) }
        val resDef = async { fetchJsonArray(options.customResultsUrl) }
        val upArr = upDef.await()
        val resArr = resDef.await()

        val upcoming = buildList {
            for (i in 0 until upArr.length()) {
                upArr.optJSONObject(i)?.let { add(normalize(it, MatchStatus.UPCOMING)) }
            }
        }
        val finished = buildList {
            for (i in 0 until resArr.length()) {
                resArr.optJSONObject(i)?.let { add(normalize(it, MatchStatus.FINISHED)) }
            }
        }
        MatchDataset(upcoming, finished)
    }
}

/**
 * Données de démonstration strictement isolées du mode réel.
 * Inclut volontairement une équipe ("Inter (Rookie)") avec moins de 5 matchs
 * pour démontrer le blocage automatique anti-prédiction aveugle.
 */
class DemoProvider : MatchProvider {
    override suspend fun fetchData(): MatchDataset {
        val now = System.currentTimeMillis()
        val min = 60_000L
        val hr = 60L * min

        val finished = listOf(
            // Matchs historiques récents pour Real Madrid (Vortex), Man City (Kira), Bayern (Nova), PSG (Luno), Liverpool (Zed), Arsenal (Milo), Barcelona (Soren)
            MatchItem("demo_f1", "Esoccer Battle - 8 mins", now - 14 * hr, MatchStatus.FINISHED, "Real Madrid (Vortex)", "Man City (Kira)", TeamScore(3, 1), TeamScore(2, 0)),
            MatchItem("demo_f2", "Esoccer Battle - 8 mins", now - 12 * hr, MatchStatus.FINISHED, "Bayern (Nova)", "Real Madrid (Vortex)", TeamScore(2, 2), TeamScore(1, 1)),
            MatchItem("demo_f3", "Esoccer Battle - 8 mins", now - 10 * hr, MatchStatus.FINISHED, "Real Madrid (Vortex)", "PSG (Luno)", TeamScore(2, 1), TeamScore(0, 1)),
            MatchItem("demo_f4", "Esoccer Battle - 8 mins", now - 8 * hr, MatchStatus.FINISHED, "Liverpool (Zed)", "Real Madrid (Vortex)", TeamScore(1, 3), TeamScore(1, 1)),
            MatchItem("demo_f5", "Esoccer Battle - 8 mins", now - 6 * hr, MatchStatus.FINISHED, "Real Madrid (Vortex)", "Arsenal (Milo)", TeamScore(4, 2), TeamScore(1, 1)),
            MatchItem("demo_f6", "Esoccer Battle - 8 mins", now - 4 * hr, MatchStatus.FINISHED, "Real Madrid (Vortex)", "Barcelona (Soren)", TeamScore(1, 0), TeamScore(0, 0)),

            MatchItem("demo_f7", "Esoccer Battle - 8 mins", now - 13 * hr, MatchStatus.FINISHED, "Man City (Kira)", "PSG (Luno)", TeamScore(3, 2), TeamScore(1, 1)),
            MatchItem("demo_f8", "Esoccer Battle - 8 mins", now - 11 * hr, MatchStatus.FINISHED, "Arsenal (Milo)", "Man City (Kira)", TeamScore(1, 2), TeamScore(0, 1)),
            MatchItem("demo_f9", "Esoccer Battle - 8 mins", now - 9 * hr, MatchStatus.FINISHED, "Man City (Kira)", "Liverpool (Zed)", TeamScore(2, 2), TeamScore(0, 1)),
            MatchItem("demo_f10", "Esoccer Battle - 8 mins", now - 7 * hr, MatchStatus.FINISHED, "Barcelona (Soren)", "Man City (Kira)", TeamScore(2, 3), TeamScore(1, 1)),

            MatchItem("demo_f11", "Esoccer Battle - 8 mins", now - 11 * hr, MatchStatus.FINISHED, "Bayern (Nova)", "Liverpool (Zed)", TeamScore(1, 1), TeamScore(0, 0)),
            MatchItem("demo_f12", "Esoccer Battle - 8 mins", now - 9 * hr, MatchStatus.FINISHED, "PSG (Luno)", "Bayern (Nova)", TeamScore(2, 3), TeamScore(1, 1)),
            MatchItem("demo_f13", "Esoccer Battle - 8 mins", now - 7 * hr, MatchStatus.FINISHED, "Bayern (Nova)", "Arsenal (Milo)", TeamScore(2, 0), TeamScore(1, 0)),
            MatchItem("demo_f14", "Esoccer Battle - 8 mins", now - 5 * hr, MatchStatus.FINISHED, "Barcelona (Soren)", "Bayern (Nova)", TeamScore(1, 2), TeamScore(0, 1)),

            MatchItem("demo_f15", "Esoccer Battle - 8 mins", now - 5 * hr, MatchStatus.FINISHED, "PSG (Luno)", "Arsenal (Milo)", TeamScore(3, 1), TeamScore(1, 0)),
            MatchItem("demo_f16", "Esoccer Battle - 8 mins", now - 4 * hr, MatchStatus.FINISHED, "Liverpool (Zed)", "Barcelona (Soren)", TeamScore(2, 2), TeamScore(1, 1)),
            MatchItem("demo_f17", "Esoccer Battle - 8 mins", now - 3 * hr, MatchStatus.FINISHED, "PSG (Luno)", "Liverpool (Zed)", TeamScore(1, 2), TeamScore(0, 1)),
            MatchItem("demo_f18", "Esoccer Battle - 8 mins", now - 2 * hr, MatchStatus.FINISHED, "Bayern (Nova)", "Barcelona (Soren)", TeamScore(3, 1), TeamScore(1, 0)),
            MatchItem("demo_f19", "Esoccer Battle - 8 mins", now - 1 * hr, MatchStatus.FINISHED, "Man City (Kira)", "Bayern (Nova)", TeamScore(2, 1), TeamScore(1, 1)),

            // Équipe récente avec seulement 1 match (prédiction volontairement bloquée)
            MatchItem("demo_f20", "Esoccer Battle - 8 mins", now - 90 * min, MatchStatus.FINISHED, "Inter (Rookie)", "Arsenal (Milo)", TeamScore(0, 2), TeamScore(0, 1)),

            // Matchs démo déjà terminés permettant d'afficher immédiatement la réconciliation si présents
            MatchItem("demo_s1", "Esoccer Battle - 8 mins", now - 50 * min, MatchStatus.FINISHED, "Real Madrid (Vortex)", "Bayern (Nova)", TeamScore(3, 1), TeamScore(1, 0)),
            MatchItem("demo_s2", "Esoccer Battle - 8 mins", now - 40 * min, MatchStatus.FINISHED, "Man City (Kira)", "Arsenal (Milo)", TeamScore(2, 0), TeamScore(1, 0)),
            MatchItem("demo_s3", "Esoccer Battle - 8 mins", now - 30 * min, MatchStatus.FINISHED, "PSG (Luno)", "Barcelona (Soren)", TeamScore(2, 2), TeamScore(0, 2))
        )

        val upcoming = listOf(
            MatchItem("demo_u1", "Esoccer Battle - 8 mins", now + 12 * min, MatchStatus.UPCOMING, "Real Madrid (Vortex)", "Man City (Kira)"),
            MatchItem("demo_u2", "Esoccer Battle - 8 mins", now + 24 * min, MatchStatus.UPCOMING, "Bayern (Nova)", "PSG (Luno)"),
            MatchItem("demo_u3", "Esoccer Battle - 8 mins", now + 36 * min, MatchStatus.UPCOMING, "Liverpool (Zed)", "Real Madrid (Vortex)"),
            MatchItem("demo_u4", "Esoccer Battle - 8 mins", now + 48 * min, MatchStatus.UPCOMING, "Barcelona (Soren)", "Bayern (Nova)"),
            MatchItem("demo_u5", "Esoccer Battle - 8 mins", now + 60 * min, MatchStatus.UPCOMING, "Inter (Rookie)", "Man City (Kira)")
        )

        return MatchDataset(upcoming, finished)
    }
}

object MatchProviderFactory {
    fun create(config: RawAppConfig): MatchProvider {
        if (config.demoMode) return DemoProvider()
        return when (config.provider) {
            ApiProviderType.BETSAPI -> BetsApiProvider(config.apiKey, config.providerOptions)
            ApiProviderType.APIFOOTBALL -> ApiFootballProvider(config.apiKey, config.providerOptions)
            ApiProviderType.CUSTOM -> CustomJsonProvider(config.apiKey, config.providerOptions)
        }
    }
}
