package com.trangnx.ttsbrowser.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import com.trangnx.ttsbrowser.R

/** A settings row that opens Android's TTS settings (engine and voice), refreshing on return. */
@Composable
internal fun SystemVoiceSettingsRow(label: String, hint: String?, icon: ImageVector?, onSettingsClosed: () -> Unit) {
    SubScreenRow(label, hint, icon, onClick = rememberSystemVoiceSettingsOpener(onSettingsClosed))
}

/**
 * Opens Android's TTS settings; [onSettingsClosed] runs on return. Settings does not return RESULT_OK
 * when the default engine changes, so it runs on any return.
 */
@Composable
fun rememberSystemVoiceSettingsOpener(onSettingsClosed: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        onSettingsClosed()
    }
    return { openSettings(context, Intent("com.android.settings.TTS_SETTINGS"), launch = { launcher.launch(it) }) }
}

internal fun openBatteryOptimizationSettings(context: Context) = openSettings(
    context,
    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri(context)),
    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
)

internal fun openAppDetailsSettings(context: Context) =
    openSettings(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri(context)))

internal fun isBatteryExempt(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

private fun packageUri(context: Context) = "package:${context.packageName}".toUri()

/** OEMs can omit individual Settings activities; always offer the standard Settings fallback. */
private fun openSettings(
    context: Context,
    vararg intents: Intent,
    launch: (Intent) -> Unit = { context.startActivity(it) },
) {
    for (intent in intents.toList() + Intent(Settings.ACTION_SETTINGS)) {
        try {
            launch(intent)
            return
        } catch (_: ActivityNotFoundException) {
            // Try the next supported screen.
        } catch (_: SecurityException) {
            // Some OEM screens cannot be opened by third-party apps.
        }
    }
    Toast.makeText(context, R.string.settings_open_failed, Toast.LENGTH_LONG).show()
}
