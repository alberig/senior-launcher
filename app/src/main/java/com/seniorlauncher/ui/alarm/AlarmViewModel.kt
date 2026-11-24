package com.seniorlauncher.ui.alarm

import android.app.Application
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.seniorlauncher.SeniorLauncherApp
import com.seniorlauncher.data.model.SeniorAlarm
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AlarmViewModel(application: Application) : AndroidViewModel(application) {

    private val dataStore = (application as SeniorLauncherApp).dataStore

    val savedAlarms: StateFlow<List<SeniorAlarm>> = dataStore.savedAlarmsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setAlarm(context: Context, hour: Int, minute: Int): Boolean {
        val success = scheduleSystemAlarm(context, hour, minute)
        if (success) {
            viewModelScope.launch {
                dataStore.addOrUpdateAlarm(hour, minute)
            }
        }
        return success
    }

    fun toggleAlarm(context: Context, alarm: SeniorAlarm, turnOn: Boolean) {
        viewModelScope.launch {
            if (turnOn) {
                scheduleSystemAlarm(context, alarm.hour, alarm.minute)
                dataStore.toggleAlarm(alarm.id, true)
            } else {
                dismissSystemAlarm(context, alarm.hour, alarm.minute)
                dataStore.toggleAlarm(alarm.id, false)
            }
        }
    }

    fun deleteAlarm(context: Context, alarm: SeniorAlarm) {
        viewModelScope.launch {
            if (alarm.isEnabled) {
                dismissSystemAlarm(context, alarm.hour, alarm.minute)
            }
            dataStore.deleteAlarm(alarm.id)
        }
    }

    private fun scheduleSystemAlarm(context: Context, hour: Int, minute: Int): Boolean {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, "Alarma")
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun dismissSystemAlarm(context: Context, hour: Int, minute: Int): Boolean {
        val intent = Intent(AlarmClock.ACTION_DISMISS_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
