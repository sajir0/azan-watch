package ir.azan.watch

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController

/** Stores the latest GPS/network fix; times and qibla then follow it (Prefs.auto). */
@SuppressLint("MissingPermission")
fun refreshLocation(ctx: Context) {
    if (ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
    val lm = ctx.getSystemService(LocationManager::class.java)
    val provider = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        .firstOrNull { lm.isProviderEnabled(it) } ?: return
    lm.getCurrentLocation(provider, null, ctx.mainExecutor) { loc ->
        if (loc != null) {
            Prefs(ctx).fix = City("موقعیت من", loc.latitude, loc.longitude)
            Live.version++
            Alarms.schedule(ctx)
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Alarms.schedule(this)
        setContent {
            val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
                refreshLocation(this@MainActivity)
            }
            LaunchedEffect(Unit) {
                ask.launch(arrayOf(
                    Manifest.permission.POST_NOTIFICATIONS,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ))
            }
            val nav = rememberSwipeDismissableNavController()
            SwipeDismissableNavHost(nav, startDestination = "home") {
                composable("home") { Home({ nav.navigate("qibla") }, { nav.navigate("settings") }) }
                composable("qibla") { QiblaScreen() }
                composable("settings") { SettingsScreen() }
            }
        }
    }
}
