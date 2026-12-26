package com.example.goldsignals.ui

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.goldsignals.data.*
import com.example.goldsignals.worker.SignalScheduler
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoldSignalsScreen() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("gold_signal_prefs", Context.MODE_PRIVATE) }

    var apiUrl by remember { mutableStateOf(prefs.getString("api_url", "").orEmpty()) }
    var alertsEnabled by remember { mutableStateOf(true) }
    var tick by remember { mutableIntStateOf(0) }
    var liveCandles by remember { mutableStateOf<List<Candle>?>(null) }
    var statusMessage by remember { mutableStateOf("وضع المحاكاة (أضف رابط JSON لبيانات حية)") }

    val repo = remember { GoldRepository() }

    val candles = liveCandles ?: remember(tick) {
        val base = 3637.700 + (tick * 0.65)
        List(60) { i ->
            val wave = kotlin.math.sin(i * 0.25) * 2.2 - (i * 0.12)
            val open = base + wave
            val close = open + if (i % 2 == 0) -1.4 else 0.7
            Candle(
                open = open,
                high = maxOf(open, close) + 1.6,
                low = minOf(open, close) - 1.5,
                close = close,
                timestamp = i * 900_000L
            )
        }
    }

    val signal = remember(candles, tick, liveCandles) {
        SignalEngine.generateSignal(
            candles = candles,
            updatedAt = if (liveCandles != null) "M15 • مباشر" else "M15 • محاكاة #${tick + 1}"
        )
    }
    val formattedMessage = signal.toFormattedMessage()

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("نظام سكالبينج الذهب - M15", fontWeight = FontWeight.Bold) })
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Text(
                    text = formattedMessage,
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            OutlinedTextField(
                value = apiUrl,
                onValueChange = { apiUrl = it },
                label = { Text("رابط JSON لشموع M15 (اختياري)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        prefs.edit().putString("api_url", apiUrl.trim()).apply()
                        if (apiUrl.isBlank()) {
                            liveCandles = null
                            tick++
                            statusMessage = "تم التحديث بالمحاكاة"
                        } else {
                            scope.launch {
                                statusMessage = "جاري جلب البيانات..."
                                val res = repo.fetchM15Candles(apiUrl.trim())
                                res.onSuccess {
                                    liveCandles = it
                                    statusMessage = "تم التحديث من المصدر (${it.size} شمعة)"
                                }.onFailure {
                                    statusMessage = "تعذر الجلب: ${it.message}"
                                }
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("تحديث") }

                OutlinedButton(
                    onClick = { clipboard.setText(AnnotatedString(formattedMessage)) },
                    modifier = Modifier.weight(1f)
                ) { Text("نسخ الإشارة") }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("تنبيهات الخلفية كل 15 دقيقة")
                Switch(
                    checked = alertsEnabled,
                    onCheckedChange = {
                        alertsEnabled = it
                        if (it) SignalScheduler.schedule(context) else SignalScheduler.cancel(context)
                    }
                )
            }

            Text(statusMessage, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
        }
    }
}
