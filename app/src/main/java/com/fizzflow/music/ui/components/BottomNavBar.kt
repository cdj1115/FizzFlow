package com.fizzflow.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fizzflow.music.model.Song
import com.fizzflow.music.ui.RootTab

@Composable
fun YantingDock(
    selectedTab: RootTab,
    song: Song?,
    simplifyChinese: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    progress: Float,
    onSelectTab: (RootTab) -> Unit,
    onTogglePlayback: () -> Unit,
    onQueue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth().background(colors.background)
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (selectedTab != RootTab.DISCOVER && song != null) {
            MiniPlayer(
                song, simplifyChinese, isPlaying, isBuffering, progress,
                onOpen = { onSelectTab(RootTab.DISCOVER) }, onTogglePlayback = onTogglePlayback, onQueue = onQueue
            )
        }
        Row(
            Modifier.widthIn(max = 490.dp).fillMaxWidth().selectableGroup()
                .padding(horizontal = 14.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            RootTab.entries.forEach { tab ->
                val selected = selectedTab == tab
                val tint = if (selected) colors.primary else colors.onSurfaceVariant
                val icon = when (tab) {
                    RootTab.DISCOVER -> Icons.Outlined.Explore
                    RootTab.LIBRARY -> Icons.Outlined.LibraryMusic
                    RootTab.PROFILE -> Icons.Outlined.Person
                }
                Box(
                    Modifier.weight(1f).heightIn(min = 48.dp).clip(CircleShape)
                        .selectable(selected, role = Role.Tab, onClick = { onSelectTab(tab) }),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        Modifier.clip(CircleShape)
                            .background(if (selected) lerp(colors.background, colors.primary, .13f) else colors.background)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(icon, null, Modifier.size(18.dp), tint = tint)
                        Text(tab.label, color = tint, fontSize = 12.sp, lineHeight = 16.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniPlayer(
    song: Song,
    simplifyChinese: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    progress: Float,
    onOpen: () -> Unit,
    onTogglePlayback: () -> Unit,
    onQueue: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.widthIn(max = 720.dp).fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 5.dp)
            .clip(RoundedCornerShape(20.dp)).background(lerp(colors.surface, colors.primary, .065f))
            .heightIn(min = 58.dp).padding(start = 7.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp))
                .clickable(role = Role.Button, onClickLabel = "打开播放器", onClick = onOpen),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlayerCover(song.artworkUri, null, Modifier.size(43.dp).clip(RoundedCornerShape(13.dp)))
            Column(Modifier.padding(horizontal = 11.dp)) {
                Text(song.displayTitle(simplifyChinese), color = colors.onSurface, fontSize = 14.sp,
                    lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(song.displayArtist(simplifyChinese), color = colors.onSurfaceVariant, fontSize = 11.sp,
                    lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        IconButton(onClick = onTogglePlayback) {
            val ring = Modifier.size(34.dp).clearAndSetSemantics { }
            if (isBuffering) {
                CircularProgressIndicator(ring, color = colors.primary, strokeWidth = 2.dp)
            } else if (!song.isLiveStream) {
                CircularProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = ring,
                    color = colors.primary, trackColor = colors.onSurface.copy(alpha = .15f), strokeWidth = 2.dp)
            }
            Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                if (isBuffering) "正在缓冲，切换播放" else if (isPlaying) "暂停" else "播放",
                modifier = Modifier.size(19.dp), tint = colors.onSurface)
        }
        IconButton(onClick = onQueue) {
            Icon(Icons.AutoMirrored.Rounded.QueueMusic, "播放队列", Modifier.size(21.dp), tint = colors.onSurfaceVariant)
        }
    }
}
