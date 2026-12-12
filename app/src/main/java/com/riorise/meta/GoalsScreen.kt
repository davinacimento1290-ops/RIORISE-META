package com.riorise.meta

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

private val GPanel = Color(0xFF141923)
private val GWhite = Color(0xFFF5F6FA)
private val GMuted = Color(0xFF929BAA)
private val GMint = Color(0xFF62E6B5)
private val GPurple = Color(0xFF9B78FF)

@Composable
fun GoalsScreen(
    goals: List<CustomGoal>,
    onCreate: (String, Long, Long) -> Unit,
    onMove: (Long, Long, Boolean) -> Unit,
    onDelete: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedId by remember { mutableStateOf<Long?>(null) }
    var createDialog by remember { mutableStateOf(false) }
    var settingsDialog by remember { mutableStateOf(false) }
    var movement by remember { mutableStateOf<Boolean?>(null) }
    val selected = goals.firstOrNull { it.id == selectedId }
    Column(modifier.fillMaxSize().padding(20.dp)) {
        Row {
            Column(Modifier.weight(1f)) {
                Text("SEUS OBJETIVOS", color = GPurple, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(selected?.name ?: "Metas", color = GWhite, fontSize = 29.sp, fontWeight = FontWeight.ExtraBold)
            }
            if (selected != null) TextButton(onClick = { selectedId = null }) { Text("Todas") }
            TextButton(onClick = { settingsDialog = true }) { Text("⚙", fontSize = 22.sp) }
        }
        Spacer(Modifier.height(12.dp))
        if (selected == null) {
            Text("Crie metas com valores e prazos personalizados.", color = GMuted, fontSize = 13.sp)
            Button(onClick = { createDialog = true }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp), colors = ButtonDefaults.buttonColors(containerColor = GPurple)) { Text("+ Criar nova meta") }
            Spacer(Modifier.height(12.dp))
            if (goals.isEmpty()) {
                Card(colors = CardDefaults.cardColors(containerColor = GPanel)) {
                    Text("Nenhuma meta ainda. Use as configurações para criar seu primeiro objetivo.", color = GMuted, modifier = Modifier.padding(18.dp))
                }
            } else LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(goals, key = { it.id }) { goal ->
                    Card(onClick = { selectedId = goal.id }, colors = CardDefaults.cardColors(containerColor = GPanel), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(goal.name, color = GWhite, fontWeight = FontWeight.Bold)
                            LinearProgressIndicator(progress = { (goal.balanceCents.toDouble() / goal.targetCents).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(), color = GMint)
                            Text(goalMoney(goal.balanceCents) + " / " + goalMoney(goal.targetCents), color = GMuted, fontSize = 12.sp)
                            Text("Prazo: " + goalTime(goal.durationMillis), color = GMuted, fontSize = 11.sp)
                        }
                    }
                }
            }
        } else {
            val ratio = (selected.balanceCents.toDouble() / selected.targetCents).toFloat().coerceIn(0f, 1f)
            val remaining = (selected.createdAt + selected.durationMillis - System.currentTimeMillis()).coerceAtLeast(0L)
            Card(colors = CardDefaults.cardColors(containerColor = GPanel), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("SALDO DA META", color = GMuted, fontSize = 10.sp)
                    Text(goalMoney(selected.balanceCents), color = GWhite, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Objetivo: " + goalMoney(selected.targetCents), color = GMuted)
                    LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth(), color = GMint)
                    Text(if (ratio >= 1f) "Meta alcançada!" else (ratio * 100).toInt().toString() + "% concluído", color = GMint, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(12.dp))
            Card(colors = CardDefaults.cardColors(containerColor = GPanel)) {
                Column(Modifier.padding(16.dp)) {
                    Text("TEMPO RESTANTE", color = GMuted, fontSize = 10.sp)
                    Text(if (ratio >= 1f) "Concluída" else if (remaining == 0L) "Prazo encerrado" else goalTime(remaining), color = GWhite, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Prazo total: " + goalTime(selected.durationMillis), color = GMuted, fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { movement = true }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = GMint)) { Text("Depositar", color = Color.Black) }
                OutlinedButton(onClick = { movement = false }, modifier = Modifier.weight(1f)) { Text("Sacar") }
            }
            OutlinedButton(onClick = { settingsDialog = true }, modifier = Modifier.fillMaxWidth()) { Text("Configurações da meta") }
        }
    }
    if (createDialog) CreateGoalDialog({ createDialog = false }) { n, v, t -> onCreate(n, v, t); createDialog = false }
    if (settingsDialog) AlertDialog(
        onDismissRequest = { settingsDialog = false },
        title = { Text("Configurações") },
        text = { Text(if (selected == null) "Criar uma nova meta personalizada." else "Você pode excluir esta meta e o saldo interno dela.") },
        confirmButton = { TextButton(onClick = { settingsDialog = false; createDialog = true }) { Text("Criar meta") } },
        dismissButton = {
            Row {
                if (selected != null) TextButton(onClick = { onDelete(selected.id); selectedId = null; settingsDialog = false }) { Text("Excluir") }
                TextButton(onClick = { settingsDialog = false }) { Text("Fechar") }
            }
        }
    )
    movement?.let { isDeposit ->
        MovementGoalDialog(isDeposit, selected?.balanceCents ?: 0L, { movement = null }) { value ->
            selected?.let { onMove(it.id, value, isDeposit) }
            movement = null
        }
    }
}

@Composable
private fun CreateGoalDialog(onDismiss: () -> Unit, onSave: (String, Long, Long) -> Unit) {
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var days by remember { mutableStateOf("0") }
    var hours by remember { mutableStateOf("0") }
    var minutes by remember { mutableStateOf("0") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nova meta") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Nome") }, singleLine = true)
                OutlinedTextField(amount, { amount = it }, label = { Text("Valor desejado (R$)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                Text("Prazo personalizado", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    OutlinedTextField(days, { days = it.filter(Char::isDigit) }, Modifier.weight(1f), label = { Text("Dias") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(hours, { hours = it.filter(Char::isDigit) }, Modifier.weight(1f), label = { Text("Horas") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(minutes, { minutes = it.filter(Char::isDigit) }, Modifier.weight(1f), label = { Text("Min") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                }
                error?.let { Text(it, color = Color.Red, fontSize = 11.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val cents = parseGoalMoney(amount)
                val d = days.toLongOrNull() ?: 0L
                val h = hours.toLongOrNull() ?: 0L
                val m = minutes.toLongOrNull() ?: 0L
                val duration = runCatching { Math.addExact(Math.addExact(Math.multiplyExact(d, 86400000L), Math.multiplyExact(h, 3600000L)), Math.multiplyExact(m, 60000L)) }.getOrNull()
                when {
                    name.isBlank() -> error = "Informe o nome."
                    cents == null || cents <= 0L -> error = "Informe um valor válido."
                    duration == null || duration <= 0L -> error = "Informe um prazo maior que zero."
                    else -> onSave(name.trim(), cents, duration)
                }
            }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun MovementGoalDialog(deposit: Boolean, balance: Long, onDismiss: () -> Unit, onConfirm: (Long) -> Unit) {
    var amount by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (deposit) "Depositar" else "Sacar") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("Saldo da meta: " + goalMoney(balance), color = GMuted, fontSize = 12.sp)
                OutlinedTextField(amount, { amount = it }, label = { Text("Valor (R$)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                error?.let { Text(it, color = Color.Red, fontSize = 11.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val value = parseGoalMoney(amount)
                when {
                    value == null || value <= 0L -> error = "Valor inválido."
                    !deposit && value > balance -> error = "Saldo insuficiente."
                    else -> onConfirm(value)
                }
            }) { Text("Confirmar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

private fun parseGoalMoney(input: String): Long? {
    val value = input.trim().replace("R$", "", true).replace(" ", "")
    if (value.isBlank()) return null
    val normalized = if (value.contains(",")) value.replace(".", "").replace(",", ".") else value
    return try { BigDecimal(normalized).setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact() } catch (_: Exception) { null }
}

private fun goalMoney(cents: Long): String = NumberFormat.getCurrencyInstance(Locale("pt", "BR")).format(BigDecimal.valueOf(cents, 2))

private fun goalTime(millis: Long): String {
    var minutes = millis.coerceAtLeast(0L) / 60000L
    val days = minutes / 1440L
    minutes %= 1440L
    val hours = minutes / 60L
    val mins = minutes % 60L
    val parts = mutableListOf<String>()
    if (days > 0L) parts.add(days.toString() + " dias")
    if (hours > 0L) parts.add(hours.toString() + " horas")
    if (mins > 0L || parts.isEmpty()) parts.add(mins.toString() + " min")
    return parts.joinToString(" e ")
}
