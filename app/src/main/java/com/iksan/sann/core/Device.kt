package com.iksan.sann.core

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.Settings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Menjalankan perintah nyata. Teks balasan hanya menyatakan apa yang benar-benar dilakukan. */
class Device(private val context: Context) {
    fun battery(): Int = context.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)

    fun online(): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        return cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
    }

    fun run(cmd: Command): String = try {
        when (cmd) {
            is Command.Alarm -> {
                start(Intent(AlarmClock.ACTION_SET_ALARM)
                    .putExtra(AlarmClock.EXTRA_HOUR, cmd.hour)
                    .putExtra(AlarmClock.EXTRA_MINUTES, cmd.minute))
                "Permintaan alarm %02d:%02d sudah dikirim ke aplikasi Jam. Cek di sana untuk memastikan.".format(cmd.hour, cmd.minute)
            }
            is Command.Timer -> {
                start(Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, cmd.seconds))
                "Permintaan timer ${cmd.seconds} detik sudah dikirim ke aplikasi Jam."
            }
            is Command.OpenApp -> openApp(cmd.name)
            is Command.Dial -> {
                start(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", cmd.number, null)))
                "Nomor ${cmd.number} sudah diisi di Telepon. Tekan panggil kalau benar."
            }
            is Command.Maps -> {
                start(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(cmd.query))))
                "Membuka peta untuk: ${cmd.query}"
            }
            is Command.Flashlight -> flashlight(cmd.on)
            Command.Battery -> "Baterai ${battery()}%."
            Command.Clock -> SimpleDateFormat("EEEE, d MMMM yyyy, HH:mm", Locale("id", "ID")).format(Date())
            Command.Settings -> { start(Intent(Settings.ACTION_SETTINGS)); "Membuka Pengaturan." }
            is Command.Remember -> "Perintah ingatan ditangani terpisah."
        }
    } catch (e: Exception) {
        "Gagal: ${e.message ?: "tidak ada aplikasi yang bisa menjalankan perintah ini"}"
    }

    private fun start(i: Intent) = context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    private fun openApp(name: String): String {
        val pm = context.packageManager
        val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.loadLabel(pm).toString() to it.activityInfo.packageName }
        val hit = apps.firstOrNull { it.first.equals(name, true) } ?: apps.firstOrNull { it.first.contains(name, true) }
            ?: return "Aplikasi \"$name\" tidak ditemukan."
        start(pm.getLaunchIntentForPackage(hit.second) ?: return "${hit.first} tidak bisa dibuka.")
        return "Membuka ${hit.first}."
    }

    private fun flashlight(on: Boolean): String {
        val cm = context.getSystemService(CameraManager::class.java)
        val id = cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
            ?: return "HP ini tidak punya lampu senter."
        cm.setTorchMode(id, on)
        return if (on) "Senter menyala." else "Senter mati."
    }
}
