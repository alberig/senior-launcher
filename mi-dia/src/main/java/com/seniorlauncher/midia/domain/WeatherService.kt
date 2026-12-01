package com.seniorlauncher.midia.domain

import android.util.Log
import com.seniorlauncher.midia.data.model.WeatherIconType
import com.seniorlauncher.midia.data.model.WeatherSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt

/**
 * Servicio de tiempo en lenguaje humano y cercano usando Open-Meteo (gratuito, sin API key).
 */
object WeatherService {

    private const val TAG = "WeatherService"

    data class CityCandidate(
        val name: String,
        val region: String,
        val country: String,
        val latitude: Double,
        val longitude: Double
    ) {
        val displayLabel: String
            get() = listOf(name, region, country).filter { it.isNotBlank() }.joinToString(", ")
    }

    suspend fun fetchWeather(
        cityName: String,
        latitude: Double,
        longitude: Double
    ): WeatherSummary? = withContext(Dispatchers.IO) {
        try {
            val url = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$latitude&longitude=$longitude" +
                "&current=temperature_2m,weather_code" +
                "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,weather_code" +
                "&timezone=auto&forecast_days=1"

            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000
                readTimeout = 10000
                setRequestProperty("User-Agent", "MiDia-SeniorApp")
            }
            val body = try {
                if (conn.responseCode !in 200..299) return@withContext null
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }

            val root = JSONObject(body)
            val current = root.getJSONObject("current")
            val daily = root.getJSONObject("daily")

            val temp = current.optDouble("temperature_2m", 18.0).roundToInt()
            val code = current.optInt("weather_code", 0)
            val minTemp = daily.getJSONArray("temperature_2m_min").optDouble(0, temp.toDouble()).roundToInt()
            val maxTemp = daily.getJSONArray("temperature_2m_max").optDouble(0, temp.toDouble()).roundToInt()
            val rainProb = daily.getJSONArray("precipitation_probability_max").optInt(0, 0)

            val (condition, iconType) = decodeWmoCode(code)
            val advice = buildHumanAdvice(temp, minTemp, maxTemp, rainProb, iconType)

            WeatherSummary(
                cityName = cityName.ifBlank { "Tu ciudad" },
                temperatureC = temp,
                minTempC = minTemp,
                maxTempC = maxTemp,
                conditionLabel = condition,
                adviceText = advice,
                iconType = iconType
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error obteniendo el tiempo", e)
            null
        }
    }

    suspend fun searchCities(query: String): List<CityCandidate> = withContext(Dispatchers.IO) {
        if (query.trim().length < 2) return@withContext emptyList()
        try {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=5&language=es&format=json"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000
                readTimeout = 10000
            }
            val body = try {
                if (conn.responseCode !in 200..299) return@withContext emptyList()
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }
            val results = JSONObject(body).optJSONArray("results") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until results.length()) {
                    val obj = results.getJSONObject(i)
                    add(
                        CityCandidate(
                            name = obj.optString("name", ""),
                            region = obj.optString("admin1", ""),
                            country = obj.optString("country", ""),
                            latitude = obj.optDouble("latitude", 0.0),
                            longitude = obj.optDouble("longitude", 0.0)
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error buscando ciudad", e)
            emptyList()
        }
    }

    private fun decodeWmoCode(code: Int): Pair<String, WeatherIconType> = when (code) {
        0 -> "Despejado y soleado" to WeatherIconType.SUNNY
        1, 2 -> "Sol con algunas nubes" to WeatherIconType.PARTLY_CLOUDY
        3 -> "Día nublado" to WeatherIconType.CLOUDY
        45, 48 -> "Niebla" to WeatherIconType.FOG
        51, 53, 55, 61, 63, 65, 80, 81, 82 -> "Lluvia" to WeatherIconType.RAIN
        71, 73, 75, 77, 85, 86 -> "Nieve" to WeatherIconType.SNOW
        95, 96, 99 -> "Tormenta" to WeatherIconType.STORM
        else -> "Tiempo tranquilo" to WeatherIconType.PARTLY_CLOUDY
    }

    private fun buildHumanAdvice(
        temp: Int,
        minTemp: Int,
        maxTemp: Int,
        rainProb: Int,
        icon: WeatherIconType
    ): String {
        val tempAdvice = when {
            maxTemp >= 32 -> "Va a hacer bastante calor. Mejor pasear temprano, buscar sombra y beber agua."
            maxTemp >= 25 -> "Día cálido y agradable. Ropa fresquita y gafas de sol si sales."
            temp >= 18 -> "Temperatura muy suave y agradable para dar un paseo."
            temp >= 12 -> "Hace algo de fresco. Conviene llevar una chaqueta o rebeca si sales."
            minTemp <= 5 || temp < 12 -> "Hoy hace frío. Abrígate bien con abrigo y bufanda si sales a la calle."
            else -> "Temperatura agradable para hoy."
        }
        val rainAdvice = when {
            icon == WeatherIconType.STORM -> " Hay aviso de tormenta, mejor resguardarse en casa."
            icon == WeatherIconType.RAIN || rainProb >= 55 -> " Puede llover hoy, lleva paraguas por si acaso."
            rainProb >= 30 -> " Hay alguna posibilidad de lluvia ligera."
            else -> ""
        }
        return "$tempAdvice$rainAdvice"
    }
}
