package app.vellum.calc.data

import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class HistoryItem(
    val expression: String,
    val resultFormatted: String,
    val resultRaw: String,
    val timeLabel: String
)

class CalcStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("vellum_calc_prefs", Context.MODE_PRIVATE)

    private val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

    var useDegrees: Boolean
        get() = prefs.getBoolean(KEY_DEG, true)
        set(value) = prefs.edit().putBoolean(KEY_DEG, value).apply()

    var sciMode: Boolean
        get() = prefs.getBoolean(KEY_SCI_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_SCI_MODE, value).apply()

    var lastAns: Double
        get() = java.lang.Double.longBitsToDouble(prefs.getLong(KEY_LAST_ANS, java.lang.Double.doubleToRawLongBits(0.0)))
        set(value) = prefs.edit().putLong(KEY_LAST_ANS, java.lang.Double.doubleToRawLongBits(value)).apply()

    var inrPerUsd: Double
        get() = prefs.getFloat(KEY_INR_USD, 84.0f).toDouble().coerceAtLeast(1.0)
        set(value) = prefs.edit().putFloat(KEY_INR_USD, value.toFloat().coerceAtLeast(1.0f)).apply()

    fun getHistory(): List<HistoryItem> {
        val raw = prefs.getString(KEY_HISTORY, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(ROW_SEP).mapNotNull { row ->
            val parts = row.split(COL_SEP)
            if (parts.size == 4) {
                HistoryItem(parts[0], parts[1], parts[2], parts[3])
            } else {
                null
            }
        }
    }

    fun addHistory(expression: String, resultFormatted: String, resultRaw: String) {
        val now = timeFmt.format(Date())
        val safeExpr = expression.replace(COL_SEP, " ").replace(ROW_SEP, " ")
        val current = getHistory().toMutableList()
        if (current.firstOrNull()?.expression == safeExpr &&
            current.firstOrNull()?.resultFormatted == resultFormatted
        ) {
            return
        }
        current.add(0, HistoryItem(safeExpr, resultFormatted, resultRaw, now))
        val trimmed = current.take(MAX_HISTORY)
        val encoded = trimmed.joinToString(ROW_SEP) {
            "${it.expression}$COL_SEP${it.resultFormatted}$COL_SEP${it.resultRaw}$COL_SEP${it.timeLabel}"
        }
        prefs.edit().putString(KEY_HISTORY, encoded).apply()
    }

    fun clearHistory() {
        prefs.edit().remove(KEY_HISTORY).apply()
    }

    companion object {
        private const val KEY_DEG = "use_degrees"
        private const val KEY_SCI_MODE = "sci_mode"
        private const val KEY_LAST_ANS = "last_ans"
        private const val KEY_INR_USD = "inr_usd_rate"
        private const val KEY_HISTORY = "history_rows"
        private const val COL_SEP = "\u001F"
        private const val ROW_SEP = "\u001E"
        private const val MAX_HISTORY = 40
    }
}
