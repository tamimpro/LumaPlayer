package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.VideoItemEntity
import com.example.ui.components.LumaStudioHeader
import com.example.ui.components.VideoListRowCard
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.StudioHeaderSubtitle
import com.example.ui.theme.StudioHeaderTitle
import com.example.ui.theme.lumaPressScale
import com.example.ui.theme.lumaStaggeredEntrance

@Composable
fun CollectionDetailScreen(
    title: String,
    subtitle: String,
    videos: List<VideoItemEntity>,
    onBack: () -> Unit,
    onPlayVideo: (List<VideoItemEntity>, Int, Boolean) -> Unit,
    onToggleFavorite: (VideoItemEntity) -> Unit,
    onAddToPlaylist: (VideoItemEntity) -> Unit,
    onShowInfo: (VideoItemEntity) -> Unit,
    onMoveVideo: (VideoItemEntity) -> Unit,
    onRenameVideo: (VideoItemEntity) -> Unit,
    onDeleteVideo: (VideoItemEntity) -> Unit,
    onRemoveFromPlaylist: ((VideoItemEntity) -> Unit)? = null,
    onClearAll: (() -> Unit)? = null,
    clearAllLabel: String = "Clear"
) {
    Column(modifier = Modifier.fillMaxSize()) {
        LumaStudioHeader(
            title = {
                Column {
                    Text(
                        text = title,
                        color = StudioHeaderTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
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
                        .testTag("collection_back_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = StudioHeaderTitle
                    )
                }
            },
            actions = {
                if (onClearAll != null && videos.isNotEmpty()) {
                    TextButton(
                        onClick = onClearAll,
                        colors = ButtonDefaults.textButtonColors(contentColor = CinemaAmber),
                        modifier = Modifier.lumaPressScale(0.94f)
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(clearAllLabel)
                    }
                }
            }
        )

        if (videos.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onPlayVideo(videos, 0, false) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .lumaStaggeredEntrance(0)
                        .lumaPressScale()
                        .testTag("collection_play_all_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Play All (${videos.size})")
                }
            }
        }

        if (videos.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("No Videos Here Yet", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Videos you add or watch will appear in this collection.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(videos, key = { _, v -> v.uri }) { index, video ->
                    VideoListRowCard(
                        video = video,
                        onPlay = { onPlayVideo(videos, index, false) },
                        onPlayInBackground = { onPlayVideo(videos, index, true) },
                        onToggleFavorite = { onToggleFavorite(video) },
                        onAddToPlaylist = { onAddToPlaylist(video) },
                        onShowInfo = { onShowInfo(video) },
                        onMoveFile = { onMoveVideo(video) },
                        onRenameFile = { onRenameVideo(video) },
                        onDeleteFile = { onDeleteVideo(video) },
                        onRemoveFromPlaylist = onRemoveFromPlaylist?.let { fn -> { fn(video) } },
                        modifier = Modifier
                            .animateItem()
                            .lumaStaggeredEntrance(index + 1)
                    )
                }
            }
        }
    }
}
