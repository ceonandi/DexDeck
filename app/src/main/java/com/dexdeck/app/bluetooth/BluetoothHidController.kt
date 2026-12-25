package com.dexdeck.app.bluetooth

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.Executors

/**
 * Makes this device (the phone) appear as a Bluetooth HID keyboard + mouse.
 * Requires API 28+ and BLUETOOTH_CONNECT + BLUETOOTH_ADVERTISE on API 31+.
 */
class BluetoothHidController(private val context: Context) {

    private val adapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()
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

    fun start() {
        if (adapter == null || !adapter.isEnabled) {
            _state.value = HidState.Error("Bluetooth is off")
            return
        }
        _state.value = HidState.Registering
        adapter.getProfileProxy(context, profileListener, BluetoothProfile.HID_DEVICE)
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
        hidDevice?.sendReport(dev, REPORT_ID_MOUSE, report)
    }

    fun sendMouseClick(button: Int = 1) {
        sendMouse(0, 0, button)
        worker.execute {
            Thread.sleep(40)
            sendMouse(0, 0, 0)
        }
    }

    fun sendKey(modifier: Int = 0, keyCode: Int) {
        val dev = host ?: return
        val report = ByteArray(8)
        report[0] = modifier.toByte()
        report[2] = keyCode.toByte()
        hidDevice?.sendReport(dev, REPORT_ID_KEYBOARD, report)
        worker.execute {
            Thread.sleep(30)
            hidDevice?.sendReport(dev, REPORT_ID_KEYBOARD, ByteArray(8))
        }
    }

    fun sendText(text: String) {
        text.forEach { ch ->
            val (mod, code) = charToHid(ch) ?: return@forEach
            sendKey(mod, code)
            Thread.sleep(20)
        }
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile != BluetoothProfile.HID_DEVICE) return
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
            Log.i(TAG, "HID app registered, waiting for host connection")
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
            Log.i(TAG, "onConnectionStateChanged state=$state name=${device.name}")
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
            // Reply with empty for now
            hidDevice?.replyReport(device, type, id, byteArrayOf())
        }

        override fun onSetReport(device: BluetoothDevice, type: Byte, id: Byte, data: ByteArray) {
            hidDevice?.reportError(device, BluetoothHidDevice.ERROR_RSP_SUCCESS.toByte())
        }
    }

    companion object {
        private const val TAG = "DexDeckHid"
        const val REPORT_ID_KEYBOARD = 1
        const val REPORT_ID_MOUSE = 2

        // Composite keyboard (ID 1) + mouse (ID 2) descriptor
        val REPORT_DESCRIPTOR: ByteArray = intArrayOf(
            // Keyboard
            0x05, 0x01, 0x09, 0x06, 0xA1, 0x01, 0x85, 0x01,
            0x05, 0x07, 0x19, 0xE0, 0x29, 0xE7, 0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95, 0x08, 0x81, 0x02,
            0x95, 0x01, 0x75, 0x08, 0x81, 0x01,
            0x95, 0x06, 0x75, 0x08, 0x15, 0x00, 0x25, 0x65, 0x05, 0x07, 0x19, 0x00, 0x29, 0x65, 0x81, 0x00,
            0xC0,
            // Mouse
            0x05, 0x01, 0x09, 0x02, 0xA1, 0x01, 0x85, 0x02,
            0x09, 0x01, 0xA1, 0x00,
            0x05, 0x09, 0x19, 0x01, 0x29, 0x03, 0x15, 0x00, 0x25, 0x01, 0x95, 0x03, 0x75, 0x01, 0x81, 0x02,
            0x95, 0x01, 0x75, 0x05, 0x81, 0x01,
            0x05, 0x01, 0x09, 0x30, 0x09, 0x31, 0x09, 0x38, 0x15, 0x81, 0x25, 0x7F, 0x75, 0x08, 0x95, 0x03, 0x81, 0x06,
            0xC0, 0xC0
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
