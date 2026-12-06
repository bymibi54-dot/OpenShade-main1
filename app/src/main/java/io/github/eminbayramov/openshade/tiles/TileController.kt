package io.github.eminbayramov.openshade.tiles

import android.app.NotificationManager
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.nfc.NfcAdapter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.eminbayramov.openshade.shell.ShizukuShell
import org.lsposed.hiddenapibypass.HiddenApiBypass

data class Tile(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val active: Boolean,
    val subtitle: String,
)

/**
 * Reads and toggles the state behind each quick settings tile.
 *
 * Modern Android does not let regular apps switch Wi-Fi, Bluetooth, mobile data or
 * airplane mode. With Shizuku running those tiles toggle directly through a privileged
 * shell; without it they open the matching system panel.
 */
class TileController(private val context: Context) {

    private val resolver = context.contentResolver
    private val wifi = context.applicationContext.getSystemService(WifiManager::class.java)
    private val camera = context.getSystemService(CameraManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val power = context.getSystemService(PowerManager::class.java)
    private val location = context.getSystemService(LocationManager::class.java)
    private val nfc: NfcAdapter? by lazy { runCatching { NfcAdapter.getDefaultAdapter(context) }.getOrNull() }

    private val flashCameraId: String? = camera.cameraIdList.firstOrNull { id ->
        camera.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
    }

    @Volatile
    private var torchOn = false

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == flashCameraId) torchOn = enabled
        }
    }

    init {
        camera.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper()))
    }

    fun release() {
        camera.unregisterTorchCallback(torchCallback)
    }

    fun snapshot(): List<Tile> {
        val wifiOn = wifi.isWifiEnabled
        // Read from global settings: BluetoothAdapter.isEnabled needs a runtime permission.
        val btOn = Settings.Global.getInt(resolver, Settings.Global.BLUETOOTH_ON, 0) != 0
        val dndOn = notifications.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        val rotateOn = Settings.System.getInt(resolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
        val dataOn = Settings.Global.getInt(resolver, "mobile_data", 1) == 1
        val airplaneOn = Settings.Global.getInt(resolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
        val batterySaverOn = power.isPowerSaveMode
        val locationOn = location.isLocationEnabled
        val hotspotOn = isHotspotEnabled()
        val syncOn = runCatching { ContentResolver.getMasterSyncAutomatically() }.getOrDefault(false)
        val nightLightOn = isNightLightEnabled()
        val darkModeOn = isDarkModeEnabled()
        val nfcOn = nfc?.isEnabled == true

        return listOf(
            Tile(WIFI, "Internet", Icons.Rounded.Wifi, wifiOn, if (wifiOn) "Wi-Fi on" else "Off"),
            Tile(BLUETOOTH, "Bluetooth", Icons.Rounded.Bluetooth, btOn, onOff(btOn)),
            Tile(DATA, "Mobile data", Icons.Rounded.SignalCellularAlt, dataOn, onOff(dataOn)),
            Tile(FLASHLIGHT, "Flashlight", Icons.Rounded.FlashlightOn, torchOn, onOff(torchOn)),
            Tile(DND, "Do Not Disturb", Icons.Rounded.DoNotDisturbOn, dndOn, onOff(dndOn)),
            Tile(ROTATE, "Auto-rotate", Icons.Rounded.ScreenRotation, rotateOn, onOff(rotateOn)),
            Tile(AIRPLANE, "Airplane mode", Icons.Rounded.AirplanemodeActive, airplaneOn, onOff(airplaneOn)),
            Tile(BATTERY_SAVER, "Battery Saver", Icons.Rounded.BatteryChargingFull, batterySaverOn, onOff(batterySaverOn)),
            Tile(LOCATION, "Location", Icons.Rounded.LocationOn, locationOn, onOff(locationOn)),
            Tile(HOTSPOT, "Hotspot", Icons.Rounded.WifiTethering, hotspotOn, onOff(hotspotOn)),
            Tile(SYNC, "Auto-sync", Icons.Rounded.Sync, syncOn, onOff(syncOn)),
            Tile(NIGHT_LIGHT, "Night Light", Icons.Rounded.NightsStay, nightLightOn, onOff(nightLightOn)),
            Tile(DARK_MODE, "Dark mode", Icons.Rounded.Brightness4, darkModeOn, onOff(darkModeOn)),
            Tile(NFC, "NFC", Icons.Rounded.Nfc, nfcOn, onOff(nfcOn)),
            Tile(CAST, "Cast", Icons.Rounded.Cast, false, "Connect"),
        )
    }

    /**
     * Toggles a tile. Returns an intent when the action has to be finished in system
     * settings (missing permission or a toggle apps are not allowed to perform);
     * the caller starts it.
     */
    fun toggle(
        id: String,
        onChanged: () -> Unit = {},
        onFallback: (Intent) -> Unit = {},
    ): Intent? {
        if (ShizukuShell.isReady) {
            when (id) {
                HOTSPOT -> {
                    ShizukuShell.setHotspotEnabled(!isHotspotEnabled()) { ok ->
                        if (ok) onChanged() else onFallback(detailsIntent(HOTSPOT))
                    }
                    return null
                }
                SYNC -> {
                    val syncOn = runCatching { ContentResolver.getMasterSyncAutomatically() }.getOrDefault(false)
                    ShizukuShell.setMasterSync(!syncOn) { ok ->
                        if (ok) onChanged() else onFallback(detailsIntent(SYNC))
                    }
                    return null
                }
                NIGHT_LIGHT -> {
                    ShizukuShell.setNightDisplay(!isNightLightEnabled()) { ok ->
                        if (ok) onChanged() else onFallback(detailsIntent(NIGHT_LIGHT))
                    }
                    return null
                }
            }
        }
        privilegedCommand(id)?.let { command ->
            ShizukuShell.run(command) { onChanged() }
            return null
        }
        when (id) {
            WIFI -> return panelOr(Settings.Panel.ACTION_WIFI, Settings.ACTION_WIFI_SETTINGS)
            BLUETOOTH -> return Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            DATA -> return panelOr(Settings.Panel.ACTION_INTERNET_CONNECTIVITY, Settings.ACTION_WIRELESS_SETTINGS)
            AIRPLANE -> return Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
            BATTERY_SAVER -> return Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
            LOCATION -> return Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            HOTSPOT -> return Intent(Settings.ACTION_WIRELESS_SETTINGS)
            SYNC -> return Intent(Settings.ACTION_SYNC_SETTINGS)
            NIGHT_LIGHT -> return Intent(Settings.ACTION_NIGHT_DISPLAY_SETTINGS)
            DARK_MODE -> return Intent(Settings.ACTION_DISPLAY_SETTINGS)
            NFC -> return Intent(Settings.ACTION_NFC_SETTINGS)
            CAST -> return Intent(Settings.ACTION_CAST_SETTINGS)
            FLASHLIGHT -> {
                val cameraId = flashCameraId ?: return null
                camera.setTorchMode(cameraId, !torchOn)
            }
            DND -> {
                if (!notifications.isNotificationPolicyAccessGranted) {
                    return Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                }
                val on = notifications.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
                notifications.setInterruptionFilter(
                    if (on) NotificationManager.INTERRUPTION_FILTER_ALL else NotificationManager.INTERRUPTION_FILTER_PRIORITY
                )
            }
            ROTATE -> {
                if (!Settings.System.canWrite(context)) return writeSettingsIntent()
                val on = Settings.System.getInt(resolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
                Settings.System.putInt(resolver, Settings.System.ACCELEROMETER_ROTATION, if (on) 0 else 1)
            }
        }
        return null
    }

    /** Settings screen shown on long press. */
    fun detailsIntent(id: String): Intent = when (id) {
        WIFI -> Intent(Settings.ACTION_WIFI_SETTINGS)
        BLUETOOTH -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
        DATA -> Intent(Settings.ACTION_DATA_ROAMING_SETTINGS)
        DND -> Intent(Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS)
        ROTATE -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
        AIRPLANE -> Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
        BATTERY_SAVER -> Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
        LOCATION -> Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        HOTSPOT -> Intent(Settings.ACTION_WIRELESS_SETTINGS)
        SYNC -> Intent(Settings.ACTION_SYNC_SETTINGS)
        NIGHT_LIGHT -> Intent(Settings.ACTION_NIGHT_DISPLAY_SETTINGS)
        DARK_MODE -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
        NFC -> Intent(Settings.ACTION_NFC_SETTINGS)
        CAST -> Intent(Settings.ACTION_CAST_SETTINGS)
        else -> Intent(Settings.ACTION_SETTINGS)
    }

    /**
     * Shell command that flips the tile, when Shizuku is available. These are the same
     * commands Android's own `adb shell` tooling uses.
     */
    private fun privilegedCommand(id: String): String? {
        if (!ShizukuShell.isReady) return null
        fun verb(on: Boolean) = if (on) "disable" else "enable"
        return when (id) {
            WIFI -> "svc wifi ${verb(wifi.isWifiEnabled)}"
            BLUETOOTH -> {
                val v = verb(Settings.Global.getInt(resolver, Settings.Global.BLUETOOTH_ON, 0) != 0)
                // bluetooth_manager exists from Android 13; svc bluetooth covers older versions.
                "cmd bluetooth_manager $v || svc bluetooth $v"
            }
            DATA -> "svc data ${verb(Settings.Global.getInt(resolver, "mobile_data", 1) == 1)}"
            AIRPLANE -> "cmd connectivity airplane-mode ${verb(Settings.Global.getInt(resolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1)}"
            BATTERY_SAVER -> {
                val target = if (power.isPowerSaveMode) 0 else 1
                "cmd power set-mode $target || settings put global low_power $target"
            }
            LOCATION -> "cmd location set-location-enabled ${!location.isLocationEnabled}"
            DARK_MODE -> "cmd uimode night ${if (isDarkModeEnabled()) "no" else "yes"}"
            NFC -> "svc nfc ${verb(nfc?.isEnabled == true)}"
            ROTATE -> if (!Settings.System.canWrite(context)) {
                val on = Settings.System.getInt(resolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
                "settings put system accelerometer_rotation ${if (on) 0 else 1}"
            } else null
            DND -> if (!notifications.isNotificationPolicyAccessGranted) {
                val on = notifications.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
                "cmd notification set_dnd ${if (on) "off" else "priority"}"
            } else null
            else -> null
        }
    }

    private fun isHotspotEnabled(): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) HiddenApiBypass.addHiddenApiExemptions("L")
        wifi.javaClass.getMethod("isWifiApEnabled").invoke(wifi) as? Boolean ?: false
    }.getOrDefault(false)

    private fun isNightLightEnabled(): Boolean =
        Settings.Secure.getInt(resolver, "night_display_activated", 0) == 1

    private fun isDarkModeEnabled(): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    private fun onOff(on: Boolean) = if (on) "On" else "Off"

    /** Settings panels exist from Android 10; older versions get the full settings screen. */
    private fun panelOr(panel: String, fallback: String) =
        Intent(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) panel else fallback)

    private fun writeSettingsIntent() =
        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))

    companion object {
        const val WIFI = "wifi"
        const val BLUETOOTH = "bluetooth"
        const val DATA = "data"
        const val FLASHLIGHT = "flashlight"
        const val DND = "dnd"
        const val ROTATE = "rotate"
        const val AIRPLANE = "airplane"
        const val BATTERY_SAVER = "battery_saver"
        const val LOCATION = "location"
        const val HOTSPOT = "hotspot"
        const val SYNC = "sync"
        const val NIGHT_LIGHT = "night_light"
        const val DARK_MODE = "dark_mode"
        const val NFC = "nfc"
        const val CAST = "cast"
    }
}
