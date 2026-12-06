package com.example.ui.screens

import android.app.Activity
import android.os.Build
import android.view.Display
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.model.AppThemeMode
import com.example.data.model.AspectRatioMode
import com.example.data.model.PlayerOrientationMode
import com.example.data.model.SubtitleEdgeStyle
import com.example.data.preferences.UserSettings
import com.example.data.repository.StorageAccessState
import com.example.ui.components.LumaStudioHeader
import com.example.ui.theme.BoostAmber
import com.example.ui.theme.HwDecodeGreen
import com.example.ui.theme.LumaMonoStyle
import com.example.ui.theme.StudioHeaderSubtitle
import com.example.ui.theme.StudioHeaderTitle
import com.example.ui.theme.lumaPressScale
import com.example.ui.theme.lumaStaggeredEntrance
import com.example.ui.viewmodel.MainViewModel
import com.example.update.AppUpdateState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    storageAccess: StorageAccessState,
    updateState: AppUpdateState,
    viewModel: MainViewModel,
    onRequestAllFilesAccess: () -> Unit,
    onRequestVideoAccess: () -> Unit,
    onOpenAdvancedSettings: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val displayReport = remember(context) { inspectDisplaySummary(context as? Activity) }

    Column(modifier = Modifier.fillMaxSize()) {
        LumaStudioHeader(
            title = {
                Column {
                    Text("Settings", color = StudioHeaderTitle)
                    Text(
                        "Playback, Appearance, Storage & Updates",
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioHeaderSubtitle
                    )
                }
            },
            navigationIcon = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .lumaPressScale(0.86f)
                        .testTag("settings_back_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = StudioHeaderTitle
                    )
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Advanced Settings Power-User Hub Card
            item {
                Surface(
                    onClick = onOpenAdvancedSettings,
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .lumaStaggeredEntrance(0)
                        .lumaPressScale()
                        .testTag("open_advanced_settings_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Advanced Settings",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Network buffers, seek engine, HW/SW decoders, audio/sub language rules & cache",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Open Advanced Settings",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // File Access & Storage Control Card
            item {
                SettingsSectionCard(
                    title = "File & Storage Access",
                    modifier = Modifier.lumaStaggeredEntrance(1)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (storageAccess.hasAllFilesAccess) {
                                Icons.Rounded.CheckCircle
                            } else {
                                Icons.Rounded.AdminPanelSettings
                            },
                            contentDescription = null,
                            tint = if (storageAccess.hasAllFilesAccess) HwDecodeGreen else BoostAmber,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = when {
                                storageAccess.hasAllFilesAccess -> "All Files Access Active (Full Move, Rename & Delete)"
                                storageAccess.hasVideoReadPermission -> "Video Read Access Only (Upgrade for Move/Rename)"
                                else -> "File Access Not Granted"
                            },
                            style = LumaMonoStyle.copy(
                                color = if (storageAccess.hasAllFilesAccess) HwDecodeGreen else BoostAmber
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Luma Player automatically scans all local video folders and sibling subtitles with zero manual mounting. All Files Access enables instant moving, renaming, and deleting directly from the app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!storageAccess.hasAllFilesAccess) {
                            Button(
                                onClick = onRequestAllFilesAccess,
                                modifier = Modifier
                                    .weight(1f)
                                    .lumaPressScale()
                                    .testTag("settings_grant_all_files")
                            ) {
                                Text("Grant All Files Access")
                            }
                        } else {
                            OutlinedButton(
                                onClick = onRequestAllFilesAccess,
                                modifier = Modifier
                                    .weight(1f)
                                    .lumaPressScale()
                            ) {
                                Text("Manage Access")
                            }
                        }
                        if (!storageAccess.canScanDevice) {
                            OutlinedButton(
                                onClick = onRequestVideoAccess,
                                modifier = Modifier
                                    .weight(1f)
                                    .lumaPressScale()
                            ) {
                                Text("Videos Only")
                            }
                        }
                    }
                    if (storageAccess.canScanDevice) {
                        Spacer(modifier = Modifier.height(4.dp))
                        TextButton(
                            onClick = { viewModel.scanDeviceLibrary(silent = false) },
                            modifier = Modifier.lumaPressScale(0.95f)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Re-scan Device Storage Now")
                        }
                    }
                }
            }

            // Hardware & Display Capabilities Card
            item {
                SettingsSectionCard(
                    title = "Display & Hardware Engine",
                    modifier = Modifier.lumaStaggeredEntrance(2)
                ) {
                    Text(
                        text = displayReport,
                        style = LumaMonoStyle.copy(color = HwDecodeGreen)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Renders via direct HDR SurfaceView with hardware MediaCodec acceleration, built-in FFmpeg universal audio decoding (AC3/E-AC3/DTS/TrueHD/FLAC/Opus), automatic SW fallback, and anti-stall streaming protection.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Appearance
            item {
                SettingsSectionCard(
                    title = "Appearance & Theme",
                    modifier = Modifier.lumaStaggeredEntrance(3)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { viewModel.updateThemeMode(mode) },
                                label = { Text(mode.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier
                                    .lumaPressScale(0.94f)
                                    .testTag("theme_chip_${mode.name}")
                            )
                        }
                    }
                }
            }

            // Playback & 19.5:9 Defaults
            item {
                SettingsSectionCard(
                    title = "Playback & 19.5:9 Display",
                    modifier = Modifier.lumaStaggeredEntrance(4)
                ) {
                    Text("Default Aspect Ratio", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AspectRatioMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.defaultAspectRatio == mode,
                                onClick = { viewModel.updateDefaultAspectRatio(mode) },
                                label = { Text(mode.shortLabel) },
                                modifier = Modifier.lumaPressScale(0.94f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Default Orientation", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PlayerOrientationMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.defaultOrientation == mode,
                                onClick = { viewModel.updateDefaultOrientation(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.lumaPressScale(0.94f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsToggleRow(
                        title = "Automatic Resume",
                        subtitle = "Resume videos and streams from your exact last timestamp",
                        checked = settings.autoResume,
                        onCheckedChange = { viewModel.updatePlaybackFlags(autoResume = it) }
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                    ) {
                        Text("Background Audio Playback", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "OFF by default. Tap the Background button on the video screen whenever you want audio to keep playing for that session.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    SettingsToggleRow(
                        title = "Auto Picture-in-Picture",
                        subtitle = "Seamlessly enter PiP window when swiping home while playing",
                        checked = settings.autoEnterPip,
                        onCheckedChange = { viewModel.updatePlaybackFlags(autoPip = it) }
                    )
                    SettingsToggleRow(
                        title = "Match 60/120Hz Display Refresh Rate",
                        subtitle = "Seamless frame-rate switching for zero-judder playback",
                        checked = settings.matchDisplayFrameRate,
                        onCheckedChange = { viewModel.updatePlaybackFlags(matchFps = it) }
                    )
                }
            }

            // Touch & Gesture Customizer
            item {
                SettingsSectionCard(
                    title = "Gesture Controls",
                    modifier = Modifier.lumaStaggeredEntrance(5)
                ) {
                    SettingsToggleRow(
                        title = "Left-Side Brightness Swipe",
                        subtitle = "Slide vertically on left half to adjust screen brightness",
                        checked = settings.brightnessGestureEnabled,
                        onCheckedChange = { viewModel.updateGestureSettings(brightness = it) }
                    )
                    SettingsToggleRow(
                        title = "Right-Side Volume Swipe",
                        subtitle = "Slide vertically on right half to adjust media volume",
                        checked = settings.volumeGestureEnabled,
                        onCheckedChange = { viewModel.updateGestureSettings(volume = it) }
                    )
                    SettingsToggleRow(
                        title = "Horizontal Swipe Seeking",
                        subtitle = "Slide left or right anywhere to scrub with delta preview",
                        checked = settings.seekGestureEnabled,
                        onCheckedChange = { viewModel.updateGestureSettings(seek = it) }
                    )
                    SettingsToggleRow(
                        title = "Pinch-to-Zoom (50%–400%)",
                        subtitle = "Smooth two-finger zoom on 19.5:9 displays",
                        checked = settings.pinchZoomEnabled,
                        onCheckedChange = { viewModel.updateGestureSettings(pinchZoom = it) }
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Double-Tap Skip Duration", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15, 30).forEach { secs ->
                            FilterChip(
                                selected = settings.doubleTapSkipSeconds == secs,
                                onClick = { viewModel.updateGestureSettings(doubleTapSeconds = secs) },
                                label = { Text("${secs}s", style = LumaMonoStyle) },
                                modifier = Modifier.lumaPressScale(0.94f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Gesture Sensitivity", style = MaterialTheme.typography.labelLarge)
                        Text(
                            String.format(Locale.US, "%.1fx", settings.gestureSensitivity),
                            style = LumaMonoStyle.copy(color = MaterialTheme.colorScheme.primary)
                        )
                    }
                    Slider(
                        value = settings.gestureSensitivity,
                        onValueChange = { viewModel.updateGestureSettings(sensitivity = it) },
                        valueRange = 0.5f..2.0f
                    )
                }
            }

            // Subtitle Defaults
            item {
                SettingsSectionCard(
                    title = "Subtitle Defaults",
                    modifier = Modifier.lumaStaggeredEntrance(6)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Default Text Size", style = MaterialTheme.typography.labelLarge)
                        Text(
                            "${(settings.subtitleTextScale * 100).toInt()}%",
                            style = LumaMonoStyle.copy(color = MaterialTheme.colorScheme.primary)
                        )
                    }
                    Slider(
                        value = settings.subtitleTextScale,
                        onValueChange = { viewModel.updateSubtitleDefaults(scale = it) },
                        valueRange = 0.6f..2.2f
                    )

                    Text("Edge Outline Style", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubtitleEdgeStyle.entries.forEach { style ->
                            FilterChip(
                                selected = settings.subtitleEdgeStyle == style,
                                onClick = { viewModel.updateSubtitleDefaults(edgeStyle = style) },
                                label = { Text(style.label) },
                                modifier = Modifier.lumaPressScale(0.94f)
                            )
                        }
                    }
                }
            }

            // App Updates & About Card
            item {
                SettingsSectionCard(
                    title = "About & App Updates",
                    modifier = Modifier.lumaStaggeredEntrance(7)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Installed Version", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = when (updateState) {
                                    is AppUpdateState.Checking -> "Checking GitHub Releases…"
                                    is AppUpdateState.UpToDate -> "Up to date"
                                    is AppUpdateState.UpdateAvailable -> "v${updateState.release.versionName} available"
                                    is AppUpdateState.Downloading -> "Downloading update…"
                                    is AppUpdateState.ReadyToInstall -> "v${updateState.release.versionName} ready to install"
                                    else -> "Updates directly from GitHub Releases"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = when (updateState) {
                                    is AppUpdateState.UpToDate -> HwDecodeGreen
                                    is AppUpdateState.UpdateAvailable, is AppUpdateState.ReadyToInstall -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                style = LumaMonoStyle.copy(color = MaterialTheme.colorScheme.onPrimaryContainer),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    val isChecking = updateState is AppUpdateState.Checking
                    Button(
                        onClick = { viewModel.checkForUpdatesManually() },
                        enabled = !isChecking,
                        modifier = Modifier
                            .fillMaxWidth()
                            .lumaPressScale(enabled = !isChecking)
                            .testTag("settings_check_updates_button")
                    ) {
                        if (isChecking) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Checking for Updates…")
                        } else {
                            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Check for Updates")
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        "100% private on-device SQLite library & preferences. Zero ads, zero analytics, zero cloud tracking, and zero artificial video-quality restrictions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        shape = RoundedCornerShape(12.dp),
        color = androidx.compose.ui.graphics.Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .lumaPressScale(0.985f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

private fun inspectDisplaySummary(activity: Activity?): String {
    if (activity == null) return "SurfaceView HDR Pipeline Active"
    val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        activity.display
    } else {
        @Suppress("DEPRECATION")
        activity.windowManager.defaultDisplay
    }
    val hz = display?.refreshRate?.toInt() ?: 60
    val hdrTypes = mutableListOf<String>()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        display?.hdrCapabilities?.supportedHdrTypes?.forEach { type ->
            when (type) {
                Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> hdrTypes.add("Dolby Vision")
                Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS -> hdrTypes.add("HDR10+")
                Display.HdrCapabilities.HDR_TYPE_HDR10 -> hdrTypes.add("HDR10")
                Display.HdrCapabilities.HDR_TYPE_HLG -> hdrTypes.add("HLG")
            }
        }
    }
    val hdrText = hdrTypes.distinct().takeIf { it.isNotEmpty() }?.joinToString(" · ") ?: "SDR Panel"
    return "Panel: ${hz}Hz · HDR: $hdrText"
}
