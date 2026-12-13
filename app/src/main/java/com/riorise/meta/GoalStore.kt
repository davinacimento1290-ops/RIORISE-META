package com.riorise.meta

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.ZoneId

class GoalStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("riorise_local_data", Context.MODE_PRIVATE)

    @Synchronized
    fun ensureScreenshotHistory(): List<GoalTransaction> {
        val existing = loadTransactions()
        if (prefs.getBoolean(SCREENSHOT_HISTORY_SEEDED, false)) return existing
        if (existing.isNotEmpty()) {
            if (loadGoalStartAt() == null) saveGoalStartAt(existing.minOf { it.createdAt })
            check(prefs.edit().putBoolean(SCREENSHOT_HISTORY_SEEDED, true).commit())
            return existing
        }
        fun timestamp(day: Int, hour: Int, minute: Int): Long =
            LocalDateTime.of(2026, 12, day, hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val imported = listOf(
            GoalTransaction(timestamp(12, 10, 1), 1_002_200L, "meta", timestamp(12, 10, 1)),
            GoalTransaction(timestamp(12, 12, 12), 618_000L, "trabalho caminhoneiros honesto kk", timestamp(12, 12, 12)),
            GoalTransaction(timestamp(12, 12, 17), 400_000L, "trabalho caminhoneiros honesto", timestamp(12, 12, 17)),
            GoalTransaction(timestamp(13, 12, 25), 500_000L, "trabalho sem vip e 2x", timestamp(13, 12, 25))
        )
        save(imported)
        saveGoalStartAt(imported.minOf { it.createdAt })
        check(prefs.edit().putBoolean(SCREENSHOT_HISTORY_SEEDED, true).commit())
        return imported.sortedByDescending { it.createdAt }
    }

    fun loadGoalStartAt(): Long? {
        val stored = prefs.getLong(START_AT_KEY, 0L)
        if (stored > 0L) return stored
        val first = loadTransactions().minOfOrNull { it.createdAt } ?: return null
        saveGoalStartAt(first)
        return first
    }

    private fun saveGoalStartAt(timestamp: Long) {
        check(prefs.edit().putLong(START_AT_KEY, timestamp).commit()) {
            "Não foi possível salvar a data de início da meta."
        }
    }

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
        if (prefs.getLong(START_AT_KEY, 0L) <= 0L) saveGoalStartAt(now)
        return updated.sortedByDescending { it.createdAt }
    }

    @Synchronized
    fun deleteTransaction(id: Long): List<GoalTransaction> {
        val updated = loadTransactions().filterNot { it.id == id }
        save(updated)
        return updated
    }

    fun exportBackupJson(): String {
        val transactions = JSONArray()
        loadTransactions().forEach { t ->
            transactions.put(JSONObject().put("id", t.id).put("amountCents", t.amountCents).put("note", t.note).put("createdAt", t.createdAt))
        }
        val goals = JSONArray()
        loadCustomGoals().forEach { g ->
            goals.put(JSONObject().put("id", g.id).put("name", g.name).put("targetCents", g.targetCents)
                .put("durationMillis", g.durationMillis).put("createdAt", g.createdAt).put("balanceCents", g.balanceCents))
        }
        return JSONObject().put("format", "RIORISE_BACKUP").put("formatVersion", 1)
            .put("exportedAt", System.currentTimeMillis()).put("goalStartAt", loadGoalStartAt() ?: 0L)
            .put("transactions", transactions).put("customGoals", goals).toString(2)
    }

    @Synchronized
    fun importBackupJson(json: String): Pair<List<GoalTransaction>, List<CustomGoal>> {
        require(json.length <= 5_000_000) { "Arquivo de backup muito grande." }
        val root = JSONObject(json)
        require(root.optString("format") == "RIORISE_BACKUP" && root.optInt("formatVersion") == 1) {
            "Esse arquivo não é um backup RIORISE compatível."
        }
        val transactionArray = root.optJSONArray("transactions") ?: JSONArray()
        val goalArray = root.optJSONArray("customGoals") ?: JSONArray()
        require(transactionArray.length() <= 20000 && goalArray.length() <= 2000) { "Backup excede o limite permitido." }

        val importedTransactions = buildList {
            for (i in 0 until transactionArray.length()) {
                val o = transactionArray.optJSONObject(i) ?: error("Depósito inválido no backup.")
                val amount = o.getLong("amountCents")
                val id = o.getLong("id")
                val createdAt = o.getLong("createdAt")
                require(id > 0L && amount > 0L && createdAt > 0L) { "Há um depósito com dados inválidos." }
                add(GoalTransaction(id, amount, o.optString("note").take(80), createdAt))
            }
        }
        val importedGoals = buildList {
            for (i in 0 until goalArray.length()) {
                val o = goalArray.optJSONObject(i) ?: error("Meta inválida no backup.")
                val id = o.getLong("id")
                val target = o.getLong("targetCents")
                val duration = o.getLong("durationMillis")
                val createdAt = o.getLong("createdAt")
                val balance = o.getLong("balanceCents")
                val name = o.getString("name").trim()
                require(id > 0L && target > 0L && duration > 0L && createdAt > 0L && balance >= 0L && name.isNotBlank() && name.length <= 50) {
                    "Há uma meta com dados inválidos."
                }
                add(CustomGoal(id, name, target, duration, createdAt, balance))
            }
        }

        val mergedTransactions = (loadTransactions() + importedTransactions).distinctBy { it.id }.sortedByDescending { it.createdAt }
        val mergedGoals = (loadCustomGoals() + importedGoals).distinctBy { it.id }.sortedByDescending { it.createdAt }
        save(mergedTransactions)
        saveGoals(mergedGoals)
        if (prefs.getLong(START_AT_KEY, 0L) <= 0L) {
            val backupStart = root.optLong("goalStartAt", 0L)
            val firstTransaction = mergedTransactions.minOfOrNull { it.createdAt } ?: 0L
            val start = backupStart.takeIf { it > 0L } ?: firstTransaction
            if (start > 0L) saveGoalStartAt(start)
        }
        return mergedTransactions to mergedGoals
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

    companion object {
        private const val KEY = "transactions"
        private const val GOALS_KEY = "custom_goals"
        private const val START_AT_KEY = "goal_start_at"
        private const val SCREENSHOT_HISTORY_SEEDED = "screenshot_history_seeded"
    }
}
