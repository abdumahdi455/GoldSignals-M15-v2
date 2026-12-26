package com.example.goldsignals.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.TimeUnit

class GoldRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    suspend fun fetchM15Candles(apiUrl: String): Result<List<Candle>> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url(apiUrl).get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("فشل الاتصال: ${response.code}")
                val body = response.body?.string() ?: error("الاستجابة فارغة")
                val jsonArray = JSONArray(body)
                val candles = mutableListOf<Candle>()
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    candles.add(
                        Candle(
                            open = obj.getDouble("open"),
                            high = obj.getDouble("high"),
                            low = obj.getDouble("low"),
                            close = obj.getDouble("close"),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                        )
                    )
                }
                candles
            }
        }
    }
}
