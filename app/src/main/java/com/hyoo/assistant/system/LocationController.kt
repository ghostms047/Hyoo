package com.hyoo.assistant.system

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import com.hyoo.assistant.domain.model.ActionResult
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.domain.model.loc
import java.util.Locale

/** Location answers and Maps intents. Location is read only when asked. */
class LocationController(
    private val context: Context,
    private val permissions: PermissionManager,
) {

    private fun hasLocation(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun whereAmI(lang: Lang): ActionResult {
        if (!hasLocation()) {
            return ActionResult.NeedsPermission(
                Capability.LOCATION,
                loc("برای گفتن موقعیتت به اجازه مکان نیاز دارم.", "I need location permission to tell you where you are."),
            )
        }
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val location = try {
            manager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?: manager.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
        } catch (error: Exception) {
            null
        }
        if (location == null) {
            openMaps()
            return ActionResult.Unsupported(
                loc(
                    "موقعیت فعلی در دسترس نیست؛ نقشه را باز کردم.",
                    "No recent location fix is available; opened Maps.",
                ),
            )
        }
        val address = try {
            @Suppress("DEPRECATION")
            Geocoder(context, Locale.getDefault())
                .getFromLocation(location.latitude, location.longitude, 1)
                ?.firstOrNull()
                ?.let { listOfNotNull(it.thoroughfare, it.locality, it.countryName).joinToString(", ") }
        } catch (error: Exception) {
            null
        }
        val coordinates = String.format(Locale.US, "%.4f, %.4f", location.latitude, location.longitude)
        val text = address?.takeIf { it.isNotBlank() } ?: coordinates
        return ActionResult.Success(
            loc("حدوداً اینجایی: $text", "You're around: $text"),
        )
    }

    fun openMaps(): ActionResult = launch(
        Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=")),
        loc("نقشه باز شد.", "Maps opened."),
    )

    fun navigate(query: String, walking: Boolean): ActionResult {
        val uri = if (walking) {
            Uri.parse("geo:0,0?q=${Uri.encode(query)}")
        } else {
            Uri.parse("google.navigation:q=${Uri.encode(query)}")
        }
        val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            ActionResult.Success(
                loc("مسیریابی به «$query» شروع شد.", "Navigating to \"$query\"."),
                autoDismiss = false,
            )
        } catch (error: Exception) {
            launch(
                Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(query)}")),
                loc("نقشه را با جستجوی «$query» باز کردم.", "Opened Maps searching for \"$query\"."),
            )
        }
    }

    fun openUri(uri: String): ActionResult = launch(
        Intent(Intent.ACTION_VIEW, Uri.parse(uri)),
        loc("نقشه باز شد.", "Maps opened."),
    )

    private fun launch(intent: Intent): ActionResult = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        ActionResult.Success(loc("باز شد.", "Opened."))
    } catch (error: Exception) {
        ActionResult.Failure(loc("برنامه‌ای برای نقشه پیدا نشد.", "No maps app is available."))
    }

    private fun launch(intent: Intent, message: com.hyoo.assistant.domain.model.Loc): ActionResult = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        ActionResult.Success(message)
    } catch (error: Exception) {
        ActionResult.Failure(loc("برنامه‌ای برای نقشه پیدا نشد.", "No maps app is available."))
    }
}
