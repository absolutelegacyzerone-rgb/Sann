package com.iksan.sann.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.iksan.sann.SannViewModel
import com.iksan.sann.core.Provider

private val tabs = listOf("Dashboard", "Chat", "Memori", "Setelan")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SannApp(vm: SannViewModel, onMic: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(vm.listening) { if (vm.listening) tab = 1 }
    Scaffold(bottomBar = {
        NavigationBar {
            tabs.forEachIndexed { i, name ->
                NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Text(name.take(1)) }, label = { Text(name) })
            }
        }
    }) { pad ->
        Box(Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad).imePadding().padding(horizontal = 16.dp)) {
            when (tab) {
                0 -> Dashboard(vm) { cmd -> tab = 1; vm.send(cmd) }
                1 -> Chat(vm, onMic)
                2 -> MemoryScreen(vm)
                else -> SettingsScreen(vm)
            }
        }
    }
}

@Composable
private fun Dashboard(vm: SannViewModel, run: (String) -> Unit) {
    val context = LocalContext.current
    val logs by vm.logs.collectAsState(emptyList())
    val online = remember { vm.device.online() }
    val battery = remember { vm.device.battery() }
    val mic = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("SANN AI", style = MaterialTheme.typography.headlineLarge); Text("YOUR PERSONAL INTELLIGENCE.") }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Jaringan: ${if (online) "Online" else "Offline"}")
                    Text("Baterai: $battery%")
                    Text("Izin mikrofon: ${if (mic) "diberikan" else "belum"} (hanya dipakai saat tombol Bicara)")
                    Text("Wake word \"Hallo SANN\": belum tersedia di versi ini")
                    Text("AI: ${vm.settings.provider.name} / ${vm.settings.model(vm.settings.provider)}")
                    Text(if (vm.settings.apiKey(vm.settings.provider).isBlank()) "API key: belum diisi" else "API key: tersimpan")
                }
            }
        }
        item {
            Text("Perintah cepat", style = MaterialTheme.typography.titleMedium)
            listOf("cek baterai", "jam berapa", "nyalakan senter", "matikan senter", "pasang timer 5 menit").forEach {
                OutlinedButton(onClick = { run(it) }, modifier = Modifier.fillMaxWidth()) { Text(it) }
            }
        }
        item { Text("Log aktivitas", style = MaterialTheme.typography.titleMedium) }
        if (logs.isEmpty()) item { Text("Belum ada perintah yang dijalankan.") }
        items(logs, key = { it.id }) { Text("• " + it.action) }
    }
}

@Composable
private fun Chat(vm: SannViewModel, onMic: () -> Unit) {
    val messages by vm.messages.collectAsState(emptyList())
    var input by rememberSaveable { mutableStateOf("") }
    val state = rememberLazyListState()
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) state.animateScrollToItem(messages.lastIndex) }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = state, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(messages, key = { it.id }) { m ->
                Box(Modifier.fillMaxWidth(), contentAlignment = if (m.fromUser) Alignment.CenterEnd else Alignment.CenterStart) {
                    Card(
                        Modifier.widthIn(max = 320.dp),
                        colors = CardDefaults.cardColors(containerColor = when {
                            m.isError -> MaterialTheme.colorScheme.errorContainer
                            m.fromUser -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        })
                    ) { SelectionContainer { Text(m.text, Modifier.padding(12.dp)) } }
                }
            }
        }
        if (vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (vm.listening) Text("🎙 Mendengarkan…", color = MaterialTheme.colorScheme.primary)
        if (vm.notice.isNotEmpty()) Text(vm.notice, color = MaterialTheme.colorScheme.error)
        OutlinedTextField(input, { input = it }, Modifier.fillMaxWidth(), placeholder = { Text("Tanya SANN…") }, maxLines = 4)
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onMic, enabled = !vm.busy && !vm.listening) { Text("Bicara") }
            OutlinedButton(onClick = { vm.stopSpeaking() }) { Text("Diam") }
            Spacer(Modifier.weight(1f))
            Button(onClick = { vm.send(input); input = "" }, enabled = !vm.busy && input.isNotBlank()) { Text("Kirim") }
        }
    }
}

@Composable
private fun MemoryScreen(vm: SannViewModel) {
    val memories by vm.memories.collectAsState(emptyList())
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Memori", style = MaterialTheme.typography.headlineSmall); Text("Ketik atau ucapkan: ingat bahwa ...") }
        items(memories, key = { it.id }) { m ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(m.fact, Modifier.weight(1f))
                TextButton(onClick = { vm.forget(m) }) { Text("Hapus") }
            }
        }
    }
}

@Composable
private fun SettingsScreen(vm: SannViewModel) {
    val s = vm.settings
    var provider by remember { mutableStateOf(s.provider) }
    var base by remember(provider) { mutableStateOf(s.baseUrl(provider)) }
    var model by remember(provider) { mutableStateOf(s.model(provider)) }
    var key by remember(provider) { mutableStateOf(s.apiKey(provider)) }
    var saved by remember(provider, base, model, key) { mutableStateOf(false) }
    var speak by remember { mutableStateOf(s.speakReplies) }
    var rate by remember { mutableFloatStateOf(s.speechRate) }
    var confirmClear by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Penyedia AI", style = MaterialTheme.typography.headlineSmall)
        Provider.entries.forEach { p ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = provider == p, onClick = { provider = p })
                Text(p.label)
            }
        }
        OutlinedTextField(base, { base = it }, Modifier.fillMaxWidth(), label = { Text("Alamat server") }, singleLine = true)
        OutlinedTextField(model, { model = it }, Modifier.fillMaxWidth(), label = { Text("Model") }, singleLine = true)
        OutlinedTextField(key, { key = it }, Modifier.fillMaxWidth(), label = { Text("API key") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
        Text("Di paket gratis, penyedia bisa memakai isi chat untuk melatih produknya. Jangan kirim data rahasia. Biaya paket berbayar ditagih penyedia ke akunmu.", style = MaterialTheme.typography.bodySmall)
        Button(onClick = { s.save(provider, base, model, key); saved = true }) { Text(if (saved) "Tersimpan" else "Simpan") }

        HorizontalDivider()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Bacakan jawaban", Modifier.weight(1f))
            Switch(speak, { speak = it; s.speakReplies = it; if (!it) vm.stopSpeaking() })
        }
        Text("Kecepatan suara: %.1fx".format(rate))
        Slider(rate, { rate = it }, valueRange = 0.5f..2f, onValueChangeFinished = { s.speechRate = rate })
        OutlinedButton(onClick = { if (confirmClear) { vm.clearChat(); confirmClear = false } else confirmClear = true }) {
            Text(if (confirmClear) "Tekan lagi untuk menghapus semua chat" else "Hapus riwayat chat")
        }
        Text("SANN AI 0.1.0 — © 2026 Iksan Maulana", style = MaterialTheme.typography.bodySmall)
    }
}
