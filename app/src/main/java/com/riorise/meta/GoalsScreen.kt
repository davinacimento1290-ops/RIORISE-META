package com.riorise.meta

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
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
    val totalTarget = goals.sumOf { it.targetCents }
    val totalSaved = goals.sumOf { it.balanceCents }

    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (selected == null) "PLANEJAMENTO PESSOAL" else "DETALHES DO OBJETIVO", color = GPurple, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                    Text(selected?.name ?: "Minhas metas", color = GWhite, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (selected != null) TextButton(onClick = { selectedId = null }) { Text("Voltar", color = GMint) }
                else TextButton(onClick = { settingsDialog = true }) { Text("⚙", color = GWhite, fontSize = 21.sp) }
            }
            Text(if (selected == null) "Organize seus objetivos e acompanhe cada conquista." else "Acompanhe o saldo, o prazo e os movimentos desta meta.", color = GMuted, fontSize = 12.sp)
        }
        if (selected == null) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2330)), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("RESUMO DAS SUAS METAS", color = GMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(goals.size.toString(), color = GWhite, fontSize = 31.sp, fontWeight = FontWeight.ExtraBold)
                            Text(if (goals.size == 1) " objetivo criado" else " objetivos criados", color = GMuted, fontSize = 12.sp, modifier = Modifier.padding(start = 7.dp, bottom = 5.dp))
                        }
                        LinearProgressIndicator(progress = { if (totalTarget > 0L) (totalSaved.toDouble() / totalTarget).toFloat().coerceIn(0f, 1f) else 0f }, modifier = Modifier.fillMaxWidth().height(8.dp), color = GMint, trackColor = Color(0xFF303747))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("GUARDADO", color = GMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text(goalMoney(totalSaved), color = GMint, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("OBJETIVO TOTAL", color = GMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text(goalMoney(totalTarget), color = GWhite, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            item {
                Button(onClick = { createDialog = true }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = GPurple)) {
                    Text("+  Criar nova meta", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
            if (goals.isEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = GPanel), shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.size(52.dp).background(Color(0xFF30264B), CircleShape), contentAlignment = Alignment.Center) { Text("◎", color = GPurple, fontSize = 26.sp) }
                            Text("Seu próximo objetivo começa aqui", color = GWhite, fontWeight = FontWeight.Bold)
                            Text("Crie uma meta, defina o valor e escolha um prazo. Depois, registre os depósitos dentro dela.", color = GMuted, fontSize = 12.sp, lineHeight = 18.sp)
                        }
                    }
                }
            } else {
                item { Text("SEUS OBJETIVOS", color = GWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp) }
                items(goals, key = { it.id }) { goal ->
                    val ratio = (goal.balanceCents.toDouble() / goal.targetCents.toDouble()).toFloat().coerceIn(0f, 1f)
                    val remaining = (goal.createdAt + goal.durationMillis - System.currentTimeMillis()).coerceAtLeast(0L)
                    Card(onClick = { selectedId = goal.id }, colors = CardDefaults.cardColors(containerColor = GPanel), shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(goal.name, color = GWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(if (ratio >= 1f) "Objetivo concluído" else "Prazo: " + goalTime(remaining), color = GMuted, fontSize = 11.sp)
                                }
                                Text((ratio * 100).toInt().toString() + "%", color = GMint, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth().height(7.dp), color = GMint, trackColor = Color(0xFF303747))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(goalMoney(goal.balanceCents), color = GWhite, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text("de " + goalMoney(goal.targetCents), color = GMuted, fontSize = 11.sp)
                            }
                            Text("Abrir detalhes  →", color = GPurple, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            val ratio = (selected.balanceCents.toDouble() / selected.targetCents.toDouble()).toFloat().coerceIn(0f, 1f)
            val remaining = (selected.createdAt + selected.durationMillis - System.currentTimeMillis()).coerceAtLeast(0L)
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2330)), shape = RoundedCornerShape(23.dp)) {
                    Column(Modifier.fillMaxWidth().padding(19.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("SALDO ATUAL", color = GMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        Text(goalMoney(selected.balanceCents), color = GWhite, fontSize = 29.sp, fontWeight = FontWeight.ExtraBold)
                        Text("Objetivo de " + goalMoney(selected.targetCents), color = GMuted, fontSize = 12.sp)
                        LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth().height(10.dp), color = GMint, trackColor = Color(0xFF303747))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text((ratio * 100).toInt().toString() + "% concluído", color = GMint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(if (ratio >= 1f) "Concluída ✓" else "Faltam " + goalMoney((selected.targetCents - selected.balanceCents).coerceAtLeast(0L)), color = GMuted, fontSize = 11.sp)
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GoalDetailMetric("TEMPO RESTANTE", if (ratio >= 1f) "Concluída" else if (remaining == 0L) "Prazo encerrado" else goalTime(remaining), Modifier.weight(1f))
                    GoalDetailMetric("PRAZO DEFINIDO", goalTime(selected.durationMillis), Modifier.weight(1f))
                }
            }
            item {
                Text("MOVIMENTAR SALDO", color = GWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { movement = true }, modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = GMint)) { Text("+ Depositar", color = Color.Black, fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = { movement = false }, modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(14.dp)) { Text("− Retirar", color = GWhite, fontWeight = FontWeight.Bold) }
                }
            }
            item {
                OutlinedButton(onClick = { settingsDialog = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text("Configurações da meta", color = GMuted) }
            }
        }
    }

    if (createDialog) CreateGoalDialog({ createDialog = false }) { name, value, duration ->
        onCreate(name, value, duration)
        createDialog = false
    }
    if (settingsDialog) AlertDialog(
        onDismissRequest = { settingsDialog = false },
        title = { Text("Configurações da meta") },
        text = { Text(if (selected == null) "Crie um novo objetivo com valor e prazo próprios." else "Excluir esta meta também apaga o saldo interno associado a ela.") },
        confirmButton = { TextButton(onClick = { settingsDialog = false; createDialog = true }) { Text("Criar meta") } },
        dismissButton = {
            Row {
                if (selected != null) TextButton(onClick = { onDelete(selected.id); selectedId = null; settingsDialog = false }) { Text("Excluir", color = Color(0xFFFF9999)) }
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
private fun GoalDetailMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Card(colors = CardDefaults.cardColors(containerColor = GPanel), shape = RoundedCornerShape(16.dp), modifier = modifier) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label, color = GMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text(value, color = GWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold)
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
