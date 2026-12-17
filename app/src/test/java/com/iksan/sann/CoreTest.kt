package com.iksan.sann

import com.iksan.sann.core.Command
import com.iksan.sann.core.CommandParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CoreTest {
    private fun p(s: String) = CommandParser.parse(s)

    @Test fun alarm() {
        assertEquals(Command.Alarm(5, 30), p("Hallo SANN, pasang alarm jam 5.30 pagi"))
        assertEquals(Command.Alarm(19, 0), p("setel alarm pukul 7 malam"))
        assertEquals(Command.Alarm(0, 0), p("set alarm 12 malam"))
        assertNull(p("pasang alarm jam 30"))
    }
    @Test fun timerDanLainnya() {
        assertEquals(Command.Timer(600), p("pasang timer 10 menit"))
        assertEquals(Command.OpenApp("whatsapp"), p("buka aplikasi WhatsApp"))
        assertEquals(Command.Settings, p("buka pengaturan"))
        assertEquals(Command.Dial("08123456789"), p("telepon 0812-3456-789"))
        assertEquals(Command.Remember("Ibu suka teh"), p("ingat bahwa Ibu suka teh"))
        assertEquals(Command.Flashlight(false), p("Halo San matikan senter"))
    }
    @Test fun obrolanDiteruskanKeAi() {
        assertNull(p("apa itu lubang hitam?"))
        assertNull(p("buka pikiran saya tentang masa depan"))
    }
}
