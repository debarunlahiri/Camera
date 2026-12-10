package com.lambrk.camera.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** OK/NG verdict returned by the backend for one uploaded photo. */
data class InspectionResult(
    val fileName: String,
    val result: String,        // "OK" or "NG"
    val panelCount: Int,
    val serverId: Long,
    val uploadedAt: Long
) {
    val isNg get() = result == "NG"
}

/**
 * Recent backend verdicts. Uploaded photos are deleted from the phone, so this list is the
 * on-device record of what the server found. Persisted in SharedPreferences, observable from Compose.
 */
object InspectionResults {
    private const val PREFS = "inspection_results"
    private const val KEY = "items"
    private const val MAX = 100

    val state = MutableStateFlow<List<InspectionResult>>(emptyList())

    fun init(context: Context) {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return
        state.value = runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                InspectionResult(
                    o.getString("file"), o.getString("result"), o.optInt("panels"),
                    o.optLong("id"), o.optLong("at")
                )
            }
        }.getOrDefault(emptyList())
    }

    /** Parses the /api/upload/ JSON response and records each result. */
    @Synchronized
    fun recordResponse(context: Context, body: String): List<InspectionResult> {
        val results = runCatching { JSONObject(body).optJSONArray("results") }.getOrNull() ?: return emptyList()
        val now = System.currentTimeMillis()
        val added = (0 until results.length()).map { i ->
            val o = results.getJSONObject(i)
            InspectionResult(
                o.optString("filename"), o.optString("result"), o.optInt("panel_count"),
                o.optLong("id"), now
            )
        }
        val list = (added + state.value).take(MAX)
        state.value = list
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("file", it.fileName).put("result", it.result)
                .put("panels", it.panelCount).put("id", it.serverId).put("at", it.uploadedAt))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
        return added
    }

    fun clear(context: Context) {
        state.value = emptyList()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply()
    }
}
