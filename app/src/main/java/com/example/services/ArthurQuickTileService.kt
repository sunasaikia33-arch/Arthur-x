package com.example.services

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.data.prefs.ArthurPreferencesRepository
import com.example.data.prefs.PerformanceProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Quick Settings Tile letting the user cycle Battery Saver / Balanced / Gaming Mode
 * directly from the Oppo notification shade.
 */
class ArthurQuickTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        scope.launch {
            val repo = ArthurPreferencesRepository(applicationContext)
            val current = repo.settingsFlow.first().profile
            updateTile(current)
        }
    }

    override fun onClick() {
        super.onClick()
        scope.launch {
            val repo = ArthurPreferencesRepository(applicationContext)
            val next = repo.cycleProfile()
            updateTile(next)
        }
    }

    private fun updateTile(profile: PerformanceProfile) {
        val tile = qsTile ?: return
        tile.label = "Arthur · ${profile.shortLabel}"
        tile.state = when (profile) {
            PerformanceProfile.BATTERY_SAVER -> Tile.STATE_INACTIVE
            PerformanceProfile.BALANCED -> Tile.STATE_ACTIVE
            PerformanceProfile.GAMING -> Tile.STATE_ACTIVE
        }
        tile.updateTile()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
