package com.example.service

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import com.example.model.NavTurnState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object NavTurnBus {
    private val _turnState = MutableStateFlow(NavTurnState())
    val turnState: StateFlow<NavTurnState> = _turnState.asStateFlow()

    fun update(state: NavTurnState) {
        _turnState.value = state
    }

    fun clear() {
        _turnState.value = NavTurnState(isActive = false)
    }

    fun isNotificationAccessEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val componentName = ComponentName(context, NavNotificationListenerService::class.java)
        return enabled.split(':').any { it.equals(componentName.flattenToString(), ignoreCase = true) }
    }
}
