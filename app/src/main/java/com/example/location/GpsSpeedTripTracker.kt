package com.example.location

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.data.PrefsStore
import com.example.model.SpeedTripState
import com.example.model.SpeedUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class GpsSpeedTripTracker(
    context: Context,
    private val prefsStore: PrefsStore,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val chimePlayer = SoftChimePlayer(scope)

    private val savedLat = prefsStore.getLastLatitude()
    private val savedLon = prefsStore.getLastLongitude()

    private val _state = MutableStateFlow(
        SpeedTripState(
            hasPermission = hasLocationPermission(),
            speedUnit = prefsStore.getSpeedUnit(),
            speedLimitDisplay = prefsStore.getSpeedLimitDisplay(),
            speedCorrectionKmh = prefsStore.getSpeedCorrectionKmh(),
            chimeEnabled = prefsStore.isSpeedChimeEnabled(),
            latitude = savedLat ?: 6.9271,
            longitude = savedLon ?: 79.8612,
            hasLocationFix = savedLat != null && savedLon != null
        )
    )
    val state: StateFlow<SpeedTripState> = _state.asStateFlow()

    private var lastValidLocation: Location? = null
    private var lastGpsFixMs: Long = 0L
    private var smoothedRawSpeedKmh: Float = 0f
    private var isListening = false
    private var timerJob: Job? = null

    private val gpsListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            handleLocation(location)
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {
            if (provider == LocationManager.GPS_PROVIDER) {
                _state.update { it.copy(isGpsFixActive = false, speedKmh = 0f) }
            }
        }
    }

    fun refreshPermissionAndStart() {
        val granted = hasLocationPermission()
        _state.update { it.copy(hasPermission = granted) }
        if (granted) {
            startTracking()
        } else {
            stopTracking()
        }
    }

    @SuppressLint("MissingPermission")
    fun startTracking() {
        if (!hasLocationPermission() || isListening) return
        runCatching {
            val lastGps = runCatching { locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER) }.getOrNull()
            val lastNet = runCatching { locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) }.getOrNull()
            val lastPassive = runCatching { locationManager.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER) }.getOrNull()
            val initialLoc = listOfNotNull(lastGps, lastNet, lastPassive)
                .filterNot { it.latitude == 0.0 && it.longitude == 0.0 }
                .maxByOrNull { it.time }
            if (initialLoc != null) {
                prefsStore.setLastLatLon(initialLoc.latitude, initialLoc.longitude)
                _state.update {
                    it.copy(
                        latitude = initialLoc.latitude,
                        longitude = initialLoc.longitude,
                        hasLocationFix = true
                    )
                }
            }
            if (locationManager.allProviders.contains(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    700L,
                    0f,
                    gpsListener,
                    Looper.getMainLooper()
                )
            }
            if (locationManager.allProviders.contains(LocationManager.NETWORK_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    2000L,
                    5f,
                    gpsListener,
                    Looper.getMainLooper()
                )
            }
            if (locationManager.allProviders.contains(LocationManager.PASSIVE_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.PASSIVE_PROVIDER,
                    1500L,
                    2f,
                    gpsListener,
                    Looper.getMainLooper()
                )
            }
            isListening = true
            startDriveTimer()
        }
    }

    fun stopTracking() {
        if (isListening) {
            runCatching { locationManager.removeUpdates(gpsListener) }
            isListening = false
        }
        timerJob?.cancel()
    }

    fun togglePauseTrip() {
        _state.update { it.copy(isTripPaused = !it.isTripPaused) }
    }

    fun resetTrip() {
        lastValidLocation = null
        _state.update {
            it.copy(
                tripDistanceMeters = 0.0,
                driveTimeSeconds = 0L
            )
        }
    }

    fun setSpeedUnit(unit: SpeedUnit) {
        val prev = _state.value.speedUnit
        if (prev == unit) return
        val convertedLimit = if (unit == SpeedUnit.MPH) {
            (_state.value.speedLimitDisplay * 0.621371f).toInt().coerceIn(15, 140)
        } else {
            (_state.value.speedLimitDisplay * 1.60934f).toInt().coerceIn(20, 220)
        }
        prefsStore.setSpeedUnit(unit)
        prefsStore.setSpeedLimitDisplay(convertedLimit)
        _state.update { it.copy(speedUnit = unit, speedLimitDisplay = convertedLimit) }
        evaluateSpeedAlert(_state.value.speedKmh)
    }

    fun adjustSpeedLimit(delta: Int) {
        val current = _state.value.speedLimitDisplay
        val min = if (_state.value.speedUnit == SpeedUnit.MPH) 15 else 20
        val max = if (_state.value.speedUnit == SpeedUnit.MPH) 140 else 220
        val next = (current + delta).coerceIn(min, max)
        prefsStore.setSpeedLimitDisplay(next)
        _state.update { it.copy(speedLimitDisplay = next) }
        evaluateSpeedAlert(_state.value.speedKmh)
    }

    fun adjustSpeedCorrectionKmh(delta: Int) {
        setSpeedCorrectionKmh(_state.value.speedCorrectionKmh + delta)
    }

    fun setSpeedCorrectionKmh(offsetKmh: Int) {
        val clamped = offsetKmh.coerceIn(-15, 15)
        prefsStore.setSpeedCorrectionKmh(clamped)
        val corrected = computeCorrectedSpeed(smoothedRawSpeedKmh, clamped)
        _state.update { it.copy(speedCorrectionKmh = clamped, speedKmh = corrected) }
        evaluateSpeedAlert(corrected)
    }

    fun setChimeEnabled(enabled: Boolean) {
        prefsStore.setSpeedChimeEnabled(enabled)
        _state.update { it.copy(chimeEnabled = enabled) }
        if (enabled) {
            chimePlayer.playGentleChime(force = true)
        }
    }

    private fun computeCorrectedSpeed(rawKmh: Float, offsetKmh: Int): Float {
        if (rawKmh <= 0f) return 0f
        return (rawKmh + offsetKmh.toFloat()).coerceAtLeast(0f)
    }

    private fun startDriveTimer() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (isActive) {
                delay(1000L)
                if (!_state.value.isTripPaused) {
                    _state.update { it.copy(driveTimeSeconds = it.driveTimeSeconds + 1L) }
                }
            }
        }
    }

    private fun handleLocation(location: Location) {
        val now = System.currentTimeMillis()
        val isGps = location.provider == LocationManager.GPS_PROVIDER
        if (!isGps && now - lastGpsFixMs < 5_000L) {
            // Prefer recent GPS fix over network location
            return
        }
        if (isGps) {
            lastGpsFixMs = now
        }

        val rawKmh = if (location.hasSpeed()) (location.speed * 3.6f) else 0f
        val cleanKmh = if (rawKmh < 1.5f) 0f else rawKmh
        smoothedRawSpeedKmh = if (cleanKmh == 0f) 0f else (smoothedRawSpeedKmh * 0.35f + cleanKmh * 0.65f)
        val correctedKmh = computeCorrectedSpeed(smoothedRawSpeedKmh, _state.value.speedCorrectionKmh)

        var addedDistance = 0.0
        val prev = lastValidLocation
        val accuracyOk = !location.hasAccuracy() || location.accuracy <= 35f
        if (!_state.value.isTripPaused && accuracyOk) {
            if (prev != null) {
                val delta = prev.distanceTo(location).toDouble()
                if (delta in 1.5..450.0 && (cleanKmh >= 1.5f || delta >= 4.0)) {
                    addedDistance = delta
                }
            }
            lastValidLocation = location
        }

        val bearing = if (location.hasBearing() && smoothedRawSpeedKmh >= 2.5f) {
            (location.bearing % 360f + 360f) % 360f
        } else {
            _state.value.headingDegrees
        }
        val hasBearing = location.hasBearing() && smoothedRawSpeedKmh >= 2.5f || _state.value.hasBearing

        if (!(location.latitude == 0.0 && location.longitude == 0.0)) {
            prefsStore.setLastLatLon(location.latitude, location.longitude)
        }

        _state.update {
            it.copy(
                isGpsFixActive = isGps || it.isGpsFixActive,
                speedKmh = correctedKmh,
                headingDegrees = bearing,
                hasBearing = hasBearing,
                tripDistanceMeters = it.tripDistanceMeters + addedDistance,
                latitude = if (location.latitude == 0.0 && location.longitude == 0.0) it.latitude else location.latitude,
                longitude = if (location.latitude == 0.0 && location.longitude == 0.0) it.longitude else location.longitude,
                hasLocationFix = true
            )
        }
        evaluateSpeedAlert(correctedKmh)
    }

    private fun evaluateSpeedAlert(speedKmh: Float) {
        val current = _state.value
        val displaySpeed = if (current.speedUnit == SpeedUnit.MPH) speedKmh * 0.621371f else speedKmh
        val over = displaySpeed > current.speedLimitDisplay
        if (!over && displaySpeed < current.speedLimitDisplay - 3f) {
            chimePlayer.resetCooldown()
        }
        _state.update { it.copy(isOverLimit = over) }
        if (over && current.chimeEnabled) {
            chimePlayer.playGentleChime(force = false)
        }
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }
}
