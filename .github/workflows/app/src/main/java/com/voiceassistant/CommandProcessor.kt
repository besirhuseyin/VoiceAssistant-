package com.voiceassistant

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityNodeInfo
import java.text.Normalizer

object CommandProcessor {

    fun execute(service: VoiceAssistantAccessibilityService, command: String): String {
        val cleaned = normalize(command).lowercase().trim()

        return when {
            // Navigation
            cleaned.contains("ana ekran") || cleaned.contains("home") || cleaned.contains("anasa") ->
                performGlobal(service, AccessibilityService.GLOBAL_ACTION_HOME, "Ana ekrana gidiliyor")

            cleaned.contains("geri") && !cleaned.contains("bildirim") ->
                performGlobal(service, AccessibilityService.GLOBAL_ACTION_BACK, "Geri gidiliyor")

            cleaned.contains("son uygulama") || cleaned.contains("recents") ->
                performGlobal(service, AccessibilityService.GLOBAL_ACTION_RECENTS, "Son uygulamalar açılıyor")

            cleaned.contains("bildirim") ->
                performGlobal(service, AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS, "Bildirimler açılıyor")

            cleaned.contains("quick") || cleaned.contains("ayar") && cleaned.contains("panel") ->
                performGlobal(service, AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS, "Hızlı ayarlar açılıyor")

            // Volume
            cleaned.contains("ses") && (cleaned.contains("art") || cleaned.contains("yuk") || cleaned.contains("fazla")) ->
                PhoneController.adjustVolume(service, true)

            cleaned.contains("ses") && (cleaned.contains("azalt") || cleaned.contains("kis") || cleaned.contains("dus")) ->
                PhoneController.adjustVolume(service, false)

            cleaned.contains("ses") && (cleaned.contains("kapa") || cleaned.contains("sessiz")) ->
                PhoneController.setVolume(service, 0)

            cleaned.contains("ses") && cleaned.contains("max") || cleaned.contains("sonuna") ->
                PhoneController.setVolume(service, 15)

            // WiFi
            (cleaned.contains("wifi") || cleaned.contains("wi-fi") || cleaned.contains("internet")) &&
                    (cleaned.contains("ac") || cleaned.contains("aktif")) ->
                PhoneController.setWifi(service, true)

            (cleaned.contains("wifi") || cleaned.contains("wi-fi") || cleaned.contains("internet")) &&
                    (cleaned.contains("kapat") || cleaned.contains("pasif")) ->
                PhoneController.setWifi(service, false)

            // Bluetooth
            (cleaned.contains("bluetooth") || cleaned.contains("mavi") || cleaned.contains("kulak")) &&
                    (cleaned.contains("ac") || cleaned.contains("aktif")) ->
                PhoneController.setBluetooth(service, true)

            (cleaned.contains("bluetooth") || cleaned.contains("mavi") || cleaned.contains("kulak")) &&
                    (cleaned.contains("kapat") || cleaned.contains("pasif")) ->
                PhoneController.setBluetooth(service, false)

            // Flashlight
            (cleaned.contains("fener") || cleaned.contains("flash") || cleaned.contains("isik")) &&
                    (cleaned.contains("ac") || cleaned.contains("yak")) ->
                PhoneController.toggleFlashlight(service, true)

            (cleaned.contains("fener") || cleaned.contains("flash") || cleaned.contains("isik")) &&
                    (cleaned.contains("kapat") || cleaned.contains("son")) ->
                PhoneController.toggleFlashlight(service, false)

            // Phone call
            cleaned.contains("ara") -> {
                val query = extractAfter(cleaned, "ara")
                PhoneController.makeCall(service, query)
            }

            // SMS
            cleaned.contains("mesaj") || cleaned.contains("sms") -> {
                val parts = cleaned.split("mesaj gonder|sms gonder|mesaj at|sms at".toRegex())
                if (parts.size > 1 && parts[1].contains("ye") || parts[1].contains("a ")) {
                    val rest = parts[1].trim()
                    val contactEnd = rest.indexOf("ye ").let {
                        if (it == -1) rest.indexOf("a ") else it
                    }
                    if (contactEnd != -1) {
                        val contact = rest.substring(0, contactEnd).trim()
                        val message = rest.substring(contactEnd + 3).trim()
                        PhoneController.sendSms(service, contact, message)
                    } else {
                        "Mesaj için kime göndereceğimi anlamadım"
                    }
                } else {
                    "Nasıl bir mesaj göndermemi istersin? Örnek: mesaj gönder anneme geliyorum"
                }
            }

            // Open app
            cleaned.contains("ac") && !cleaned.contains("kapat") -> {
                val query = extractAfter(cleaned, "ac")
                PhoneController.openApp(service, query)
            }

            // Screenshot
            cleaned.contains("ekran goruntusu") || cleaned.contains("screenshot") || cleaned.contains("ekran fot") ->
                performGlobal(service, AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT, "Ekran görüntüsü alınıyor")

            // Lock
            cleaned.contains("kilitle") || cleaned.contains("kilit") ->
                performGlobal(service, AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN, "Ekran kilitleniyor")

            // Scroll
            cleaned.contains("asag") && cleaned.contains("kaydir") ->
                PhoneController.scroll(service, AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)

            cleaned.contains("yukari") && cleaned.contains("kaydir") ->
                PhoneController.scroll(service, AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)

            // Click on text
            cleaned.contains("tikla") || cleaned.contains("dokun") || cleaned.contains("bas") -> {
                val target = extractAfter(cleaned, "tikla|dokun|bas".toRegex())
                PhoneController.clickOnText(service, target)
            }

            // Greetings
            cleaned.contains("merhaba") || cleaned.contains("selam") ->
                "Merhaba! Nasıl yardımcı olabilirim?"

            cleaned.contains("naber") || cleaned.contains("nasilsin") ->
                "İyiyim, teşekkürler! Size nasıl yardımcı olabilirim?"

            cleaned.contains("tesekkur") || cleaned.contains("sağol") || cleaned.contains("sagol") ->
                "Rica ederim, her zaman buradayım."

            // Help
            cleaned.contains("yardim") || cleaned.contains("komut") || cleaned.contains("ne yapabilir") ->
                """Yapabileceklerim: arama yap, mesaj gönder, uygulama aç, wifi aç/kapat, 
bluetooth aç/kapat, fener aç/kapat, ses aç/kıs, ana ekran, geri git, 
bildirimleri göster, ekran görüntüsü al, ekranı kilitle, kaydır, 
ekrandaki bir yazıya tıkla. Örnek: 'WhatsApp'ı aç', 'annemi ara'"""

            else -> "Anlayamadım. Yardım için 'yardım' deyin."
        }
    }

    private fun performGlobal(service: VoiceAssistantAccessibilityService, action: Int, message: String): String {
        return if (service.performGlobalAction(action)) message else "İşlem başarısız"
    }

    private fun extractAfter(input: String, keyword: String): String {
        val idx = input.indexOf(keyword)
        return if (idx != -1) input.substring(idx + keyword.length).trim().replace("'", "").replace("\"", "") else input
    }

    private fun extractAfter(input: String, regex: Regex): String {
        val match = regex.find(input)
        return if (match != null) input.substring(match.range.last + 1).trim().replace("'", "").replace("\"", "") else input
    }

    private fun normalize(text: String): String {
        return Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }
}
