package com.fizzflow.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fizzflow.music.model.Song
import com.fizzflow.music.ui.RootTab
import com.fizzflow.music.ui.theme.FizzTextMuted
import com.fizzflow.music.ui.theme.FizzTextPrimary
import com.fizzflow.music.ui.theme.FizzTextSecondary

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
        HorizontalDivider(color = colors.outlineVariant)
        if (selectedTab != RootTab.DISCOVER && song != null) {
            Column(Modifier.widthIn(max = 840.dp).fillMaxWidth().background(colors.surface)) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        Modifier.weight(1f).heightIn(min = 52.dp)
                            .clickable(onClickLabel = "打开播放器") { onSelectTab(RootTab.DISCOVER) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlayerCover(song.artworkUri, null, Modifier.size(40.dp).clip(RoundedCornerShape(5.dp)))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(song.displayTitle(simplifyChinese), color = FizzTextPrimary, fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(song.displayArtist(simplifyChinese), color = FizzTextSecondary, fontSize = 12.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    IconButton(onClick = onTogglePlayback) {
                        if (isBuffering) {
                            CircularProgressIndicator(Modifier.size(34.dp), color = colors.primary, strokeWidth = 2.dp)
                        }
                        Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            if (isBuffering) "正在缓冲，切换播放" else if (isPlaying) "暂停" else "播放",
                            tint = FizzTextPrimary)
                    }
                    IconButton(onClick = onQueue) {
                        Icon(Icons.AutoMirrored.Rounded.QueueMusic, "播放队列", tint = FizzTextSecondary)
                    }
                }
                if (!song.isLiveStream) {
                    Spacer(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(2.dp).background(colors.primary))
                }
            }
        }
        Row(Modifier.widthIn(max = 560.dp).fillMaxWidth().selectableGroup()) {
            RootTab.entries.forEach { tab ->
                val selected = selectedTab == tab
                val tint = if (selected) colors.primary else FizzTextMuted
                val icon = when (tab) {
                    RootTab.DISCOVER -> Icons.Outlined.Album
                    RootTab.LIBRARY -> Icons.Outlined.LibraryMusic
                    RootTab.PROFILE -> Icons.Outlined.Person
                }
                Column(
                    Modifier.weight(1f).heightIn(min = 59.dp)
                        .selectable(selected = selected, role = Role.Tab, onClick = { onSelectTab(tab) })
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(icon, null, tint = tint, modifier = Modifier.size(23.dp))
                    Text(tab.label, color = tint, fontSize = 11.sp, lineHeight = 15.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}
