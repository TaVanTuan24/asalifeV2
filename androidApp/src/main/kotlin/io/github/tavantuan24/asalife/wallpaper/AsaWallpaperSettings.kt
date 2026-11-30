package io.github.tavantuan24.asalife.wallpaper

import android.app.WallpaperManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.tavantuan24.asalife.R
import io.github.tavantuan24.asalife.app.components.AsaCard
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.theme.AsaSpacing

@Composable
internal fun AsaWallpaperSettings() {
    val context = LocalContext.current
    var error by rememberSaveable { mutableIntStateOf(0) }
    AsaCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs)) {
            Text(
                stringResource(R.string.asa_wallpaper_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(R.string.asa_wallpaper_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AsaSecondaryButton(
                label = stringResource(R.string.asa_wallpaper_preview),
                onClick = { error = openAsaWallpaperPicker(context) },
                modifier = Modifier.testTag("settings_asa_wallpaper"),
            )
            if (error != 0) AsaStatusMessage(stringResource(error), AsaMessageTone.Warning)
        }
    }
}

@StringRes
private fun openAsaWallpaperPicker(context: Context): Int {
    val manager = WallpaperManager.getInstance(context)
    val allowed = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LIVE_WALLPAPER) &&
        manager.isWallpaperSupported && manager.isSetWallpaperAllowed
    return launchAsaWallpaperPicker(
        allowed,
        ComponentName(context, AsaWallpaperService::class.java),
        context::startActivity,
    )
}

@StringRes
internal fun launchAsaWallpaperPicker(
    allowed: Boolean,
    service: ComponentName,
    launch: (Intent) -> Unit,
): Int {
    if (!allowed) return R.string.asa_wallpaper_unavailable

    val preview = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
        .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, service)
    val chooser = Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)
    for (intent in listOf(preview, chooser)) {
        try {
            launch(intent)
            return 0
        } catch (_: ActivityNotFoundException) {
            // Some system pickers handle only the general chooser intent.
        } catch (_: SecurityException) {
            // A picker may be present but unavailable to this user.
        }
    }
    return R.string.asa_wallpaper_picker_unavailable
}
