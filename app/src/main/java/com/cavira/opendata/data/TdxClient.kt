package com.cavira.opendata.data

import com.cavira.opendata.model.CctvFeed
import com.cavira.opendata.model.ChargerStation
import com.cavira.opendata.model.ParkingLot
import com.cavira.opendata.model.RoadSection1968
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.*

class TdxClient(
    private val clientId: String = DEFAULT_TDX_CLIENT_ID,
    private val clientSecret: String = DEFAULT_TDX_CLIENT_SECRET
) {
    private var cachedToken: String? = null
    private var tokenExpireAtMs: Long = 0L

    private var cachedCctvs: List<CctvFeed> = emptyList()
    private var cctvFetchedAtMs: Long = 0L

    private var cachedSections: List<RoadSection1968> = emptyList()
    private var sectionFetchedAtMs: Long = 0L

    private data class CachedParking(val list: List<ParkingLot>, val fetchedAtMs: Long)
    private val parkingCache = mutableMapOf<String, CachedParking>()

    private data class CachedChargers(val list: List<ChargerStation>, val fetchedAtMs: Long)
    private val chargerCache = mutableMapOf<String, CachedChargers>()

    private val ttlMs = 8 * 60 * 1000L

    private fun extractArray(raw: String, key: String): JSONArray {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            JSONObject(trimmed).optJSONArray(key) ?: JSONArray()
        }
    }

    private suspend fun getAccessToken(): String? = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (cachedToken != null && now < tokenExpireAtMs - 60_000L) {
            return@withContext cachedToken
        }
        runCatching {
            val url = URL("https://tdx.transportdata.tw/auth/realms/TDXConnect/protocol/openid-connect/token")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            }
            val body = "grant_type=client_credentials" +
                "&client_id=${URLEncoder.encode(clientId, "UTF-8")}" +
                "&client_secret=${URLEncoder.encode(clientSecret, "UTF-8")}"
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return@runCatching null
            }
            val resp = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
            conn.disconnect()
            val obj = JSONObject(resp)
            val token = obj.optString("access_token")
            val expiresIn = obj.optLong("expires_in", 86400L)
            if (token.isNotBlank()) {
                cachedToken = token
                tokenExpireAtMs = now + expiresIn * 1000L
                token
            } else null
        }.getOrNull()
    }

    private suspend fun tdxGet(urlStr: String): String? = withContext(Dispatchers.IO) {
        val token = getAccessToken() ?: return@withContext null
        runCatching {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 12000
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return@runCatching null
            }
            val resp = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
            conn.disconnect()
            resp
        }.getOrNull()
    }

    suspend fun fetchFreewayCctvs(forceRefresh: Boolean = false, nearLat: Double = 24.815, nearLng: Double = 121.035): List<CctvFeed> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!forceRefresh && cachedCctvs.isNotEmpty() && now - cctvFetchedAtMs < ttlMs) return@withContext cachedCctvs
        val url = "https://tdx.transportdata.tw/api/basic/v2/Road/Traffic/CCTV/Freeway?%24top=120&%24format=JSON"
        val raw = tdxGet(url) ?: return@withContext cachedCctvs
        runCatching {
            val arr = extractArray(raw, "CCTVs")
            val list = mutableListOf<CctvFeed>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val streamUrl = obj.optString("VideoStreamURL")
                if (streamUrl.isBlank()) continue
                val roadName = obj.optString("RoadName", "國道")
                val loc = (obj.optString("RoadDirection", "") + " " + obj.optString("LocationMile", "")).trim()
                val subGroup = when {
                    roadName.contains("1") -> "國1"
                    roadName.contains("3") -> "國3"
                    roadName.contains("5") -> "國5"
                    else -> "國道"
                }
                list.add(
                    CctvFeed(
                        id = obj.optString("CCTVID", "tdx_fw_$i"),
                        title = obj.optString("PositionDescription", "$roadName $loc"),
                        category = "國道",
                        subGroup = subGroup,
                        location = loc.ifBlank { roadName },
                        speedText = "TDX LIVE",
                        status = "串流中",
                        streamUrl = streamUrl
                    )
                )
            }
            if (list.isNotEmpty()) {
                cachedCctvs = list
                cctvFetchedAtMs = now
            }
            list
        }.getOrElse { cachedCctvs }
    }

    suspend fun fetchFreewayLiveSections(forceRefresh: Boolean = false): List<RoadSection1968> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!forceRefresh && cachedSections.isNotEmpty() && now - sectionFetchedAtMs < ttlMs) return@withContext cachedSections
        val url = "https://tdx.transportdata.tw/api/basic/v2/Road/Traffic/Live/Freeway?%24top=30&%24format=JSON"
        val raw = tdxGet(url) ?: return@withContext cachedSections
        runCatching {
            val arr = extractArray(raw, "LiveTraffics")
            val list = mutableListOf<RoadSection1968>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val sectionId = obj.optString("SectionID", "SEC-$i")
                val speed = obj.optInt("TravelSpeed", 80).coerceIn(0, 130)
                val cong = obj.optInt("CongestionLevel", 1)
                val note = when (cong) {
                    4, 5 -> "車多壅塞，建議留意替代道路"
                    3 -> "車流量稍多"
                    else -> ""
                }
                list.add(
                    RoadSection1968(
                        roadName = "TDX 國道即時",
                        roadGroup = "國道",
                        subGroup = if (sectionId.startsWith("0001")) "國1" else if (sectionId.startsWith("0003")) "國3" else "國道",
                        sectionName = "路段 $sectionId",
                        kmRange = "即時偵測",
                        northSpeed = speed,
                        southSpeed = speed,
                        eventNote = note
                    )
                )
            }
            if (list.isNotEmpty()) {
                cachedSections = list
                sectionFetchedAtMs = now
            }
            list
        }.getOrElse { cachedSections }
    }

    suspend fun fetchCityParkingLots(
        county: String,
        lat: Double,
        lng: Double,
        forceRefresh: Boolean = false
    ): List<ParkingLot> = withContext(Dispatchers.IO) {
        val cityCode = TaiwanTownships.tdxCityCodeByCounty[county] ?: "HsinchuCounty"
        val now = System.currentTimeMillis()
        parkingCache[cityCode]?.let { cached ->
            if (!forceRefresh && now - cached.fetchedAtMs < ttlMs) return@withContext cached.list
        }

        // 拉取最多 250 筆停車場基本資料與即時空位，並在本地依 GPS 距離排序，避免只抓到前 40 筆遠離定位的站點
        val infoUrl = "https://tdx.transportdata.tw/api/basic/v1/Parking/OffStreet/CarPark/City/$cityCode?%24top=250&%24format=JSON"
        val availUrl = "https://tdx.transportdata.tw/api/basic/v1/Parking/OffStreet/ParkingAvailability/City/$cityCode?%24top=250&%24format=JSON"

        val infoRaw = tdxGet(infoUrl) ?: return@withContext parkingCache[cityCode]?.list.orEmpty()
        val availRaw = tdxGet(availUrl)

        runCatching {
            val availMap = mutableMapOf<String, Triple<Int, Int, String>>()
            if (availRaw != null) {
                val avArr = extractArray(availRaw, "ParkingAvailabilities")
                for (i in 0 until avArr.length()) {
                    val o = avArr.getJSONObject(i)
                    val id = o.optString("CarParkID")
                    val spaces = o.optInt("AvailableSpaces", -1)
                    val total = o.optInt("TotalSpaces", 0)
                    val dataTime = o.optString("DataCollectTime", "")
                    val hhmm = if (dataTime.length >= 16) dataTime.substring(11, 16) else ""
                    if (id.isNotBlank()) availMap[id] = Triple(spaces, total, hhmm)
                }
            }

            val cpArr = extractArray(infoRaw, "CarParks")
            val list = mutableListOf<ParkingLot>()
            for (i in 0 until cpArr.length()) {
                val o = cpArr.getJSONObject(i)
                val id = o.optString("CarParkID", "cp_$i")
                val nameObj = o.optJSONObject("CarParkName")
                val name = nameObj?.optString("Zh_tw") ?: o.optString("CarParkID", "停車場")
                val address = o.optString("Address", county).ifBlank { county }
                val pos = o.optJSONObject("Position")
                val cpLat = pos?.optDouble("PositionLat", Double.NaN) ?: Double.NaN
                val cpLng = pos?.optDouble("PositionLon", Double.NaN) ?: Double.NaN
                if (cpLat.isNaN() || cpLng.isNaN()) continue

                val distKm = haversineKm(lat, lng, cpLat, cpLng)
                val avInfo = availMap[id]
                val totalSpaces = (avInfo?.second ?: o.optInt("TotalSpaces", 0)).coerceAtLeast(0)
                val availSpaces = (avInfo?.first ?: -1)
                val isLive = availSpaces >= 0
                val chargeDesc = o.optString("ChargeDescription", "依現場公告").replace("\n", " ")
                val shortFee = chargeDesc.take(28).ifBlank { "依現場公告" }

                list.add(
                    ParkingLot(
                        name = name,
                        address = address,
                        available = if (isLive) availSpaces else 0,
                        total = totalSpaces,
                        feePerHour = shortFee,
                        distanceKm = ((distKm * 10).roundToInt()) / 10.0,
                        lat = cpLat,
                        lng = cpLng,
                        isLive = isLive,
                        updatedAt = avInfo?.third ?: ""
                    )
                )
            }
            val sorted = list.sortedBy { it.distanceKm }.take(40)
            if (sorted.isNotEmpty()) parkingCache[cityCode] = CachedParking(sorted, now)
            sorted
        }.getOrElse { parkingCache[cityCode]?.list.orEmpty() }
    }

    suspend fun fetchCityChargers(
        county: String,
        lat: Double,
        lng: Double,
        forceRefresh: Boolean = false
    ): List<ChargerStation> = withContext(Dispatchers.IO) {
        val cityCode = TaiwanTownships.tdxCityCodeByCounty[county] ?: "HsinchuCounty"
        val now = System.currentTimeMillis()
        chargerCache[cityCode]?.let { cached ->
            if (!forceRefresh && now - cached.fetchedAtMs < ttlMs) return@withContext cached.list
        }

        val url = "https://tdx.transportdata.tw/api/basic/v1/EV/Station/City/$cityCode?%24top=100&%24format=JSON"
        val raw = tdxGet(url) ?: return@withContext chargerCache[cityCode]?.list.orEmpty()
        runCatching {
            val arr = extractArray(raw, "Stations")
            val list = mutableListOf<ChargerStation>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val nameObj = o.optJSONObject("StationName")
                val name = nameObj?.optString("Zh_tw") ?: o.optString("StationID", "充電站")
                val opName = o.optString("OperatorID", "EV").ifBlank { "EV" }
                val addr = o.optJSONObject("Location")?.optString("Address")?.ifBlank { county } ?: county
                val pos = o.optJSONObject("Position")
                val stLat = pos?.optDouble("PositionLat", Double.NaN) ?: Double.NaN
                val stLng = pos?.optDouble("PositionLon", Double.NaN) ?: Double.NaN
                if (stLat.isNaN() || stLng.isNaN()) continue
                val distKm = haversineKm(lat, lng, stLat, stLng)
                list.add(
                    ChargerStation(
                        name = name,
                        operator = opName,
                        address = addr,
                        connectorInfo = "點擊導航前往站點",
                        available = 1,
                        total = 1,
                        distanceKm = ((distKm * 10).roundToInt()) / 10.0,
                        powerKw = 0,
                        feePerKwh = "依現場/App公告",
                        lat = stLat,
                        lng = stLng,
                        isLive = true
                    )
                )
            }
            val sorted = list.sortedBy { it.distanceKm }.take(30)
            if (sorted.isNotEmpty()) chargerCache[cityCode] = CachedChargers(sorted, now)
            sorted
        }.getOrElse { chargerCache[cityCode]?.list.orEmpty() }
    }

    private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return r * 2 * asin(sqrt(a))
    }

    companion object {
        const val DEFAULT_TDX_CLIENT_ID = "hsiming0516-befd2702-2848-4205"
        const val DEFAULT_TDX_CLIENT_SECRET = "ba0d1d78-df8f-426c-986d-a1ddbaf5ac9d"
    }
}
