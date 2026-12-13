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
        check(prefs.edit().putString(KEY, array.toString()).commit()) {
            "Não foi possível salvar o histórico no armazenamento do aparelho."
        }
    }


    fun loadCustomGoals(): List<CustomGoal> = try {
        val a = JSONArray(prefs.getString(GOALS_KEY, "[]") ?: "[]")
        buildList {
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                add(CustomGoal(o.optLong("id"), o.optString("name"), o.optLong("targetCents").coerceAtLeast(1L), o.optLong("durationMillis").coerceAtLeast(1L), o.optLong("createdAt"), o.optLong("balanceCents").coerceAtLeast(0L)))
            }
        }.sortedByDescending { it.createdAt }
    } catch (_: Exception) { emptyList() }

    @Synchronized fun createCustomGoal(name: String, target: Long, duration: Long): List<CustomGoal> {
        require(name.isNotBlank() && target > 0L && duration > 0L)
        val list = loadCustomGoals().toMutableList()
        val now = System.currentTimeMillis()
        list.add(CustomGoal(now, name.trim().take(50), target, duration, now, 0L))
        saveGoals(list)
        return list.sortedByDescending { it.createdAt }
    }

    @Synchronized fun moveCustomGoalMoney(id: Long, amount: Long, deposit: Boolean): List<CustomGoal> {
        require(amount > 0L)
        val list = loadCustomGoals().toMutableList()
        val index = list.indexOfFirst { it.id == id }
        require(index >= 0)
        val goal = list[index]
        val balance = if (deposit) Math.addExact(goal.balanceCents, amount) else {
            require(amount <= goal.balanceCents) { "Saldo insuficiente para esse saque." }
            goal.balanceCents - amount
        }
        list[index] = goal.copy(balanceCents = balance)
        saveGoals(list)
        return list.sortedByDescending { it.createdAt }
    }

    @Synchronized fun deleteCustomGoal(id: Long): List<CustomGoal> {
        val list = loadCustomGoals().filterNot { it.id == id }
        saveGoals(list)
        return list
    }

    private fun saveGoals(goals: List<CustomGoal>) {
        val a = JSONArray()
        goals.forEach { g -> a.put(JSONObject().put("id", g.id).put("name", g.name).put("targetCents", g.targetCents).put("durationMillis", g.durationMillis).put("createdAt", g.createdAt).put("balanceCents", g.balanceCents)) }
        check(prefs.edit().putString(GOALS_KEY, a.toString()).commit()) {
            "Não foi possível salvar as metas no armazenamento do aparelho."
        }
    }

    companion object { private const val KEY = "transactions"; private const val GOALS_KEY = "custom_goals" }
}
