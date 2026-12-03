package com.example.code.views

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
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

// DEMO BRANCH ONLY dont merge this into dev or main
/** where every camper is on the demo branch, the u of a campus so the radius picker works right away */
val DEMO_LOCATION = Location(53.5232, -113.5263, "You")

// see [34.a] in Citation.md
/**
 * on the demo branch this skips gps and always says the camper is at [DEMO_LOCATION]
 *
 * waiting for a gps fix indoors took too long during the presentation so the answer comes back straight away
 * the real version that asks androids location service is on dev and main
 *
 * @param context any context
 * @param onResult gets [DEMO_LOCATION], or null if location permission wasnt given
 */
fun findDeviceLocation(context: Context, onResult: (Location?) -> Unit) {
    if (!hasLocationPermission(context)) {
        onResult(null)
        return
    }
    onResult(DEMO_LOCATION)
}
