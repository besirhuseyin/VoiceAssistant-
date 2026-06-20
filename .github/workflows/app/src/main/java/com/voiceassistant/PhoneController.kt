package com.voiceassistant

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityNodeInfo
import android.bluetooth.BluetoothAdapter
import android.telephony.SmsManager

object PhoneController {

    fun makeCall(service: AccessibilityService, query: String): String {
        val contact = query.trim().replace("'", "").replace("\"", "")
        if (contact.isBlank()) return "Kimi arayayım?"
        try {
            val intent = Intent(Intent.ACTION_CALL).apply {
                data = Uri.parse("tel:$contact")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            // If it looks like a phone number
            if (contact.any { it.isDigit() } && contact.length >= 7) {
                service.startActivity(intent)
                return "$contact aranıyor"
            }
            // Otherwise try to find contact
            service.startActivity(intent.apply { data = Uri.parse("tel:$contact") })
            return "$contact aranıyor"
        } catch (e: Exception) {
            return "Arama yapılamadı: ${e.message}"
        }
    }

    fun sendSms(service: AccessibilityService, contact: String, message: String): String {
        if (contact.isBlank() || message.isBlank()) return "Mesaj veya kişi eksik"
        try {
            val smsManager = SmsManager.getDefault()
            smsManager.sendTextMessage(contact, null, message, null, null)
            return "Mesaj $contact numarasına gönderildi"
        } catch (e: Exception) {
            return "SMS gönderilemedi: ${e.message}"
        }
    }

    fun openApp(service: AccessibilityService, query: String): String {
        val appName = query.trim().replace("'", "").replace("\"", "")
            .replace("yi ac", "").replace("yu ac", "")
            .replace("yı ac", "").replace("yu ac", "")
            .replace("nu ac", "").replace("ni ac", "")
            .trim()

        if (appName.isBlank()) return "Hangi uygulamayı açayım?"

        val packageManager = service.packageManager
        val apps = packageManager.getInstalledApplications(PackageManager.MATCH_ALL)

        // Try to find by app name
        for (app in apps) {
            val label = packageManager.getApplicationLabel(app)
            if (label != null && label.toString().lowercase().contains(appName.lowercase())) {
                try {
                    val intent = packageManager.getLaunchIntentForPackage(app.packageName)
                    if (intent != null) {
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        service.startActivity(intent)
                        return "$label açılıyor"
                    }
                } catch (e: Exception) {
                    continue
                }
            }
        }

        // Try common package names
        val commonApps = mapOf(
            "whatsapp" to "com.whatsapp",
            "youtube" to "com.google.android.youtube",
            "telefon" to "com.android.dialer",
            "arama" to "com.android.dialer",
            "rehber" to "com.android.contacts",
            "mesaj" to "com.android.mms",
            "mms" to "com.android.mms",
            "sms" to "com.android.mms",
            "ayar" to "com.android.settings",
            "galeri" to "com.android.gallery3d",
            "foto" to "com.google.android.apps.photos",
            "kamera" to "com.android.camera",
            "chrome" to "com.android.chrome",
            "gmail" to "com.google.android.gm",
            "harita" to "com.google.android.apps.maps",
            "muzik" to "com.android.music",
            "spotify" to "com.spotify.music",
            "instagram" to "com.instagram.android",
            "facebook" to "com.facebook.katana",
            "twitter" to "com.twitter.android",
            "x " to "com.twitter.android"
        )

        for ((key, pkg) in commonApps) {
            if (appName.contains(key)) {
                try {
                    val intent = packageManager.getLaunchIntentForPackage(pkg)
                    if (intent != null) {
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        service.startActivity(intent)
                        return "${key.replaceFirstChar { it.uppercase() }} açılıyor"
                    }
                } catch (e: Exception) {
                    continue
                }
            }
        }

        return "$appName bulunamadı"
    }

    fun adjustVolume(service: AccessibilityService, increase: Boolean): String {
        val audioManager = service.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val direction = if (increase) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
        audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
        return if (increase) "Ses açıldı" else "Ses kısıldı"
    }

    fun setVolume(service: AccessibilityService, level: Int): String {
        val audioManager = service.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, level, AudioManager.FLAG_SHOW_UI)
        return if (level == 0) "Ses kapatıldı" else "Ses seviyesi ayarlandı"
    }

    fun setWifi(service: AccessibilityService, enable: Boolean): String {
        val wifiManager = service.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        wifiManager.isWifiEnabled = enable
        return if (enable) "WiFi açıldı" else "WiFi kapatıldı"
    }

    fun setBluetooth(service: AccessibilityService, enable: Boolean): String {
        val bluetoothAdapter = BluetoothAdapter.getDefaultAdapter()
        if (bluetoothAdapter == null) return "Bluetooth desteklenmiyor"
        if (enable) bluetoothAdapter.enable() else bluetoothAdapter.disable()
        return if (enable) "Bluetooth açıldı" else "Bluetooth kapatıldı"
    }

    fun toggleFlashlight(service: AccessibilityService, enable: Boolean): String {
        try {
            val cameraManager = service.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList[0]
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                cameraManager.setTorchMode(cameraId, enable)
            }
            return if (enable) "Fener açıldı" else "Fener kapatıldı"
        } catch (e: CameraAccessException) {
            return "Fener kontrol edilemedi"
        }
    }

    fun scroll(service: AccessibilityService, action: Int): String {
        val root = service.rootInActiveWindow ?: return "Sayfa bulunamadı"
        // Find a scrollable node
        val scrollable = findScrollableNode(root)
        if (scrollable != null) {
            scrollable.performAction(action)
            return if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) "Aşağı kaydırıldı" else "Yukarı kaydırıldı"
        }
        return "Kaydırılacak alan bulunamadı"
    }

    fun clickOnText(service: AccessibilityService, text: String): String {
        if (text.isBlank()) return "Neye tıklayayım?"
        val root = service.rootInActiveWindow ?: return "Sayfa bulunamadı"
        val node = findNodeWithText(root, text.lowercase())
        if (node != null) {
            node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            return "$text tıklandı"
        }
        return "$text bulunamadı"
    }

    private fun findScrollableNode(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val result = findScrollableNode(child)
            if (result != null) return result
            child.recycle()
        }
        return null
    }

    private fun findNodeWithText(node: AccessibilityNodeInfo, text: String): AccessibilityNodeInfo? {
        if (node.text?.toString()?.lowercase()?.contains(text) == true) return node
        if (node.contentDescription?.toString()?.lowercase()?.contains(text) == true) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val result = findNodeWithText(child, text)
            if (result != null) return result
            child.recycle()
        }
        return null
    }
}
