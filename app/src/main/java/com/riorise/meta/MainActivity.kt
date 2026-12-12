package com.riorise.meta

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Ink = Color(0xFF090B10)
private val Panel = Color(0xFF141923)
private val PanelLight = Color(0xFF1B2330)
private val Purple = Color(0xFF9B78FF)
private val Mint = Color(0xFF62E6B5)
private val Muted = Color(0xFF929BAA)
private val White = Color(0xFFF5F6FA)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = GoalStore(this)
        setContent {
            var transactions by remember { mutableStateOf(store.loadTransactions()) }
            RioriseApp(transactions, { amount, note -> transactions = store.addTransaction(amount, note) }, { id -> transactions = store.deleteTransaction(id) })
        }
    }
}

@Composable
private fun RioriseApp(transactions: List<GoalTransaction>, onAdd: (Long, String) -> Unit, onDelete: (Long) -> Unit) {
    var tab by remember { mutableIntStateOf(1) }
    val total = transactions.sumOf { it.amountCents }
    val progress = ProgressCalculator.calculate(total)
    MaterialTheme(colorScheme = darkColorScheme(background = Ink, surface = Panel, primary = Purple, secondary = Mint, onBackground = White, onSurface = White)) {
        Scaffold(
            containerColor = Ink,
            bottomBar = {
                NavigationBar(containerColor = Panel) {
                    listOf("Visão geral", "RIORISE", "Histórico").forEachIndexed { index, label ->
                        NavigationBarItem(
                            selected = tab == index,
                            onClick = { tab = index },
                            icon = { Text(listOf("⌂", "◈", "▤")[index], fontSize = 20.sp, fontWeight = FontWeight.Bold) },
                            label = { Text(label, fontSize = 11.sp) }
                        )
                    }
                }
            }
        ) { inset ->
            when (tab) {
                0 -> OverviewScreen(progress, transactions.size, Modifier.padding(inset))
                1 -> RioriseScreen(progress, onAdd, Modifier.padding(inset))
                else -> HistoryScreen(transactions, onDelete, Modifier.padding(inset))
            }
        }
    }
}

@Composable
private fun OverviewScreen(progress: ProgressCalculator.Progress, count: Int, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(17.dp)) {
        Header("SEU PAINEL", "Visão geral")
        Text("Seu progresso, em um só lugar.", color = Muted, fontSize = 14.sp)
        ProgressHero(progress)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard("VALOR ACUMULADO", money(progress.totalCents), Modifier.weight(1f))
            MetricCard("DIAS CONCLUÍDOS", progress.completedDays.toString(), Modifier.weight(1f))
        }
        MetricCard("LANÇAMENTOS", count.toString(), Modifier.fillMaxWidth())
        Text("Cada R$ 4.000 acumulados completam um dia. O contador continua depois do dia 90.", color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
    }
}

@Composable
private fun RioriseScreen(progress: ProgressCalculator.Progress, onAdd: (Long, String) -> Unit, modifier: Modifier = Modifier) {
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    Column(modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Header("META FINANCEIRA", "RIORISE")
        Text("Um passo de cada vez. Sem limite de dias.", color = Muted, fontSize = 14.sp)
        ProgressHero(progress)
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                Text("Adicionar valor", color = White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text("Os valores são acumulativos. Você pode adicionar várias parcelas ou vários dias de uma vez.", color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                OutlinedTextField(
                    value = amount, onValueChange = { amount = it; error = null }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Valor em reais") }, placeholder = { Text("Ex.: 2.000,00") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors()
                )
                OutlinedTextField(
                    value = note, onValueChange = { note = it }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Descrição (opcional)") }, placeholder = { Text("Ex.: meta da semana") },
                    singleLine = true, colors = fieldColors()
                )
                error?.let { Text(it, color = Color(0xFFFF8B8B), fontSize = 12.sp) }
                Button(
                    onClick = {
                        val cents = parseMoney(amount)
                        if (cents == null || cents <= 0L) error = "Digite um valor válido, maior que zero."
                        else { onAdd(cents, note); amount = ""; note = ""; error = null }
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Purple, contentColor = Color.White)
                ) { Text("Adicionar ao RIORISE", fontWeight = FontWeight.Bold) }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = PanelLight), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("PRÓXIMO DIA", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Text(money(ProgressCalculator.CENTS_PER_DAY - progress.remainingCents), color = Mint, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("faltam para completar mais um dia", color = Muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun HistoryScreen(transactions: List<GoalTransaction>, onDelete: (Long) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 22.dp)) {
        Header("REGISTROS", "Histórico")
        Spacer(Modifier.height(8.dp))
        Text(transactions.size.toString() + " lançamento(s) salvos neste aparelho.", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(15.dp))
        if (transactions.isEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ainda não há lançamentos", color = White, fontWeight = FontWeight.SemiBold)
                    Text("Adicione o primeiro valor na aba RIORISE. Ele ficará salvo depois de fechar o aplicativo.", color = Muted, fontSize = 13.sp)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(transactions, key = { it.id }) { item ->
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(17.dp)) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(38.dp).background(Color(0xFF263A37), CircleShape), contentAlignment = Alignment.Center) {
                                Text("+", color = Mint, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(11.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.note.ifBlank { "Depósito RIORISE" }, color = White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(formatDate(item.createdAt), color = Muted, fontSize = 11.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("+ " + money(item.amountCents), color = Mint, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                TextButton(onClick = { onDelete(item.id) }, contentPadding = PaddingValues(0.dp)) {
                                    Text("Excluir", color = Color(0xFFFF9999), fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(eyebrow: String, title: String) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(eyebrow, color = Purple, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Text(title, color = White, fontSize = 29.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun ProgressHero(p: ProgressCalculator.Progress) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(19.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).background(Mint, CircleShape))
                Spacer(Modifier.width(8.dp))
                Text("PROGRESSO RIORISE", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                Spacer(Modifier.weight(1f))
                Text("META 90 DIAS", color = Purple, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(p.completedDays.toString(), color = White, fontSize = 53.sp, fontWeight = FontWeight.ExtraBold)
                Text(" / 90 dias", color = Muted, fontSize = 16.sp, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
            }
            Box(Modifier.fillMaxWidth().height(9.dp).background(Color(0xFF2A3040), CircleShape)) {
                Box(Modifier.fillMaxWidth(p.goalProgress).height(9.dp).background(Mint, CircleShape))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text((p.goalProgress * 100).toInt().toString() + "% da meta inicial", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(if (p.isInitialGoalComplete) "Meta concluída ✓" else "Rumo aos 90", color = Muted, fontSize = 12.sp)
            }
            Text("Saldo acumulado: " + money(p.totalCents), color = White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text("Restante para o próximo dia: " + money(ProgressCalculator.CENTS_PER_DAY - p.remainingCents), color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp), modifier = modifier) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(label, color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(value, color = White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = White, unfocusedTextColor = White,
    focusedBorderColor = Purple, unfocusedBorderColor = Color(0xFF343D4D),
    focusedLabelColor = Purple, unfocusedLabelColor = Muted, cursorColor = Purple
)

private fun parseMoney(input: String): Long? {
    val cleaned = input.trim().replace("R$", "", ignoreCase = true).replace(" ", "")
    if (cleaned.isBlank()) return null

    // Brazilian format: 1.234,56. Also accept decimal-dot input such as 1234.56.
    val normalized = if (cleaned.contains(",")) {
        cleaned.replace(".", "").replace(",", ".")
    } else {
        val dotCount = cleaned.count { it == '.' }
        if (dotCount == 1 && cleaned.substringAfterLast('.').length in 1..2) cleaned
        else cleaned.replace(".", "")
    }

    return try {
        BigDecimal(normalized).setScale(2, RoundingMode.HALF_UP)
            .movePointRight(2).longValueExact()
    } catch (_: Exception) {
        null
    }
}

private fun money(cents: Long): String =
    NumberFormat.getCurrencyInstance(Locale("pt", "BR")).format(BigDecimal.valueOf(cents, 2))

private fun formatDate(timestamp: Long): String =
    SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale("pt", "BR")).format(Date(timestamp))
