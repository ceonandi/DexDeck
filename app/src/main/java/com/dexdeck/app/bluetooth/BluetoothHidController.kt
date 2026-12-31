package com.dexdeck.app.bluetooth

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.Executors

class BluetoothHidController(private val context: Context) {

    private val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? = btManager?.adapter
    private var hidDevice: BluetoothHidDevice? = null
    private var host: BluetoothDevice? = null
    private val worker = Executors.newSingleThreadExecutor()

    private val _state = MutableStateFlow<HidState>(HidState.Idle)
    val state: StateFlow<HidState> = _state

    sealed class HidState {
        data object Idle : HidState()
        data object Registering : HidState()
        data object WaitingForConnection : HidState()
        data class Connected(val name: String) : HidState()
        data class Error(val message: String) : HidState()
    }

    fun hasPermissions(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_ADVERTISE) == PackageManager.PERMISSION_GRANTED
    }

    fun start() {
        if (!hasPermissions()) {
            _state.value = HidState.Error("Bluetooth permissions missing")
            return
        }
        if (adapter == null || !adapter.isEnabled) {
            _state.value = HidState.Error("Bluetooth is off")
            return
        }
        try {
            _state.value = HidState.Registering
            adapter.getProfileProxy(context, profileListener, BluetoothProfile.HID_DEVICE)
        } catch (e: SecurityException) {
            Log.e(TAG, "start SecurityException", e)
            _state.value = HidState.Error("Permission denied: ${e.message}")
        } catch (e: Exception) {
            Log.e(TAG, "start failed", e)
            _state.value = HidState.Error(e.message ?: "Start failed")
        }
    }

    fun stop() {
        try {
            hidDevice?.unregisterApp()
            hidDevice?.let { adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, it) }
        } catch (_: Exception) {}
        hidDevice = null
        host = null
        _state.value = HidState.Idle
    }

    val isConnected: Boolean get() = host != null && hidDevice != null

    fun sendMouse(dx: Int, dy: Int, buttons: Int = 0, wheel: Int = 0) {
        val dev = host ?: return
        val report = byteArrayOf(
            buttons.toByte(),
            dx.coerceIn(-127, 127).toByte(),
            dy.coerceIn(-127, 127).toByte(),
            wheel.coerceIn(-127, 127).toByte()
        )
        try {
            hidDevice?.sendReport(dev, REPORT_ID_MOUSE, report)
        } catch (_: Exception) {}
    }

    fun sendMouseClick(button: Int = 1) {
        sendMouse(0, 0, button)
        worker.execute {
            try {
                Thread.sleep(40)
                sendMouse(0, 0, 0)
            } catch (_: Exception) {}
        }
    }

    fun sendKey(modifier: Int = 0, keyCode: Int) {
        val dev = host ?: return
        val report = ByteArray(8)
        report[0] = modifier.toByte()
        report[2] = keyCode.toByte()
        try {
            hidDevice?.sendReport(dev, REPORT_ID_KEYBOARD, report)
            worker.execute {
                try {
                    Thread.sleep(30)
                    hidDevice?.sendReport(dev, REPORT_ID_KEYBOARD, ByteArray(8))
                } catch (_: Exception) {}
            }
        } catch (_: Exception) {}
    }


    fun sendConsumer(usage: Int) {
        val dev = host ?: return
        val report = byteArrayOf((usage and 0xFF).toByte(), ((usage shr 8) and 0xFF).toByte())
        try {
            hidDevice?.sendReport(dev, REPORT_ID_CONSUMER, report)
            worker.execute {
                try {
                    Thread.sleep(40)
                    hidDevice?.sendReport(dev, REPORT_ID_CONSUMER, byteArrayOf(0, 0))
                } catch (_: Exception) {}
            }
        } catch (_: Exception) {}
    }

    fun sendText(text: String) {
        text.forEach { ch ->
            val (mod, code) = charToHid(ch) ?: return@forEach
            sendKey(mod, code)
            try { Thread.sleep(20) } catch (_: Exception) {}
        }
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            try {
                hidDevice = proxy as BluetoothHidDevice
                val sdp = BluetoothHidDeviceAppSdpSettings(
                    "DeXDeck",
                    "DeXDeck trackpad & keyboard",
                    "DeXDeck",
                    BluetoothHidDevice.SUBCLASS1_COMBO,
                    REPORT_DESCRIPTOR
                )
                val ok = hidDevice?.registerApp(sdp, null, null, worker, hidCallback) ?: false
                if (!ok) {
                    _state.value = HidState.Error("Failed to register HID app")
                    return
                }
                _state.value = HidState.WaitingForConnection
                Log.i(TAG, "HID app registered")
            } catch (e: Exception) {
                Log.e(TAG, "onServiceConnected failed", e)
                _state.value = HidState.Error(e.message ?: "HID register failed")
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                hidDevice = null
                host = null
                _state.value = HidState.Idle
            }
        }
    }

    private val hidCallback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            Log.i(TAG, "onAppStatusChanged registered=$registered")
            if (registered) _state.value = HidState.WaitingForConnection
        }

        override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
            Log.i(TAG, "connection state=$state")
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    host = device
                    _state.value = HidState.Connected(device.name ?: device.address)
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (host == device) host = null
                    _state.value = HidState.WaitingForConnection
                }
            }
        }

        override fun onGetReport(device: BluetoothDevice, type: Byte, id: Byte, bufferSize: Int) {
            try { hidDevice?.replyReport(device, type, id, byteArrayOf()) } catch (_: Exception) {}
        }

        override fun onSetReport(device: BluetoothDevice, type: Byte, id: Byte, data: ByteArray) {
            try { hidDevice?.reportError(device, BluetoothHidDevice.ERROR_RSP_SUCCESS.toByte()) } catch (_: Exception) {}
        }
    }

    companion object {
        private const val TAG = "DexDeckHid"
        const val REPORT_ID_KEYBOARD = 1
        const val REPORT_ID_MOUSE = 2
        const val REPORT_ID_CONSUMER = 3

        val REPORT_DESCRIPTOR: ByteArray = intArrayOf(
            0x05, 0x01, 0x09, 0x06, 0xA1, 0x01, 0x85, 0x01,
            0x05, 0x07, 0x19, 0xE0, 0x29, 0xE7, 0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95, 0x08, 0x81, 0x02,
            0x95, 0x01, 0x75, 0x08, 0x81, 0x01,
            0x95, 0x06, 0x75, 0x08, 0x15, 0x00, 0x25, 0x65, 0x05, 0x07, 0x19, 0x00, 0x29, 0x65, 0x81, 0x00,
            0xC0,
            0x05, 0x01, 0x09, 0x02, 0xA1, 0x01, 0x85, 0x02,
            0x09, 0x01, 0xA1, 0x00,
            0x05, 0x09, 0x19, 0x01, 0x29, 0x03, 0x15, 0x00, 0x25, 0x01, 0x95, 0x03, 0x75, 0x01, 0x81, 0x02,
            0x95, 0x01, 0x75, 0x05, 0x81, 0x01,
            0x05, 0x01, 0x09, 0x30, 0x09, 0x31, 0x09, 0x38, 0x15, 0x81, 0x25, 0x7F, 0x75, 0x08, 0x95, 0x03, 0x81, 0x06,
            0xC0, 0xC0,
            // Consumer Control (Report ID 3) - 16-bit usages for media/volume
            0x05, 0x0C, 0x09, 0x01, 0xA1, 0x01, 0x85, 0x03,
            0x15, 0x00, 0x26, 0xFF, 0x03, 0x19, 0x00, 0x2A, 0xFF, 0x03,
            0x75, 0x10, 0x95, 0x01, 0x81, 0x00,
            0xC0
        ).map { it.toByte() }.toByteArray()

        private fun charToHid(c: Char): Pair<Int, Int>? {
            val lower = c.lowercaseChar()
            val shift = c.isUpperCase() || "!@#$%^&*()_+{}|:\"<>?".contains(c)
            val code = when (lower) {
                in 'a'..'z' -> lower.code - 'a'.code + 4
                in '1'..'9' -> lower.code - '1'.code + 30
                '0' -> 39
                '\n', '\r' -> 40
                ' ' -> 44
                '-' -> 45
                '=' -> 46
                '[' -> 47
                ']' -> 48
                '\\' -> 49
                ';' -> 51
                '\'' -> 52
                '`' -> 53
                ',' -> 54
                '.' -> 55
                '/' -> 56
                else -> return null
            }
            return (if (shift) 0x02 else 0) to code
        }
    }
}
