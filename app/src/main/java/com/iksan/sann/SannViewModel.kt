package com.iksan.sann

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.iksan.sann.core.*
import com.iksan.sann.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SannViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = SannDb.get(app).dao()
    val settings = Settings(app)
    val device = Device(app)
    private val voice = Voice(app)

    val messages = dao.messages()
    val memories = dao.memories()
    val logs = dao.logs()

    var busy by mutableStateOf(false)
        private set
    var listening by mutableStateOf(false)
        private set
    var notice by mutableStateOf("")

    fun send(input: String) {
        val text = input.trim()
        if (text.isEmpty() || busy) return
        busy = true
        viewModelScope.launch {
            try {
                dao.add(Message(fromUser = true, text = text))
                val cmd = CommandParser.parse(text)
                if (cmd != null) {
                    val result = if (cmd is Command.Remember) {
                        dao.add(Memory(fact = cmd.fact)); "Sudah disimpan di memori: ${cmd.fact}"
                    } else device.run(cmd)
                    dao.add(LogEntry(time = System.currentTimeMillis(), action = result))
                    reply(result)
                } else askAi()
            } catch (e: Exception) {
                dao.add(Message(fromUser = false, text = e.message ?: "Terjadi kesalahan.", isError = true))
            } finally {
                busy = false
            }
        }
    }

    private suspend fun askAi() {
        check(device.online()) { "Sedang offline. Yang bisa jalan: alarm, timer, buka aplikasi, senter, baterai, jam, dan ingat." }
        val facts = dao.allMemories().joinToString("\n") { "- ${it.fact}" }
        val system = "Kamu SANN, asisten pribadi. Jawab dalam bahasa pengguna, singkat dan jelas. " +
            "Jangan mengarang data. Kamu tidak bisa menjalankan aksi di HP dari jawabanmu, jadi jangan mengaku sudah melakukannya." +
            if (facts.isEmpty()) "" else "\nFakta yang diminta pengguna untuk diingat:\n$facts"
        val turns = dao.recent(20).reversed().dropWhile { !it.fromUser }.map { Turn(it.fromUser, it.text) }
        val cfg = settings.aiConfig()
        reply(withContext(Dispatchers.IO) { AiClient.chat(cfg, system, turns) })
    }

    private suspend fun reply(text: String) {
        dao.add(Message(fromUser = false, text = text))
        if (settings.speakReplies) voice.speak(text, settings.speechRate)
    }

    fun listen() {
        notice = ""
        voice.listen({ listening = it }, { send(it) }, { notice = it })
    }

    fun stopSpeaking() = voice.stopSpeaking()
    fun forget(m: Memory) = viewModelScope.launch { dao.delete(m) }
    fun clearChat() = viewModelScope.launch { dao.clearMessages() }

    override fun onCleared() = voice.release()
}
