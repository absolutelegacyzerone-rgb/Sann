package com.iksan.sann.core

/** Perintah yang dijalankan langsung di HP, tanpa internet dan tanpa AI. */
sealed interface Command {
    data class Alarm(val hour: Int, val minute: Int) : Command
    data class Timer(val seconds: Int) : Command
    data class OpenApp(val name: String) : Command
    data class Dial(val number: String) : Command
    data class Maps(val query: String) : Command
    data class Remember(val fact: String) : Command
    data class Flashlight(val on: Boolean) : Command
    data object Battery : Command
    data object Clock : Command
    data object Settings : Command
}

object CommandParser {
    private val wake = Regex("^(hallo|halo|hai|hey)\\s+(sann|san|sam|sun)\\b[,.!]?\\s*", RegexOption.IGNORE_CASE)
    private val alarm = Regex("^(?:pasang|setel|set|buat)(?:kan)? alarm (?:jam |pukul )?(\\d{1,2})(?:[.:](\\d{2}))?(?:\\s+(pagi|siang|sore|malam))?$")
    private val timer = Regex("^(?:pasang|setel|set|buat|mulai)(?:kan)? timer (\\d{1,4}) (detik|menit|jam)$")
    private val dial = Regex("^(?:telepon|telpon|hubungi) (\\+?[0-9][0-9 \\-]{2,})$")

    fun strip(input: String): String = input.trim().replace(wake, "").trim()

    fun parse(input: String): Command? {
        val raw = strip(input).trimEnd('.', '!', '?').trim()
        val t = raw.lowercase()

        alarm.matchEntire(t)?.let { m ->
            var h = m.groupValues[1].toInt()
            val min = m.groupValues[2].ifEmpty { "0" }.toInt()
            when (m.groupValues[3]) {
                "pagi" -> if (h == 12) h = 0
                "siang" -> if (h in 1..6) h += 12
                "sore" -> if (h < 12) h += 12
                "malam" -> if (h == 12) h = 0 else if (h in 5..11) h += 12
            }
            return if (h in 0..23 && min in 0..59) Command.Alarm(h, min) else null
        }
        timer.matchEntire(t)?.let { m ->
            val unit = when (m.groupValues[2]) { "jam" -> 3600; "menit" -> 60; else -> 1 }
            val s = m.groupValues[1].toInt() * unit
            return if (s in 1..86400) Command.Timer(s) else null
        }
        dial.matchEntire(t)?.let { return Command.Dial(it.groupValues[1].filter { c -> c.isDigit() || c == '+' }) }

        if (t.startsWith("buka ")) {
            val name = t.removePrefix("buka ").removePrefix("aplikasi ").trim()
            if (name == "pengaturan" || name == "setelan") return Command.Settings
            // Kalimat panjang ("buka pikiran saya tentang ...") diserahkan ke AI.
            return if (name.isNotEmpty() && name.split(" ").size <= 3) Command.OpenApp(name) else null
        }
        for (p in listOf("cari lokasi ", "navigasi ke ", "arahkan ke ")) {
            if (t.startsWith(p)) return Command.Maps(raw.substring(p.length).trim())
        }
        for (p in listOf("ingat bahwa ", "tolong ingat bahwa ", "tolong ingat ", "ingat ya ")) {
            if (t.startsWith(p)) return Command.Remember(raw.substring(p.length).trim())
        }
        return when (t) {
            "nyalakan senter", "hidupkan senter" -> Command.Flashlight(true)
            "matikan senter" -> Command.Flashlight(false)
            "baterai", "cek baterai", "berapa baterai", "berapa persen baterai" -> Command.Battery
            "jam berapa", "jam berapa sekarang", "tanggal berapa", "hari apa sekarang" -> Command.Clock
            else -> null
        }
    }
}
