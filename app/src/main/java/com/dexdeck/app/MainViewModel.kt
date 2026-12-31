package com.dexdeck.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dexdeck.app.bluetooth.BluetoothHidController
import com.dexdeck.app.data.AppMode
import com.dexdeck.app.data.AppPreferences
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val hid = BluetoothHidController(application)
    private val prefs = AppPreferences(application)

    val mode = prefs.modeFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppMode.UNSET)

    fun setMode(m: AppMode) {
        viewModelScope.launch {
            try { prefs.setMode(m) } catch (_: Exception) {}
        }
    }
}
