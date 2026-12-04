package com.aethertune.optimizer.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aethertune.optimizer.ui.theme.Alert
import com.aethertune.optimizer.ui.theme.Cyan
import com.aethertune.optimizer.ui.theme.Ink
import com.aethertune.optimizer.ui.theme.Ok
import com.aethertune.optimizer.ui.theme.Panel
import com.aethertune.optimizer.ui.theme.TextDim
import com.aethertune.optimizer.ui.theme.TextMain
import com.aethertune.optimizer.ui.theme.Violet
import com.aethertune.optimizer.ui.theme.VioletDeep

@Composable
fun DashboardScreen(vm: OptimizerViewModel, onMenu: () -> Unit) {
    val s = vm.state
    val ramPct = pct(s.totalMb - s.availMb, s.totalMb)
    val diskPct = pct(s.storageUsedMb, s.storageTotalMb)
    Page(onMenu, "Painel") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Mark()
            Column(Modifier.weight(1f)) {
                Text("AetherTune", style = MaterialTheme.typography.titleLarge)
                Text("Seu dispositivo no máximo", color = TextDim, style = MaterialTheme.typography.bodySmall)
            }
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Ring(s.cpu, "Uso da CPU") }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Metric("CPU", if (s.cpu < 0) "lendo" else "${s.cpu}%", s.cpu.coerceAtLeast(0) / 100f, Modifier.weight(1f))
            Metric("RAM", "$ramPct%", ramPct / 100f, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Metric("Bateria", num(s.battery), s.battery.coerceAtLeast(0) / 100f, Modifier.weight(1f))
            Metric("Armazenamento", "$diskPct%", diskPct / 100f, Modifier.weight(1f))
        }
        Glass {
            Text("Otimização recomendada", color = TextMain, fontWeight = FontWeight.Medium)
            Text("Aplica o que está marcado em Otimização. Números acima são leitura do aparelho.", color = TextDim, style = MaterialTheme.typography.bodySmall)
            Button(
                onClick = vm::prepare,
                enabled = !s.busy,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                contentPadding = PaddingValues(0.dp),
            ) {
                Box(
                    Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(VioletDeep, Violet, Cyan)), RoundedCornerShape(14.dp)).padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(if (s.busy) "Aplicando" else "OTIMIZAR AGORA", color = Color.White, fontWeight = FontWeight.Bold) }
            }
        }
        Text(s.batteryLine.ifBlank { "Bateria ${num(s.battery)}" }, color = TextDim, style = MaterialTheme.typography.bodySmall)
        if (s.thermalLine.isNotBlank()) Text(s.thermalLine, color = TextDim, style = MaterialTheme.typography.bodySmall)
        Text("RAM livre ${s.availMb} / ${s.totalMb} MB", color = TextDim, style = MaterialTheme.typography.bodySmall)
        if (!s.paired) PairCard(vm)
        LogBlock(s.log)
    }
}

@Composable
fun PerformanceScreen(vm: OptimizerViewModel, onMenu: () -> Unit) {
    val s = vm.state
    var tab by remember { mutableStateOf("CPU") }
    val ramPct = pct(s.totalMb - s.availMb, s.totalMb)
    val diskPct = pct(s.storageUsedMb, s.storageTotalMb)
    Page(onMenu, "Desempenho") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("CPU", "RAM", "Storage", "Bateria").forEach { name ->
                val on = tab == name
                Button(
                    onClick = { tab = name },
                    colors = ButtonDefaults.buttonColors(containerColor = if (on) Violet else Panel, contentColor = if (on) Color.White else TextDim),
                ) { Text(name) }
            }
        }
        when (tab) {
            "RAM" -> Metric("RAM em uso", "$ramPct% · ${s.totalMb - s.availMb} / ${s.totalMb} MB", ramPct / 100f, Modifier.fillMaxWidth())
            "Storage" -> Metric("Disco", "$diskPct% · ${s.storageUsedMb} / ${s.storageTotalMb} MB", diskPct / 100f, Modifier.fillMaxWidth())
            "Bateria" -> Metric("Bateria", s.batteryLine.ifBlank { num(s.battery) }, s.battery.coerceAtLeast(0) / 100f, Modifier.fillMaxWidth())
            else -> Metric("CPU", cpuLabel(s), s.cpu.coerceAtLeast(0) / 100f, Modifier.fillMaxWidth())
        }
        if (tab == "CPU") Spark(s.cpuHist)
        Glass {
            Text("Taxa atual ${if (s.hz > 0f) "%.0f Hz".format(s.hz) else "indisponível"}", color = TextMain)
            Text("O teto pedido é o máximo do painel. O Android corta no limite real.", color = TextDim, style = MaterialTheme.typography.bodySmall)
            if (s.thermalLine.isNotBlank()) Text(s.thermalLine, color = TextDim, style = MaterialTheme.typography.bodySmall)
        }
        ToggleRow("Modo FPS", "Hz alto, animações em zero e toque curto", s.fps) { vm.toggleFps(it) }
        TouchCard(s.busy) { vm.touch(it) }
        Text("Escala de animação", color = TextDim, style = MaterialTheme.typography.bodySmall)
        Flow(s.busy) { scale -> OutlinedButton(onClick = { vm.anim(scale) }, enabled = !s.busy) { Text(scale) } }
        BrightnessSlider(s.brightness, !s.busy) { vm.brightness(it) }
        Text("Governor", color = TextDim, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = vm::readGovernor, enabled = !s.busy) { Text("Ler") }
            listOf("performance", "schedutil").forEach { gov ->
                OutlinedButton(onClick = { vm.governor(gov) }, enabled = !s.busy) { Text(gov) }
            }
        }
        LogBlock(s.log)
    }
}

@Composable
fun MemoryScreen(vm: OptimizerViewModel, onMenu: () -> Unit) {
    val s = vm.state
    Page(onMenu, "Memória") {
        Metric("Livre", "${s.availMb} MB", if (s.totalMb == 0L) 0f else s.availMb.toFloat() / s.totalMb, Modifier.fillMaxWidth())
        Text("Total ${s.totalMb} MB", color = TextDim)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = vm::ram, enabled = !s.busy) { Text("Liberar RAM") }
            OutlinedButton(onClick = vm::caches, enabled = !s.busy) { Text("Aparar caches") }
        }
        Text("Não apaga dados de apps. Caches usa pm trim-caches.", color = TextDim, style = MaterialTheme.typography.bodySmall)
        LogBlock(s.log)
    }
}

@Composable
fun OptimizeScreen(vm: OptimizerViewModel, onMenu: () -> Unit) {
    val s = vm.state
    val haptic = LocalHapticFeedback.current
    Page(onMenu, "Otimização") {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Button(
                onClick = {
                    if (s.motion) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    vm.prepare()
                },
                enabled = !s.busy,
                modifier = Modifier.size(188.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                contentPadding = PaddingValues(0.dp),
            ) {
                Box(
                    Modifier.fillMaxSize().background(Brush.sweepGradient(listOf(VioletDeep, Violet, Cyan, VioletDeep)), CircleShape).padding(8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.fillMaxSize().background(Ink, CircleShape).border(2.dp, Violet.copy(0.7f), CircleShape), contentAlignment = Alignment.Center) {
                        Text(if (s.busy) "…" else "OTIMIZAR\nAGORA", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Text("Deixe o aparelho mais direto na sessão. Cada item abaixo é uma ação real.", color = TextDim, style = MaterialTheme.typography.bodySmall)
        Glass {
            Check("Limpeza de cache", s.includeCache)
            Check("Liberação de memória", s.includeKill)
            Check("Hz máximo", s.includeHz)
            Check("Toque rápido", s.includeTouch)
        }
        Text("O que entra no botão", style = MaterialTheme.typography.titleMedium)
        ToggleRow("Hz máximo", "Pede o teto do painel", s.includeHz) { vm.setInclude("hz", it) }
        ToggleRow("Toque rápido", "Hz máximo, atraso curto e ganho do controlador", s.includeTouch) { vm.setInclude("touch", it) }
        ToggleRow("Animações", "Escala zero", s.includeAnim) { vm.setInclude("anim", it) }
        ToggleRow("Não perturbe", "zen_mode", s.includeDnd) { vm.setInclude("dnd", it) }
        ToggleRow("Encerrar em segundo plano", "am kill-all", s.includeKill) { vm.setInclude("kill", it) }
        ToggleRow("Caches", "pm trim-caches", s.includeCache) { vm.setInclude("cache", it) }
        ToggleRow("Travar brilho", "Usa o valor do slider", s.lockBrightness) { vm.setInclude("bri", it) }
        Glass {
            Text("Memória disponível", color = TextDim, style = MaterialTheme.typography.bodySmall)
            Text("${s.availMb} MB / ${s.totalMb} MB", color = TextMain, fontWeight = FontWeight.SemiBold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = vm::prepare, enabled = !s.busy) { Text("Equilibrado") }
            Button(onClick = vm::compete, enabled = !s.busy) { Text("Competitivo") }
            OutlinedButton(onClick = vm::restore, enabled = !s.busy) { Text("Restaurar") }
        }
        LogBlock(s.log)
    }
}

@Composable
fun ToolsScreen(vm: OptimizerViewModel, onMenu: () -> Unit) {
    val s = vm.state
    var command by remember { mutableStateOf("") }
    var firewallPkg by remember { mutableStateOf("") }
    var confirmHide by remember { mutableStateOf(false) }
    Page(onMenu, "Ferramentas") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ToolCard("Limpeza", "pm trim-caches", Modifier.weight(1f)) { vm.caches() }
            ToolCard("Diagnóstico", "Hz, animações, uid", Modifier.weight(1f)) { vm.diag() }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ToolCard("Modo gamer", "Perfil competitivo", Modifier.weight(1f)) { vm.compete() }
            ToolCard("Dark global", "Modo noturno do sistema", Modifier.weight(1f)) { vm.night(true) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { vm.night(false) }, enabled = !s.busy) { Text("Dark automático") }
            OutlinedButton(onClick = { vm.dnd(true) }, enabled = !s.busy) { Text("DND") }
            OutlinedButton(onClick = { vm.dnd(false) }, enabled = !s.busy) { Text("DND off") }
        }
        ToolCard("Ocultar depuração", "Desliga a depuração sem fio e derruba o pareamento", Modifier.fillMaxWidth()) { confirmHide = true }
        if (confirmHide) {
            AlertDialog(
                onDismissRequest = { confirmHide = false },
                title = { Text("Ocultar depuração?") },
                text = { Text("A conexão local cai. Religue a depuração sem fio e pareie de novo.") },
                confirmButton = { TextButton(onClick = { confirmHide = false; vm.hideDev(true) }) { Text("Ocultar") } },
                dismissButton = { TextButton(onClick = { confirmHide = false }) { Text("Cancelar") } },
            )
        }
        OutlinedButton(onClick = { vm.hideDev(false) }, enabled = !s.busy) { Text("Religar depuração") }
        OutlinedTextField(value = firewallPkg, onValueChange = { firewallPkg = it }, label = { Text("Pacote") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { vm.firewall(firewallPkg.trim(), true) }, enabled = !s.busy) { Text("Negar rede") }
            OutlinedButton(onClick = { vm.firewall(firewallPkg.trim(), false) }, enabled = !s.busy) { Text("Liberar rede") }
        }
        OutlinedTextField(value = command, onValueChange = { command = it }, label = { Text("Comando, uma linha") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Button(onClick = { vm.userCommand(command) }, enabled = !s.busy) { Text("Executar") }
        LogBlock(s.log)
    }
}

@Composable
fun SystemScreen(vm: OptimizerViewModel, onMenu: () -> Unit) {
    val s = vm.state
    var perm by remember { mutableStateOf("android.permission.POST_NOTIFICATIONS") }
    Column(Modifier.fillMaxSize().background(Ink).statusBarsPadding()) {
        TopBar(onMenu, "Sistema")
        Column(Modifier.padding(horizontal = 16.dp)) {
            Glass {
                Text("Informações do dispositivo", color = TextMain, fontWeight = FontWeight.Medium)
                Info("Modelo", s.model.ifBlank { "lendo" })
                Info("Android", s.androidVersion.ifBlank { "…" })
                Info("Build", s.buildId.ifBlank { "indisponível" })
                Info("Rede", s.networkLine.ifBlank { "lendo" })
                if (s.thermalLine.isNotBlank()) Info("Térmico", s.thermalLine)
                if (s.batteryLine.isNotBlank()) Info("Bateria", s.batteryLine)
            }
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = s.query, onValueChange = vm::setQuery, label = { Text("Buscar") }, modifier = Modifier.weight(1f), singleLine = true)
            Button(onClick = vm::loadApps, enabled = !s.busy) { Text("Lista") }
        }
        Text("${s.apps.size} apps", color = TextDim, modifier = Modifier.padding(horizontal = 16.dp))
        LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(s.apps, key = { it.packageName }) { app ->
                Glass {
                    Text(app.label, color = TextMain)
                    Text(app.packageName, color = TextDim, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { vm.setGame(app.packageName, !app.isGame) }) { Text(if (app.isGame) "Jogo" else "Marcar jogo") }
                        TextButton(onClick = { vm.battery(app.packageName, !app.batteryRestricted) }) { Text(if (app.batteryRestricted) "Bateria restrita" else "Restringir") }
                        TextButton(onClick = { vm.autostart(app.packageName, !app.autostartBlocked) }) { Text(if (app.autostartBlocked) "Auto off" else "Bloquear auto") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { vm.select(app.packageName) }) { Text("Selecionar") }
                        TextButton(onClick = { vm.stopApp(app.packageName) }) { Text("Force-stop") }
                    }
                }
            }
        }
        val selected = s.selected
        if (selected != null) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Selecionado $selected", color = TextDim, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { vm.firewall(selected, true) }, enabled = !s.busy) { Text("Bloquear rede") }
                    OutlinedButton(onClick = { vm.firewall(selected, false) }, enabled = !s.busy) { Text("Liberar") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("android.permission.POST_NOTIFICATIONS" to "Notif", "android.permission.SYSTEM_ALERT_WINDOW" to "Overlay").forEach { (name, short) ->
                        TextButton(onClick = { perm = name }) { Text(if (perm == name) "[$short]" else short) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { vm.perm(selected, perm, true) }, enabled = !s.busy) { Text("Conceder") }
                    OutlinedButton(onClick = { vm.perm(selected, perm, false) }, enabled = !s.busy) { Text("Revogar") }
                    OutlinedButton(onClick = { vm.frames(selected) }, enabled = !s.busy) { Text("FPS") }
                    OutlinedButton(onClick = { vm.appStats(selected) }, enabled = !s.busy) { Text("Recursos") }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(vm: OptimizerViewModel, onMenu: () -> Unit) {
    val s = vm.state
    val context = LocalContext.current
    var json by remember { mutableStateOf("") }
    Page(onMenu, "Configurações") {
        Text("Aparência", style = MaterialTheme.typography.titleMedium)
        Glass {
            Info("Tema", "Cyber Dark")
            Text("Preto, grafite e roxo neon. Sem troca de tema claro.", color = TextDim, style = MaterialTheme.typography.bodySmall)
        }
        ToggleRow("Animações da interface", "Desliga o feedback tátil do botão principal", s.motion, vm::setMotion)
        Text("Acesso", style = MaterialTheme.typography.titleMedium)
        Text(accessLine(s), color = if (s.paired) Ok else TextDim)
        PairCard(vm)
        Text(if (s.usageAccess) "Uso de apps: concedido" else "Uso de apps: faltando", color = TextDim)
        Text(if (s.overlayPerm) "Sobreposição: concedida" else "Sobreposição: faltando", color = TextDim)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = vm::openUsage) { Text("Uso") }
            OutlinedButton(onClick = vm::openOverlayPerm) { Text("Sobrepor") }
            OutlinedButton(onClick = vm::openBattery) { Text("Bateria") }
        }
        Text("Preferências", style = MaterialTheme.typography.titleMedium)
        ToggleRow("Início automático", "Watchdog após reiniciar", s.startOnBoot, vm::setBoot)
        ToggleRow("Modo gamer", "Perfil ao abrir jogo marcado", s.autoGame, vm::setAutoGame)
        ToggleRow("Restaurar ao sair do jogo", "Só se o perfil ligou o FPS", s.restoreOnExit, vm::setRestore)
        ToggleRow("HUD", "Hz, RAM e app da frente", s.overlay, vm::setOverlay)
        OutlinedTextField(value = json, onValueChange = { json = it }, label = { Text("JSON") }, modifier = Modifier.fillMaxWidth().height(120.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                json = vm.exportJson()
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("aethertune", json))
            }) { Text("Exportar") }
            OutlinedButton(onClick = { vm.importJson(json) }) { Text("Importar") }
        }
        LogBlock(s.log)
    }
}

@Composable
fun AboutScreen(onMenu: () -> Unit) {
    Page(onMenu, "Sobre") {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Mark(72.dp) }
        Text("AetherTune", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.align(Alignment.CenterHorizontally))
        Text("Otimize. Aproveite. Evolua.", color = Cyan, modifier = Modifier.align(Alignment.CenterHorizontally))
        Text("Ferramenta para maximizar Hz, toque, memória e controle por app neste aparelho. Pareia com a depuração sem fio. Não usa outro aplicativo.", color = TextDim)
        Glass {
            Info("Versão", "1.3.0")
            Info("Pacote", "com.aethertune.optimizer")
            Info("Tema", "Cyber Dark")
        }
    }
}

@Composable
private fun Page(onMenu: () -> Unit, title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0A0614), Ink))).statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (title != "Painel") TopBar(onMenu, title) else TopBar(onMenu, "")
        content()
    }
}

@Composable
private fun TopBar(onMenu: () -> Unit, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onMenu) { Text("MENU", color = Violet) }
        if (title.isNotBlank()) Text(title, style = MaterialTheme.typography.titleLarge, color = TextMain)
    }
}

@Composable
private fun Glass(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Panel.copy(0.92f)).border(1.dp, Brush.linearGradient(listOf(Violet.copy(0.55f), Cyan.copy(0.25f))), RoundedCornerShape(18.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

@Composable
private fun Metric(label: String, value: String, fraction: Float, modifier: Modifier = Modifier) {
    val shown by animateFloatAsState(targetValue = fraction.coerceIn(0f, 1f), label = label)
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Panel).border(1.dp, Violet.copy(0.28f), RoundedCornerShape(16.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = TextDim, style = MaterialTheme.typography.labelSmall)
        Text(value, color = TextMain, fontWeight = FontWeight.SemiBold)
        LinearProgressIndicator(progress = { shown }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(8.dp)), color = if (fraction > 0.85f) Alert else Violet, trackColor = Color.White.copy(0.08f))
    }
}

@Composable
private fun ToolCard(title: String, body: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = modifier.height(96.dp), shape = RoundedCornerShape(18.dp), colors = ButtonDefaults.buttonColors(containerColor = Panel), contentPadding = PaddingValues(12.dp)) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = TextMain, fontWeight = FontWeight.Medium)
            Text(body, color = TextDim, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextMain)
            Text(subtitle, color = TextDim, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun Check(label: String, on: Boolean) {
    Text(if (on) "✓  $label" else "○  $label", color = if (on) Ok else TextDim)
}

@Composable
private fun Info(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = TextDim)
        Text(value, color = TextMain)
    }
}

@Composable
private fun LogBlock(text: String) {
    Text(text, color = TextDim, style = MaterialTheme.typography.bodySmall)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Flow(busy: Boolean, item: @Composable (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("0", "0.5", "1").forEach { item(it) } }
}

@Composable
private fun BrightnessSlider(value: Int, enabled: Boolean, onSet: (Int) -> Unit) {
    var local by remember(value) { mutableIntStateOf(value) }
    Text("Brilho $local", color = TextDim)
    androidx.compose.material3.Slider(value = local.toFloat(), onValueChange = { local = it.toInt() }, onValueChangeFinished = { onSet(local) }, valueRange = 1f..255f, enabled = enabled)
}

@Composable
private fun Ring(percent: Int, caption: String) {
    Box(Modifier.size(210.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 16.dp.toPx()
            val inset = stroke / 2
            val arc = Size(size.width - stroke, size.height - stroke)
            drawArc(Color.White.copy(0.08f), 0f, 360f, false, topLeft = Offset(inset, inset), size = arc, style = Stroke(stroke, cap = StrokeCap.Round))
            val sweep = if (percent < 0) 0f else percent.coerceIn(0, 100) / 100f * 360f
            drawArc(Brush.sweepGradient(listOf(Violet, Cyan, VioletDeep, Violet)), -90f, sweep, false, topLeft = Offset(inset, inset), size = arc, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (percent < 0) "…" else "$percent%", color = TextMain, fontWeight = FontWeight.Bold, fontSize = 42.sp)
            Text(caption, color = TextDim, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Mark(box: androidx.compose.ui.unit.Dp = 36.dp) {
    Canvas(Modifier.size(box)) {
        val w = size.width
        val h = size.height
        drawLine(Brush.linearGradient(listOf(Violet, Cyan)), Offset(w * 0.18f, h * 0.82f), Offset(w * 0.5f, h * 0.16f), 7f, StrokeCap.Round)
        drawLine(Brush.linearGradient(listOf(Cyan, Violet)), Offset(w * 0.5f, h * 0.16f), Offset(w * 0.82f, h * 0.82f), 7f, StrokeCap.Round)
        drawLine(Violet, Offset(w * 0.32f, h * 0.58f), Offset(w * 0.68f, h * 0.58f), 6f, StrokeCap.Round)
    }
}

@Composable
private fun TouchCard(busy: Boolean, onPick: (String) -> Unit) {
    Glass {
        Text("Sensibilidade de toque", color = TextMain, fontWeight = FontWeight.Medium)
        Text("A velocidade do cursor não altera o dedo. Rápido pede o Hz máximo, corta a espera do toque longo e liga o ganho capacitivo. Máximo também zera animações e, se o kernel deixar escrever, sobe a taxa de leitura.", color = TextDim, style = MaterialTheme.typography.bodySmall)
        Button(onClick = { onPick("fast") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Rápido") }
        Button(onClick = { onPick("max") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Máximo") }
        OutlinedButton(onClick = { onPick("off") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Normal") }
    }
}

@Composable
private fun PairCard(vm: OptimizerViewModel) {
    val s = vm.state
    var pairPort by remember(s.pairPort) { mutableStateOf(if (s.pairPort > 0) s.pairPort.toString() else "") }
    var connectPort by remember(s.connectPort) { mutableStateOf(if (s.connectPort > 0) s.connectPort.toString() else "") }
    var host by remember(s.pairedHost) { mutableStateOf(s.pairedHost.ifBlank { "127.0.0.1" }) }
    var code by remember { mutableStateOf("") }
    Glass {
        Text("Parear este aparelho", color = TextMain, fontWeight = FontWeight.Medium)
        Text("1. Opções do desenvolvedor → Depuração sem fio.", color = TextDim, style = MaterialTheme.typography.bodySmall)
        Text("2. Porta e IP do topo = conexão. O código de 6 dígitos usa outra porta.", color = TextDim, style = MaterialTheme.typography.bodySmall)
        Text("3. Se 127.0.0.1 falhar, o app tenta o IPv4 da rede.", color = TextDim, style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = vm::openDeveloper, enabled = !s.busy) { Text("Abrir opções do desenvolvedor") }
        OutlinedTextField(value = host, onValueChange = { host = it.take(40) }, label = { Text("IP") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = pairPort, onValueChange = { pairPort = it.filter(Char::isDigit).take(5) }, label = { Text("Porta do código") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = code, onValueChange = { code = it.filter(Char::isDigit).take(6) }, label = { Text("Código de 6 dígitos") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = connectPort, onValueChange = { connectPort = it.filter(Char::isDigit).take(5) }, label = { Text("Porta de conexão") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Button(onClick = { vm.pair(pairPort, code, connectPort, host) }, enabled = !s.busy, modifier = Modifier.fillMaxWidth()) { Text(if (s.busy) "Pareando" else "Parear") }
    }
}

@Composable
private fun Spark(values: List<Int>) {
    if (values.size < 2) return
    Canvas(Modifier.fillMaxWidth().height(56.dp)) {
        val max = (values.maxOrNull() ?: 1).coerceAtLeast(1).toFloat()
        val step = size.width / (values.size - 1).coerceAtLeast(1)
        for (i in 1 until values.size) {
            drawLine(Brush.linearGradient(listOf(Violet, Cyan)), Offset(step * (i - 1), size.height * (1f - values[i - 1] / max)), Offset(step * i, size.height * (1f - values[i] / max)), 4f, StrokeCap.Round)
        }
    }
}

private fun pct(part: Long, total: Long): Int = if (total <= 0L) 0 else ((part * 100L) / total).toInt().coerceIn(0, 100)
private fun num(value: Int): String = if (value < 0) "—" else "$value%"
private fun cpuLabel(s: UiState): String = if (s.cpu < 0) "lendo · ${cpuDetail(s)}" else "${s.cpu}% · ${cpuDetail(s)}"
private fun cpuDetail(s: UiState): String {
    val cores = if (s.cores > 0) "${s.cores} núcleos" else "núcleos …"
    val mhz = if (s.cpuMhz > 0) "${s.cpuMhz} MHz" else "MHz …"
    val temp = if (s.thermalCenti > 0) "${s.thermalCenti / 100}.${(s.thermalCenti % 100) / 10}°C" else "temp …"
    return "$cores · $mhz · $temp"
}
private fun accessLine(s: UiState): String = when {
    s.paired -> "Pareado neste aparelho"
    s.portSaved -> "Porta salva, conexão pendente"
    else -> "Sem pareamento"
}
