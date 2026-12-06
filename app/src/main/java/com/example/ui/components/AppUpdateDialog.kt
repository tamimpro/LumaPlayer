package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.data.model.FormatUtils
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.HwDecodeGreen
import com.example.ui.theme.LumaMonoStyle
import com.example.ui.theme.lumaPressScale
import com.example.update.AppUpdateState
import com.example.update.GitHubReleaseInfo
import java.util.Locale

@Composable
fun AppUpdateDialog(
    state: AppUpdateState,
    onStartDownload: (GitHubReleaseInfo) -> Unit,
    onCancelDownload: () -> Unit,
    onInstallNow: () -> Unit,
    onRequestUnknownSourcesPermission: () -> Unit,
    onOpenGitHubReleasePage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val shouldShow = when (state) {
        is AppUpdateState.UpdateAvailable,
        is AppUpdateState.Downloading,
        is AppUpdateState.ReadyToInstall -> true
        is AppUpdateState.Error -> state.isManual
        else -> false
    }
    if (!shouldShow) return

    val canDismissOutside = state !is AppUpdateState.Downloading

    Dialog(
        onDismissRequest = { if (canDismissOutside) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = canDismissOutside,
            dismissOnClickOutside = canDismissOutside
        )
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("app_update_dialog")
        ) {
            AnimatedContent(
                targetState = state::class,
                transitionSpec = { fadeIn(tween(180)).togetherWith(fadeOut(tween(120))) },
                label = "updateDialogState"
            ) { _ ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp)
                ) {
                    when (state) {
                        is AppUpdateState.UpdateAvailable -> {
                            UpdateAvailableContent(
                                release = state.release,
                                onDownload = { onStartDownload(state.release) },
                                onLater = onDismiss
                            )
                        }
                        is AppUpdateState.Downloading -> {
                            DownloadingUpdateContent(
                                state = state,
                                onCancel = onCancelDownload
                            )
                        }
                        is AppUpdateState.ReadyToInstall -> {
                            ReadyToInstallContent(
                                state = state,
                                onInstallNow = onInstallNow,
                                onAllowUnknownSources = onRequestUnknownSourcesPermission,
                                onDismiss = onDismiss
                            )
                        }
                        is AppUpdateState.Error -> {
                            UpdateErrorContent(
                                state = state,
                                onRetry = { state.retryRelease?.let(onStartDownload) },
                                onOpenBrowser = { onOpenGitHubReleasePage(state.fallbackReleaseUrl) },
                                onDismiss = onDismiss
                            )
                        }
                        else -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateAvailableContent(
    release: GitHubReleaseInfo,
    onDownload: () -> Unit,
    onLater: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(46.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(10.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Update Available",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "v${BuildConfig.VERSION_NAME} → v${release.versionName}" +
                    if (release.apkSizeBytes > 0L) " · ${FormatUtils.formatFileSize(release.apkSizeBytes)}" else "",
                style = LumaMonoStyle.copy(
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    }

    if (release.releaseNotes.isNotBlank()) {
        Spacer(modifier = Modifier.height(14.dp))
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 180.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                Text(
                    text = "What's New",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = release.releaseNotes
                        .replace("### ", "")
                        .replace("## ", "")
                        .replace("**", "")
                        .trim(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(18.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(
            onClick = onLater,
            modifier = Modifier
                .lumaPressScale(0.95f)
                .testTag("update_later_button")
        ) {
            Text("Later")
        }
        Button(
            onClick = onDownload,
            modifier = Modifier
                .lumaPressScale()
                .testTag("update_download_button")
        ) {
            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Download & Install")
        }
    }
}

@Composable
private fun DownloadingUpdateContent(
    state: AppUpdateState.Downloading,
    onCancel: () -> Unit
) {
    val isDeterminate = state.progress >= 0f
    val smoothProgress by animateFloatAsState(
        targetValue = state.progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 150, easing = LinearEasing),
        label = "apkDownloadProgress"
    )
    val percentInt = (smoothProgress * 100f).toInt().coerceIn(0, 100)

    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(44.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(10.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Downloading v${state.release.versionName}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "From GitHub Releases",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (isDeterminate) {
            Text(
                text = "$percentInt%",
                style = LumaMonoStyle.copy(
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }

    Spacer(modifier = Modifier.height(18.dp))

    if (isDeterminate) {
        LinearProgressIndicator(
            progress = { smoothProgress },
            strokeCap = StrokeCap.Round,
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(6.dp))
                .testTag("update_progress_bar")
        )
    } else {
        LinearProgressIndicator(
            strokeCap = StrokeCap.Round,
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(6.dp))
                .testTag("update_progress_bar")
        )
    }

    Spacer(modifier = Modifier.height(10.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val sizeText = if (state.totalBytes > 0L) {
            "${FormatUtils.formatFileSize(state.bytesDownloaded)} / ${FormatUtils.formatFileSize(state.totalBytes)}"
        } else {
            FormatUtils.formatFileSize(state.bytesDownloaded)
        }
        Text(
            text = sizeText,
            style = LumaMonoStyle.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
        )
        if (state.speedBytesPerSec > 0L) {
            Text(
                text = formatSpeed(state.speedBytesPerSec),
                style = LumaMonoStyle.copy(color = MaterialTheme.colorScheme.primary)
            )
        }
    }

    Spacer(modifier = Modifier.height(16.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier
                .lumaPressScale()
                .testTag("update_cancel_download_button")
        ) {
            Text("Cancel")
        }
    }
}

@Composable
private fun ReadyToInstallContent(
    state: AppUpdateState.ReadyToInstall,
    onInstallNow: () -> Unit,
    onAllowUnknownSources: () -> Unit,
    onDismiss: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (state.needsInstallPermission) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                HwDecodeGreen.copy(alpha = 0.16f)
            },
            modifier = Modifier.size(46.dp)
        ) {
            Icon(
                imageVector = if (state.needsInstallPermission) Icons.Rounded.Security else Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = if (state.needsInstallPermission) MaterialTheme.colorScheme.primary else HwDecodeGreen,
                modifier = Modifier.padding(10.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (state.needsInstallPermission) {
                    "Allow App Installs"
                } else {
                    "Ready to Install v${state.release.versionName}"
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = state.release.apkFileName,
                style = LumaMonoStyle.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
            )
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    Text(
        text = if (state.needsInstallPermission) {
            "Luma Player v${state.release.versionName} is downloaded! Allow \"Install unknown apps\" for Luma Player and the installer will launch automatically when you return."
        } else {
            "The update package is verified and ready. Tap Install Now to update Luma Player without losing your playlists or settings."
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Spacer(modifier = Modifier.height(18.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(
            onClick = onDismiss,
            modifier = Modifier.lumaPressScale(0.95f)
        ) {
            Text("Close")
        }
        if (state.needsInstallPermission) {
            Button(
                onClick = onAllowUnknownSources,
                modifier = Modifier
                    .lumaPressScale()
                    .testTag("update_allow_unknown_sources_button")
            ) {
                Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Allow & Install")
            }
        } else {
            Button(
                onClick = onInstallNow,
                modifier = Modifier
                    .lumaPressScale()
                    .testTag("update_install_now_button")
            ) {
                Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Install Now")
            }
        }
    }
}

@Composable
private fun UpdateErrorContent(
    state: AppUpdateState.Error,
    onRetry: () -> Unit,
    onOpenBrowser: () -> Unit,
    onDismiss: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = ErrorRed,
            modifier = Modifier.size(30.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "Update Check Issue",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }

    Spacer(modifier = Modifier.height(10.dp))
    Text(
        text = state.message,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Spacer(modifier = Modifier.height(18.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(
            onClick = onDismiss,
            modifier = Modifier.lumaPressScale(0.95f)
        ) { Text("Close") }
        OutlinedButton(
            onClick = onOpenBrowser,
            modifier = Modifier.lumaPressScale()
        ) {
            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("GitHub")
        }
        if (state.retryRelease != null) {
            Button(
                onClick = onRetry,
                modifier = Modifier.lumaPressScale()
            ) { Text("Retry") }
        }
    }
}

private fun formatSpeed(bytesPerSec: Long): String {
    return when {
        bytesPerSec >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB/s", bytesPerSec / (1024.0 * 1024.0))
        bytesPerSec >= 1024L -> String.format(Locale.US, "%.0f KB/s", bytesPerSec / 1024.0)
        else -> "$bytesPerSec B/s"
    }
}
