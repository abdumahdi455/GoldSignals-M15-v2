package com.example.goldsignals.data

enum class SignalType(val labelAr: String) {
    BUY("شراء"),
    SELL("بيع"),
    NEUTRAL("انتظار")
}

data class Candle(
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val timestamp: Long
)

data class GoldSignal(
    val pair: String = "XAUUSD",
    val timeframe: String = "M15",
    val type: SignalType,
    val entry: Double,
    val stopLoss: Double,
    val tp1: Double,
    val tp2: Double,
    val tp3: Double,
    val rsi: Double,
    val confidencePercent: Int,
    val updatedAt: String
) {
    fun toFormattedMessage(): String {
        val directionText = when (type) {
            SignalType.BUY -> "شراء (BUY)"
            SignalType.SELL -> "بيع (SELL)"
            SignalType.NEUTRAL -> "انتظار (NEUTRAL)"
        }
        return """
🎯 إشارة تداول جديدة - $pair

🔹 الاتجاه: $directionText
💰 سعر الدخول: ${"%.3f".format(entry)}
🛑 وقف الخسارة: ${"%.3f".format(stopLoss)}

🎯 الهدف الأول (TP1): ${"%.3f".format(tp1)}
🎯 الهدف الثاني (TP2): ${"%.3f".format(tp2)}
🎯 الهدف الثالث (TP3): ${"%.3f".format(tp3)}

📊 نظام سكالبينج الذهب
        """.trimIndent()
    }
}

object SignalEngine {
    fun calculateEma(prices: List<Double>, period: Int): Double? {
        if (prices.size < period) return null
        val k = 2.0 / (period + 1)
        var ema = prices.take(period).average()
        for (price in prices.drop(period)) {
            ema = (price - ema) * k + ema
        }
        return ema
    }

    fun calculateRsi(prices: List<Double>, period: Int = 14): Double? {
        if (prices.size <= period) return null
        var gains = 0.0
        var losses = 0.0
        for (i in 1..period) {
            val diff = prices[i] - prices[i - 1]
            if (diff >= 0) gains += diff else losses += -diff
        }
        var avgGain = gains / period
        var avgLoss = losses / period
        for (i in (period + 1) until prices.size) {
            val diff = prices[i] - prices[i - 1]
            val gain = if (diff > 0) diff else 0.0
            val loss = if (diff < 0) -diff else 0.0
            avgGain = (avgGain * (period - 1) + gain) / period
            avgLoss = (avgLoss * (period - 1) + loss) / period
        }
        if (avgLoss == 0.0) return 100.0
        val rs = avgGain / avgLoss
        return 100.0 - (100.0 / (1.0 + rs))
    }

    fun generateSignal(candles: List<Candle>, updatedAt: String): GoldSignal {
        val closes = candles.map { it.close }
        val lastClose = closes.lastOrNull() ?: 0.0
        val ema20 = calculateEma(closes, 20) ?: lastClose
        val ema50 = calculateEma(closes, 50) ?: lastClose
        val rsi = calculateRsi(closes, 14) ?: 50.0
        val atrLike = candles.takeLast(14).map { it.high - it.low }.average().takeIf { it > 0 } ?: 4.0

        return when {
            ema20 > ema50 && rsi in 45.0..68.0 -> GoldSignal(
                type = SignalType.BUY,
                entry = lastClose,
                stopLoss = lastClose - (atrLike * 1.2),
                tp1 = lastClose + (atrLike * 1.0),
                tp2 = lastClose + (atrLike * 2.0),
                tp3 = lastClose + (atrLike * 3.0),
                rsi = rsi,
                confidencePercent = 72,
                updatedAt = updatedAt
            )
            ema20 < ema50 && rsi in 32.0..55.0 -> GoldSignal(
                type = SignalType.SELL,
                entry = lastClose,
                stopLoss = lastClose + (atrLike * 1.2),
                tp1 = lastClose - (atrLike * 1.0),
                tp2 = lastClose - (atrLike * 2.0),
                tp3 = lastClose - (atrLike * 3.0),
                rsi = rsi,
                confidencePercent = 72,
                updatedAt = updatedAt
            )
            else -> GoldSignal(
                type = SignalType.NEUTRAL,
                entry = lastClose,
                stopLoss = lastClose,
                tp1 = lastClose,
                tp2 = lastClose,
                tp3 = lastClose,
                rsi = rsi,
                confidencePercent = 45,
                updatedAt = updatedAt
            )
        }
    }
}
