package com.riorise.meta

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class GoalStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("riorise_local_data", Context.MODE_PRIVATE)

    fun loadTransactions(): List<GoalTransaction> {
        return try {
            val array = JSONArray(prefs.getString(KEY, "[]") ?: "[]")
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    add(GoalTransaction(item.optLong("id"), item.optLong("amountCents").coerceAtLeast(0L), item.optString("note"), item.optLong("createdAt")))
                }
            }.sortedByDescending { it.createdAt }
        } catch (_: Exception) { emptyList() }
    }

    @Synchronized
    fun addTransaction(amountCents: Long, note: String): List<GoalTransaction> {
        require(amountCents > 0L)
        val updated = loadTransactions().toMutableList()
        val now = System.currentTimeMillis()
        updated.add(GoalTransaction(now, amountCents, note.trim().take(80), now))
        save(updated)
        return updated.sortedByDescending { it.createdAt }
    }

    @Synchronized
    fun deleteTransaction(id: Long): List<GoalTransaction> {
        val updated = loadTransactions().filterNot { it.id == id }
        save(updated)
        return updated
    }

    private fun save(items: List<GoalTransaction>) {
        val array = JSONArray()
        items.forEach { t ->
            array.put(JSONObject().put("id", t.id).put("amountCents", t.amountCents).put("note", t.note).put("createdAt", t.createdAt))
        }
        prefs.edit().putString(KEY, array.toString()).apply()
    }

    companion object { private const val KEY = "transactions" }
}
