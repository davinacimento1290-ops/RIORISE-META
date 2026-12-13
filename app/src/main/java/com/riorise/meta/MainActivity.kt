package com.riorise.meta

import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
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
        store.ensureScreenshotHistory()
        setContent {
            var transactions by remember { mutableStateOf(store.loadTransactions()) }
            var goals by remember { mutableStateOf(store.loadCustomGoals()) }
            var goalStartAt by remember { mutableStateOf(store.loadGoalStartAt()) }
            var backupMessage by remember { mutableStateOf<String?>(null) }
            val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
                if (uri != null) {
                    runCatching {
                        val output = contentResolver.openOutputStream(uri) ?: error("Não foi possível criar o arquivo.")
                        output.use { it.write(store.exportBackupJson().toByteArray(Charsets.UTF_8)) }
                    }.onSuccess { backupMessage = "Backup completo salvo com segurança." }
                     .onFailure { backupMessage = "Falha ao salvar backup: ${it.message ?: "erro desconhecido"}" }
                }
            }
            val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) {
                    runCatching {
                        val input = contentResolver.openInputStream(uri) ?: error("Não foi possível abrir o arquivo.")
                        val json = input.bufferedReader(Charsets.UTF_8).use { it.readText() }
                        store.importBackupJson(json)
                    }.onSuccess { imported ->
                        transactions = imported.first
                        goals = imported.second
                        goalStartAt = store.loadGoalStartAt()
                        backupMessage = "Importação concluída. Os dados existentes foram preservados e os novos foram adicionados."
                    }.onFailure { backupMessage = "Backup não importado: ${it.message ?: "arquivo inválido"}" }
                }
            }
            RioriseApp(
                transactions, goals, goalStartAt,
                { amount, note ->
                    transactions = store.addTransaction(amount, note)
                    goalStartAt = store.loadGoalStartAt()
                },
                { id -> transactions = store.deleteTransaction(id) },
                { name, target, duration -> goals = store.createCustomGoal(name, target, duration) },
                { goalId, amount, deposit -> goals = store.moveCustomGoalMoney(goalId, amount, deposit) },
                { goalId -> goals = store.deleteCustomGoal(goalId) },
                { exportLauncher.launch("RIORISE-backup.json") },
                { importLauncher.launch(arrayOf("application/json", "text/*", "*/*")) },
                backupMessage
            )
        }
    }
}

@Composable
private fun RioriseApp(transactions: List<GoalTransaction>, goals: List<CustomGoal>, goalStartAt: Long?, onAdd: (Long, String) -> Unit, onDelete: (Long) -> Unit, onCreateGoal: (String, Long, Long) -> Unit, onMoveGoal: (Long, Long, Boolean) -> Unit, onDeleteGoal: (Long) -> Unit, onExportBackup: () -> Unit, onImportBackup: () -> Unit, backupMessage: String?) {
    var tab by remember { mutableIntStateOf(0) }
    val total = transactions.sumOf { it.amountCents }
    val progress = ProgressCalculator.calculate(total, startAt = goalStartAt)
    MaterialTheme(colorScheme = darkColorScheme(background = Ink, surface = Panel, primary = Purple, secondary = Mint, onBackground = White, onSurface = White)) {
        Scaffold(
            containerColor = Ink,
            bottomBar = {
                NavigationBar(containerColor = Panel) {
                    listOf("Visão geral", "RIORISE", "Metas", "Carreira", "Histórico").forEachIndexed { index, label ->
                        NavigationBarItem(
                            selected = tab == index,
                            onClick = { tab = index },
                            icon = { Text(listOf("⌂", "◈", "◎", "★", "▤")[index], fontSize = 20.sp, fontWeight = FontWeight.Bold) },
                            label = { Text(label, fontSize = 11.sp) }
                        )
                    }
                }
            }
        ) { inset ->
            when (tab) {
                0 -> OverviewScreen(progress, transactions, goalStartAt, Modifier.padding(inset))
                1 -> RioriseScreen(progress, transactions, onAdd, onSecret = { tab = 5 }, modifier = Modifier.padding(inset))
                2 -> GoalsScreen(goals, onCreateGoal, onMoveGoal, onDeleteGoal, Modifier.padding(inset))
                3 -> CareerScreen(transactions, Modifier.padding(inset))
                4 -> HistoryScreen(transactions, onDelete, onExportBackup, onImportBackup, backupMessage, Modifier.padding(inset))
                else -> SecretScreen(transactions, Modifier.padding(inset))
            }
        }
    }
}

@Composable
private fun OverviewScreen(progress: ProgressCalculator.Progress, transactions: List<GoalTransaction>, goalStartAt: Long?, modifier: Modifier = Modifier) {
    val target = 36_000_000L
    val dayTarget = ProgressCalculator.CENTS_PER_DAY
    val remaining = (target - progress.totalCents).coerceAtLeast(0L)
    val started = goalStartAt != null
    val currentDay = if (started) progress.completedDays.coerceIn(1L, 90L) else 0L
    val daysLeft = if (started) (90L - currentDay).coerceAtLeast(0L) else 90L
    val percent = (progress.totalCents.toDouble() / target.toDouble()).coerceIn(0.0, 1.0).toFloat()
    val today = java.time.LocalDate.now()
    val currentDayAmount = transactions.filter { java.time.Instant.ofEpochMilli(it.createdAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate() == today }.sumOf { it.amountCents }
    val currentDayPercent = (currentDayAmount.toDouble() / dayTarget.toDouble()).coerceIn(0.0, 1.0).toFloat()
    val toNextDay = (dayTarget - currentDayAmount).coerceAtLeast(0L)
    val latest = transactions.maxByOrNull { it.createdAt }
    val recent = transactions.sortedByDescending { it.createdAt }.take(3)
    val average = if (transactions.isNotEmpty()) progress.totalCents / transactions.size else 0L

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Header("RIORISE META", "Visão geral")
            Text("Acompanhe seus depósitos, dias e evolução da meta.", color = Muted, fontSize = 12.sp)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF171C27)), shape = RoundedCornerShape(25.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("OBJETIVO PRINCIPAL", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                            Text("R$ 360.000", color = White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                            Text("Plano de 90 dias • R$ 4.000 por dia", color = Muted, fontSize = 11.sp)
                        }
                        Box(Modifier.size(58.dp).background(Color(0xFF263A37), CircleShape), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy((-2).dp)) {
                                Text("\${(percent * 100).toInt()}%", color = Mint, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                                Text("TOTAL", color = Muted, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Text(money(progress.totalCents), color = White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    Text("TOTAL ACUMULADO", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                    Box(Modifier.fillMaxWidth().height(10.dp).background(Color(0xFF303747), CircleShape)) {
                        Box(Modifier.fillMaxWidth(percent).height(10.dp).background(Mint, CircleShape))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("\${(percent * 100).toInt()}% da meta", color = Mint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("Falta \${money(remaining)}", color = Muted, fontSize = 10.sp)
                    }
                    Divider(color = Color(0xFF343D4D))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("DIA DO DESAFIO", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                            Text(if (started) "$currentDay / 90" else "Não iniciado", color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text("DIAS RESTANTES", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                            Text(daysLeft.toString(), color = if (daysLeft == 0L) Mint else White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = PanelLight), shape = RoundedCornerShape(21.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (!started) "META AINDA NÃO INICIADA" else if (currentDay >= 90L) "DESAFIO CONCLUÍDO" else "SEU DIA ATUAL", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                            Text(if (!started) "Aguardando primeiro depósito" else "DIA $currentDay DE 90", color = White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Box(Modifier.size(46.dp).background(Color(0xFF263A37), CircleShape), contentAlignment = Alignment.Center) {
                            Text(if (!started) "—" else currentDay.toString(), color = Mint, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Progresso deste dia", color = Muted, fontSize = 11.sp)
                        Text("\${(currentDayPercent * 100).toInt()}%", color = Mint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(Modifier.fillMaxWidth().height(9.dp).background(Color(0xFF303747), CircleShape)) {
                        Box(Modifier.fillMaxWidth(currentDayPercent).height(9.dp).background(Purple, CircleShape))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("DEPOSITADO HOJE", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            Text(money(currentDayAmount), color = White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text("FALTA PARA R$ 4.000 HOJE", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            Text(if (toNextDay == 0L) "Meta diária atingida" else money(toNextDay), color = Mint, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(if (started) "Início da meta: " + formatDateOnly(goalStartAt!!) + ". O contador avança uma vez por dia do calendário; depósitos acima de R$ 4.000 não pulam dias." else "O contador começa automaticamente na data do primeiro depósito.", color = Muted, fontSize = 10.sp, lineHeight = 14.sp)
                }
            }
        }
        item {
            Text("RESUMO DA CONTA", color = White, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                MetricCard("TOTAL GUARDADO", money(progress.totalCents), Modifier.weight(1f))
                MetricCard("FALTA PARA R$ 360 MIL", money(remaining), Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                MetricCard("DEPÓSITOS", transactions.size.toString(), Modifier.weight(1f))
                MetricCard("MÉDIA POR DEPÓSITO", money(average), Modifier.weight(1f))
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("ÚLTIMA MOVIMENTAÇÃO", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.9.sp)
                        Text(latest?.let { money(it.amountCents) } ?: "Nenhum depósito", color = White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(latest?.let { formatDate(it.createdAt) } ?: "Seu primeiro depósito aparecerá aqui.", color = Muted, fontSize = 10.sp)
                    }
                    Box(Modifier.size(38.dp).background(Color(0xFF263A37), CircleShape), contentAlignment = Alignment.Center) {
                        Text("↗", color = Mint, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item { Text("DEPÓSITOS RECENTES", color = White, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp) }
        if (recent.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
                    Text("Seus depósitos aparecerão aqui assim que forem registrados.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(16.dp))
                }
            }
        } else {
            items(recent, key = { it.id }) { transaction ->
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(34.dp).background(Color(0xFF263A37), CircleShape), contentAlignment = Alignment.Center) {
                            Text("+", color = Mint, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(transaction.note.ifBlank { "Depósito RIORISE" }, color = White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(formatDate(transaction.createdAt), color = Muted, fontSize = 10.sp)
                        }
                        Spacer(Modifier.width(7.dp))
                        Text("+ \${money(transaction.amountCents)}", color = Mint, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun LatestDepositCard(transactions: List<GoalTransaction>) {
    val latest = transactions.maxByOrNull { it.createdAt }
    if (latest == null) {
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("ÚLTIMO DEPÓSITO", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                Text("Nenhum depósito registrado", color = White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("Seu primeiro registro aparecerá aqui.", color = Muted, fontSize = 11.sp)
            }
        }
        return
    }
    val previousBalance = (transactions.sumOf { it.amountCents } - latest.amountCents).coerceAtLeast(0L)
    val increase = if (previousBalance > 0L) latest.amountCents.toDouble() / previousBalance.toDouble() * 100.0 else null
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("ÚLTIMO DEPÓSITO", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp, modifier = Modifier.weight(1f))
                Text("● REGISTRADO", color = Mint, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            }
            Text("+ " + money(latest.amountCents), color = Mint, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Text(formatDate(latest.createdAt), color = Muted, fontSize = 11.sp)
            Divider(color = Color(0xFF343D4D))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("AUMENTO SOBRE O SALDO ANTERIOR", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                    Text(increase?.let { "+ " + String.format(Locale("pt", "BR"), "%.2f%%", it) } ?: "Primeiro depósito", color = White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("ANTES", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    Text(money(previousBalance), color = White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Text("Percentual calculado comparando este depósito com o saldo acumulado antes dele.", color = Muted, fontSize = 10.sp, lineHeight = 14.sp)
        }
    }
}

@Composable
private fun RioriseScreen(progress: ProgressCalculator.Progress, transactions: List<GoalTransaction>, onAdd: (Long, String) -> Unit, onSecret: () -> Unit, modifier: Modifier = Modifier) {
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    Column(modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Header("META FINANCEIRA", "RIORISE", onSecret = onSecret)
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
                val todayTotal = transactions.filter {
                    java.time.Instant.ofEpochMilli(it.createdAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate() == java.time.LocalDate.now()
                }.sumOf { it.amountCents }
                val todayRemaining = (ProgressCalculator.CENTS_PER_DAY - todayTotal).coerceAtLeast(0L)
                Text("META DE HOJE", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Text(if (todayRemaining == 0L) "R$ 4.000 atingidos" else money(todayRemaining), color = Mint, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text(if (todayRemaining == 0L) "meta diária concluída; o contador segue pelo calendário" else "faltam para alcançar R$ 4.000 hoje", color = Muted, fontSize = 12.sp)
            }
        }
    }
}



@Composable
private fun CareerScreen(transactions: List<GoalTransaction>, modifier: Modifier = Modifier) {
    val total = transactions.sumOf { it.amountCents }
    val completedDays = total / ProgressCalculator.CENTS_PER_DAY
    val activeDays = transactions.map { dayKey(it.createdAt) }.distinct().size
    val xp = total / 10_000L + completedDays * 100L + activeDays * 25L
    var level = 1
    var remainingXp = xp
    var nextLevelXp = 250L
    while (level < 100 && remainingXp >= nextLevelXp) {
        remainingXp -= nextLevelXp
        level++
        nextLevelXp = 250L + (level - 1L) * 100L
    }
    if (level == 100) remainingXp = 0L
    val today = dayKey(System.currentTimeMillis())
    val todayTransactions = transactions.filter { dayKey(it.createdAt) == today }
    val todayTotal = todayTransactions.sumOf { it.amountCents }
    val todayCount = todayTransactions.size
    val achievements = listOf(
        CareerAchievement("Primeiro passo", "Registre seu primeiro valor.", transactions.isNotEmpty()),
        CareerAchievement("Ritmo iniciado", "Complete seu primeiro dia de R$ 4.000.", completedDays >= 1),
        CareerAchievement("Dez mil", "Acumule R$ 10.000.", total >= 1_000_000L),
        CareerAchievement("Meio caminho", "Acumule R$ 50.000.", total >= 5_000_000L),
        CareerAchievement("Seis dígitos", "Acumule R$ 100.000.", total >= 10_000_000L),
        CareerAchievement("Lenda RIORISE", "Alcance os R$ 360.000.", total >= 36_000_000L),
        CareerAchievement("Semana ativa", "Registre valores em 7 dias diferentes.", activeDays >= 7),
        CareerAchievement("Colecionador", "Faça 30 lançamentos.", transactions.size >= 30)
    )
    val missions = listOf(
        CareerMission("Entrar no jogo", "Faça pelo menos um lançamento hoje.", if (todayCount > 0) 1L else 0L, 1L, "lançamento"),
        CareerMission("Construir progresso", "Acumule R$ 4.000 hoje.", todayTotal.coerceAtMost(400_000L), 400_000L, "R$"),
        CareerMission("Manter a sequência", "Faça 2 lançamentos hoje.", todayCount.toLong().coerceAtMost(2L), 2L, "lançamentos")
    )
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 20.dp)) {
        Header("SUA JORNADA", "Modo carreira")
        Spacer(Modifier.height(6.dp))
        Text("Transforme cada avanço em experiência e conquistas.", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(14.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("NÍVEL $level", color = Purple, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                                Text(if (level == 100) "Lenda máxima" else "Sua evolução continua", color = White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Box(Modifier.size(58.dp).background(Color(0xFF30264B), CircleShape), contentAlignment = Alignment.Center) {
                                Text(level.toString(), color = White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        Text("$xp XP conquistados", color = Mint, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        LinearProgressIndicator(progress = { if (level == 100) 1f else (remainingXp.toFloat() / nextLevelXp.toFloat()).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(8.dp), color = Mint, trackColor = Color(0xFF303747))
                        Text(if (level == 100) "Nível máximo alcançado." else remainingXp.toString() + " / " + nextLevelXp + " XP para o próximo nível", color = Muted, fontSize = 11.sp)
                        Text("XP calculado pelo total acumulado, dias concluídos e dias com atividade. Excluir um lançamento recalcula o progresso.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                    }
                }
            }
            item {
                Text("MISSÕES DE HOJE", color = White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("As missões reiniciam automaticamente a cada novo dia.", color = Muted, fontSize = 11.sp)
            }
            items(missions) { mission ->
                val ratio = mission.current.toFloat() / mission.target.toFloat()
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(17.dp)) {
                    Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(mission.title, color = White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(mission.description, color = Muted, fontSize = 11.sp)
                            }
                            Text(if (mission.current >= mission.target) "✓" else (ratio * 100).toInt().toString() + "%", color = if (mission.current >= mission.target) Mint else Purple, fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(progress = { ratio.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(6.dp), color = if (mission.current >= mission.target) Mint else Purple, trackColor = Color(0xFF303747))
                        Text(if (mission.unit == "R$") money(mission.current) + " / " + money(mission.target) else mission.current.toString() + " / " + mission.target + " " + mission.unit, color = Muted, fontSize = 10.sp)
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("CONQUISTAS", color = White, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(achievements.count { it.unlocked }.toString() + " / " + achievements.size + " desbloqueadas", color = Mint, fontSize = 11.sp)
                }
            }
            items(achievements) { achievement ->
                Card(colors = CardDefaults.cardColors(containerColor = if (achievement.unlocked) PanelLight else Panel), shape = RoundedCornerShape(16.dp)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(38.dp).background(if (achievement.unlocked) Color(0xFF263A37) else Color(0xFF252B37), CircleShape), contentAlignment = Alignment.Center) {
                            Text(if (achievement.unlocked) "★" else "🔒", color = if (achievement.unlocked) Mint else Muted, fontSize = 17.sp)
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(achievement.title, color = White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(achievement.description, color = Muted, fontSize = 11.sp)
                        }
                        Text(if (achievement.unlocked) "LIBERADA" else "BLOQUEADA", color = if (achievement.unlocked) Mint else Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard("DIAS ATIVOS", activeDays.toString(), Modifier.weight(1f))
                    MetricCard("LANÇAMENTOS", transactions.size.toString(), Modifier.weight(1f))
                }
            }
        }
    }
}

private data class CareerAchievement(val title: String, val description: String, val unlocked: Boolean)
private data class CareerMission(val title: String, val description: String, val current: Long, val target: Long, val unit: String)

@Composable
private fun SecretScreen(transactions: List<GoalTransaction>, modifier: Modifier = Modifier) {
    val goalCents = 36_000_000L
    val totalCents = transactions.sumOf { it.amountCents }
    val firstDeposit = transactions.minOfOrNull { it.createdAt }
    val elapsedDays = firstDeposit?.let { calendarDaysBetween(it, System.currentTimeMillis()) } ?: 0L
    val averagePerDay = if (elapsedDays > 0L) totalCents / elapsedDays else 0L
    val remaining = (goalCents - totalCents).coerceAtLeast(0L)
    val estimatedDays = if (averagePerDay > 0L && remaining > 0L) (remaining + averagePerDay - 1L) / averagePerDay else 0L
    val dailyGroups = transactions.groupBy { dayKey(it.createdAt) }.toSortedMap(compareByDescending { it })

    Column(modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 22.dp)) {
        Header("ÁREA PRIVADA", "RIORISE SECRET")
        Spacer(Modifier.height(6.dp))
        Text("Seu ritmo real até os R$ 360 mil.", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(16.dp))
        LazyColumn(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("TEMPO REGISTRADO", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                        Text(if (elapsedDays > 0) "$elapsedDays dias" else "Aguardando primeiro depósito", color = White, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
                        if (firstDeposit != null) Text("Desde " + formatDateOnly(firstDeposit), color = Muted, fontSize = 12.sp)
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard("MÉDIA POR DIA", if (elapsedDays > 0) money(averagePerDay) else "—", Modifier.weight(1f))
                    MetricCard("FALTA PARA R$ 360 MIL", money(remaining), Modifier.weight(1f))
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = PanelLight), shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("PREVISÃO ATÉ R$ 360.000", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                        Text(
                            when {
                                totalCents >= goalCents -> "Meta de R$ 360 mil alcançada!"
                                averagePerDay <= 0L -> "Adicione depósitos para calcular"
                                else -> "Aproximadamente $estimatedDays dias restantes"
                            },
                            color = Mint, fontSize = 20.sp, fontWeight = FontWeight.Bold
                        )
                        Text("Estimativa baseada na média desde o primeiro lançamento. Não é uma garantia; o resultado muda conforme seus depósitos.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                    }
                }
            }
            item {
                Text("DIAS COM MOVIMENTAÇÃO", color = White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("Cada data mostra quanto você adicionou naquele dia.", color = Muted, fontSize = 12.sp)
            }
            if (dailyGroups.isEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
                        Text("Nenhum depósito registrado ainda.", modifier = Modifier.padding(18.dp), color = Muted, fontSize = 13.sp)
                    }
                }
            } else {
                items(dailyGroups.entries.toList(), key = { it.key }) { entry ->
                    val dayTotal = entry.value.sumOf { it.amountCents }
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(17.dp)) {
                        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(formatDayKey(entry.key), color = White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text("+ " + money(dayTotal), color = Mint, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                            Text(entry.value.size.toString() + " lançamento(s) neste dia", color = Muted, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

private fun dayKey(timestamp: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(timestamp))

private fun formatDayKey(key: String): String {
    val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(key) ?: return key
    return SimpleDateFormat("EEEE, dd/MM/yyyy", Locale("pt", "BR")).format(date)
}

private fun formatDateOnly(timestamp: Long): String =
    SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date(timestamp))

private fun calendarDaysBetween(start: Long, end: Long): Long {
    val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val startDate = formatter.parse(formatter.format(Date(start))) ?: return 1L
    val endDate = formatter.parse(formatter.format(Date(end))) ?: return 1L
    return ((endDate.time - startDate.time) / 86_400_000L + 1L).coerceAtLeast(1L)
}

@Composable
private fun HistoryScreen(transactions: List<GoalTransaction>, onDelete: (Long) -> Unit, onExportBackup: () -> Unit, onImportBackup: () -> Unit, backupMessage: String?, modifier: Modifier = Modifier) {
    var newestFirst by remember { mutableStateOf(true) }
    val chronological = transactions.sortedWith(compareBy<GoalTransaction> { it.createdAt }.thenBy { it.id })
    var runningBalance = 0L
    val balanceAfter = chronological.associate { transaction ->
        runningBalance = Math.addExact(runningBalance, transaction.amountCents)
        transaction.id to runningBalance
    }
    val displayed = if (newestFirst) chronological.asReversed() else chronological
    val clipboard = LocalClipboardManager.current
    val totalCents = chronological.sumOf { it.amountCents }
    val exportHistory = buildString {
        appendLine("RIORISE META — HISTÓRICO")
        appendLine("Gerado em: " + formatDate(System.currentTimeMillis()))
        appendLine("Total acumulado: " + money(totalCents))
        appendLine("Quantidade de depósitos: " + chronological.size)
        appendLine()
        appendLine("DEPÓSITOS (ordem cronológica)")
        var balance = 0L
        chronological.forEachIndexed { index, transaction ->
            balance = Math.addExact(balance, transaction.amountCents)
            appendLine("${index + 1}. ${formatDate(transaction.createdAt)}")
            appendLine("   Valor: ${money(transaction.amountCents)}")
            if (transaction.note.isNotBlank()) appendLine("   Descrição: ${transaction.note}")
            appendLine("   Saldo após depósito: ${money(balance)}")
            appendLine()
        }
        appendLine("Saldo final: " + money(balance))
    }

    Column(modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 20.dp)) {
        Header("REGISTROS", "Histórico")
        Spacer(Modifier.height(6.dp))
        Text("Acompanhe cada depósito, quando foi feito e como o saldo evoluiu.", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(14.dp))

        Button(
            onClick = { clipboard.setText(AnnotatedString(exportHistory)) },
            enabled = chronological.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Purple, contentColor = Color.White)
        ) {
            Text("▣  Copiar histórico organizado", fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onExportBackup, modifier = Modifier.weight(1f), shape = RoundedCornerShape(13.dp)) {
                Text("Salvar backup", fontSize = 12.sp)
            }
            OutlinedButton(onClick = onImportBackup, modifier = Modifier.weight(1f), shape = RoundedCornerShape(13.dp)) {
                Text("Importar backup", fontSize = 12.sp)
            }
        }
        backupMessage?.let { Text(it, color = if (it.startsWith("Falha") || it.startsWith("Backup não")) Color(0xFFFF9999) else Mint, fontSize = 11.sp, lineHeight = 15.sp) }

        Card(colors = CardDefaults.cardColors(containerColor = PanelLight), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("RESUMO DO HISTÓRICO", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(money(transactions.sumOf { it.amountCents }), color = White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                        Text("saldo acumulado", color = Muted, fontSize = 11.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(transactions.size.toString(), color = Mint, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                        Text(if (transactions.size == 1) "depósito" else "depósitos", color = Muted, fontSize = 11.sp)
                    }
                }
                val latest = transactions.maxByOrNull { it.createdAt }
                if (latest != null) {
                    Divider(color = Color(0xFF343D4D))
                    Text("ÚLTIMO DEPÓSITO", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(formatDate(latest.createdAt), color = White, fontSize = 11.sp)
                        Text("+ " + money(latest.amountCents), color = Mint, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("MOVIMENTAÇÕES", color = White, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
            FilterChip(
                selected = newestFirst,
                onClick = { newestFirst = true },
                label = { Text("Recentes") },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFF30264B), selectedLabelColor = White)
            )
            Spacer(Modifier.width(6.dp))
            FilterChip(
                selected = !newestFirst,
                onClick = { newestFirst = false },
                label = { Text("Antigos") },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFF30264B), selectedLabelColor = White)
            )
        }
        Spacer(Modifier.height(8.dp))

        if (displayed.isEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ainda não há depósitos", color = White, fontWeight = FontWeight.SemiBold)
                    Text("Adicione o primeiro valor na aba RIORISE. Ele ficará salvo neste aparelho.", color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
                items(displayed, key = { it.id }) { item ->
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(17.dp)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(38.dp).background(Color(0xFF263A37), CircleShape), contentAlignment = Alignment.Center) {
                                    Text("+", color = Mint, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.width(11.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(item.note.ifBlank { "Depósito RIORISE" }, color = White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(formatDate(item.createdAt), color = Muted, fontSize = 10.sp)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("+ " + money(item.amountCents), color = Mint, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("DEPÓSITO", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                                }
                            }
                            Divider(color = Color(0xFF2D3543))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text("SALDO APÓS ESTE DEPÓSITO", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                                    Text(money(balanceAfter[item.id] ?: 0L), color = White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                                TextButton(onClick = { onDelete(item.id) }, contentPadding = PaddingValues(horizontal = 5.dp, vertical = 0.dp)) {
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
private fun Header(eyebrow: String, title: String, onSecret: (() -> Unit)? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(eyebrow, color = Purple, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Text(
            title,
            modifier = if (onSecret != null) Modifier.pointerInput(onSecret) {
                detectTapGestures(onLongPress = { onSecret() })
            } else Modifier,
            color = White,
            fontSize = 29.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
private fun ProgressHero(p: ProgressCalculator.Progress) {
    val target = 36_000_000L
    val remaining = (target - p.totalCents).coerceAtLeast(0L)
    val percent = (p.totalCents.toDouble() / target.toDouble()).coerceIn(0.0, 1.0).toFloat()
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(19.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("DESAFIO DE 90 DIAS", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                Spacer(Modifier.weight(1f))
                Text((percent * 100).toInt().toString() + "%", color = Purple, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Text(p.completedDays.toString() + " / 90 dias", color = White, fontSize = 29.sp, fontWeight = FontWeight.ExtraBold)
            Box(Modifier.fillMaxWidth().height(9.dp).background(Color(0xFF2A3040), CircleShape)) {
                Box(Modifier.fillMaxWidth(percent).height(9.dp).background(Mint, CircleShape))
            }
            Text(money(p.totalCents) + " de R$ 360.000", color = White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(if (p.completedDays >= 90L) "90 dias concluídos" else "Faltam " + (90L - p.completedDays) + " dias", color = Mint, fontSize = 11.sp)
                Text("Falta " + money(remaining), color = Muted, fontSize = 11.sp)
            }
            Text("O dia é contado pela data de início da meta, não pelo total depositado.", color = Muted, fontSize = 11.sp)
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

private fun formatDateOnly(timestamp: Long): String =
    SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date(timestamp))
