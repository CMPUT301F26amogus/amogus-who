package com.example.code.views

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.example.code.model.Location

// see [34.a] in Citation.md
/** the location permissions the map asks for, either one is enough */
val LOCATION_PERMISSIONS = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

// see [34.a] in Citation.md
/**
 * checks if the camper already let the app see where they are
 *
 * @param context any context
 * @return true if fine or coarse location was allowed
 */
fun hasLocationPermission(context: Context): Boolean = LOCATION_PERMISSIONS.any {
    ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
}

// see [34.a] in Citation.md
/**
 * finds where the device is right now using androids own location service, no extra library
 *
 * asks gps first then the network, and uses the last place it knew if neither answers
 * only call it once [hasLocationPermission] is true
 *
 * @param context any context
 * @param onResult gets where the device is named You, or null if location is off or it couldnt tell
 */
@SuppressLint("MissingPermission")
fun findDeviceLocation(context: Context, onResult: (Location?) -> Unit) {
    if (!hasLocationPermission(context)) {
        onResult(null)
        return
    }
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val provider = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        .firstOrNull { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }
    fun lastKnown(): android.location.Location? =
        manager.getProviders(true).mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
    fun toYou(found: android.location.Location?) = found?.let {
        runCatching { Location(it.latitude, it.longitude, "You") }.getOrNull()
    }
    if (provider == null) {
        onResult(toYou(lastKnown()))
        return
    }
    LocationManagerCompat.getCurrentLocation(
        manager,
        provider,
        null as android.os.CancellationSignal?,
        ContextCompat.getMainExecutor(context),
        androidx.core.util.Consumer<android.location.Location?> { found -> onResult(toYou(found ?: lastKnown())) },
    )
}
