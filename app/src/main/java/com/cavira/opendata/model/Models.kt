package com.cavira.opendata.model

data class PlaceSearchResult(
    val name: String,
    val address: String,
    val lat: Double,
    val lng: Double
)

data class ChargerStation(
    val name: String,
    val operator: String,
    val address: String,
    val connectorInfo: String,
    val available: Int,
    val total: Int,
    val distanceKm: Double,
    val powerKw: Int,
    val feePerKwh: String,
    val lat: Double,
    val lng: Double
)

data class ParkingLot(
    val name: String,
    val address: String,
    val available: Int,
    val total: Int,
    val feePerHour: String,
    val distanceKm: Double,
    val lat: Double,
    val lng: Double
)

// 1968 / 導航王風格雙向車速路段模型
data class RoadSection1968(
    val roadName: String,
    val roadGroup: String,     // "國道" | "省道" | "縣市"
    val subGroup: String,      // 例："國1"、"國3"、"台68"、"新竹縣"、"新竹市"
    val sectionName: String,
    val kmRange: String,
    val northSpeed: Int,
    val southSpeed: Int,
    val eventNote: String = ""
)

data class TravelTimeItem(
    val route: String,
    val minutes: Int,
    val status: String
)

data class CctvFeed(
    val id: String,
    val title: String,
    val category: String,      // "國道" | "省道" | "縣市"
    val subGroup: String,
    val location: String,
    val speedText: String,
    val status: String,
    val streamUrl: String
)

data class FinanceItem(
    val symbol: String,
    val name: String,
    val value: String,
    val change: String,
    val isUp: Boolean
)

data class HourlyForecastItem(
    val timeLabel: String,
    val tempC: Int,
    val weatherDesc: String,
    val rainProb: Int
)

data class LifeEventItem(
    val category: String,
    val title: String,
    val subtitle: String,
    val tag: String
)

data class RadioStation(
    val id: String,
    val name: String,
    val freqOrTag: String,
    val category: String,
    val streamUrl: String,
    val isExternal: Boolean = false
)

data class EnvironmentStatus(
    val district: String,
    val county: String,
    val tempC: Int,
    val humidityPct: Int,
    val windKmh: Int,
    val weatherDesc: String,
    val rainProb: Int,
    val aqi: Int,
    val aqiStatus: String,
    val pm25: Int,
    val uvIndex: String,
    val weatherSource: String,
    val forecastSummary: String,
    val hourlyForecasts: List<HourlyForecastItem>,
    val fuel95: String,
    val usdRate: String,
    val jpyRate: String,
    val trashTime: String
)

data class DashboardState(
    val env: EnvironmentStatus,
    val roadSections: List<RoadSection1968>,
    val chargers: List<ChargerStation>,
    val parkingLots: List<ParkingLot>,
    val travelTimes: List<TravelTimeItem>,
    val cctvFeeds: List<CctvFeed>,
    val financeItems: List<FinanceItem>,
    val lifeItems: List<LifeEventItem>,
    val radioStations: List<RadioStation>,
    val lastUpdated: String,
    val isLiveApiConnected: Boolean = false,
    val tdxStatusText: String = "備援清單"
)
