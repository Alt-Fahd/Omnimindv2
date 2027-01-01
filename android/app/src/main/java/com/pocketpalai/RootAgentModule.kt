package com.pocketpalai

import android.content.Context
import android.hardware.camera2.CameraManager
import com.facebook.react.bridge.*
import java.io.DataOutputStream
import java.io.File

class RootAgentModule(reactContext: ReactApplicationContext) : ReactContextBaseJavaModule(reactContext) {

    override fun getName(): String = "RootAgent"

    private fun runSu(cmd: String): Boolean {
        return try {
            val p = Runtime.getRuntime().exec("su")
            val os = DataOutputStream(p.outputStream)
            os.writeBytes(cmd + "\n")
            os.writeBytes("exit\n")
            os.flush()
            p.waitFor() == 0
        } catch (e: Exception) {
            false
        }
    }

    @ReactMethod
    fun executeAction(action: String, param: String, promise: Promise) {
        Thread {
            try {
                when (action.uppercase()) {
                    "FLASHLIGHT_ON" -> {
                        val cm = reactApplicationContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                        val id = cm.cameraIdList[0]
                        cm.setTorchMode(id, true)
                        promise.resolve("Фонарик включен")
                    }
                    "FLASHLIGHT_OFF" -> {
                        val cm = reactApplicationContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                        val id = cm.cameraIdList[0]
                        cm.setTorchMode(id, false)
                        promise.resolve("Фонарик выключен")
                    }
                    "WIFI_ON" -> promise.resolve(if (runSu("svc wifi enable")) "Wi-Fi включен" else "Нет Root")
                    "WIFI_OFF" -> promise.resolve(if (runSu("svc wifi disable")) "Wi-Fi выключен" else "Нет Root")
                    "DATA_ON" -> promise.resolve(if (runSu("svc data enable")) "Мобильный интернет включен" else "Нет Root")
                    "DATA_OFF" -> promise.resolve(if (runSu("svc data disable")) "Мобильный интернет выключен" else "Нет Root")
                    "120HZ" -> promise.resolve(if (runSu("settings put system peak_refresh_rate 120.0 && settings put system min_refresh_rate 120.0")) "120 Гц активировано" else "Нет Root")
                    "60HZ" -> promise.resolve(if (runSu("settings put system peak_refresh_rate 60.0")) "60 Гц активировано" else "Нет Root")
                    "CLEAN_RAM" -> promise.resolve(if (runSu("sync && echo 3 > /proc/sys/vm/drop_caches")) "Оперативная память очищена" else "Нет Root")
                    "OPEN_APP" -> promise.resolve(if (runSu("monkey -p $param -c android.intent.category.LAUNCHER 1")) "Запускаю $param" else "Ошибка запуска")
                    "SCREENSHOT" -> {
                        val outPath = "/data/local/tmp/omni_screen.png"
                        val ok = runSu("screencap -p $outPath && chmod 666 $outPath")
                        promise.resolve(if (ok) outPath else "ERROR")
                    }
                    "TAP" -> {
                        val parts = param.split(",")
                        if (parts.size == 2) {
                            runSu("input tap ${parts[0].trim()} ${parts[1].trim()}")
                            promise.resolve("Клик выполнен")
                        } else promise.resolve("Неверные координаты")
                    }
                    "SWIPE" -> {
                        runSu("input swipe $param")
                        promise.resolve("Свайп выполнен")
                    }
                    "TYPE_TEXT" -> {
                        val safe = param.replace(" ", "%s")
                        runSu("input text \"$safe\"")
                        promise.resolve("Текст введён")
                    }
                    "UNLOCK_PIN" -> {
                        val ok = runSu("input keyevent 224 && sleep 0.4 && input swipe 540 1800 540 600 250 && sleep 0.4 && input text \"$param\" && input keyevent 66")
                        promise.resolve(if (ok) "Экран разблокирован" else "Ошибка разблокировки")
                    }
                    "WHITELIST_SELF" -> {
                        val pkg = reactApplicationContext.packageName
                        val ok = runSu("dumpsys deviceidle whitelist +$pkg && settings put global settings_enable_monitor_phantom_procs false")
                        promise.resolve(if (ok) "Защита от сна установлена" else "Нет Root")
                    }
                    else -> promise.resolve("Неизвестная команда: $action")
                }
            } catch (e: Exception) {
                promise.reject("ROOT_ERR", e.message)
            }
        }.start()
    }
}
