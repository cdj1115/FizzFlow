package com.fizzflow.music.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fizzflow.music.data.lyrics.OnlineLyricCandidate
import com.fizzflow.music.model.LrcParser
import com.fizzflow.music.model.LyricLine
import com.fizzflow.music.model.formatDuration
import com.fizzflow.music.ui.theme.FizzGlassBorder
import com.fizzflow.music.ui.theme.FizzTextMuted
import com.fizzflow.music.ui.theme.FizzTextPrimary
import com.fizzflow.music.ui.theme.FizzTextSecondary
import com.fizzflow.music.util.ChineseTextNormalizer

/**
 * 旗舰级柔光渐隐滚动歌词视图：
 * - 顶部与底部边缘自然柔光渐隐（Apple Music / 汽水风格）
 * - 当前演唱句平滑缩放高亮，支持点击任意同步句直接跳转播放进度
 * - 底部提供「搜歌词 / 换词」悬浮按钮，任何歌曲都能一键在线检索 LRCLIB 并永久绑定
 */
@Composable
fun LyricsView(
    lyrics: List<LyricLine>,
    lyricsSourceLabel: String?,
    isLoadingLyrics: Boolean,
    positionMs: Long,
    lyricOffsetMs: Long = 0L,
    simplifyChinese: Boolean,
    accentColor: Color,
    onSeekTo: (Long) -> Unit,
    onAdjustLyricOffset: (Long) -> Unit = {},
    onToggleSimplifyChinese: () -> Unit,
    onOpenLyricsSearch: () -> Unit,
    onExitLyrics: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(onClick = onExitLyrics)
    ) {
        when {
            isLoadingLyrics -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(color = accentColor, modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("正在智能匹配在线同步歌词...", color = FizzTextSecondary, fontSize = 13.sp)
                }
            }

            lyrics.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = null,
                        tint = accentColor.copy(alpha = 0.75f),
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "暂未自动匹配到该曲歌词",
                        color = FizzTextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "可点击下方在线搜词绑定（绑定后永久缓存），或在本地音频同目录放置 .lrc 文件",
                        color = FizzTextMuted,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = onOpenLyricsSearch,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = Color(0xFF041014)
                        ),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("在线搜索并绑定歌词", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }

            else -> {
                val effectivePosMs = (positionMs + lyricOffsetMs).coerceAtLeast(0L)
                val hasTimedLyrics = remember(lyrics) { lyrics.any { it.isTimed } }
                val activeIndex = remember(lyrics, effectivePosMs) {
                    LrcParser.findActiveIndex(lyrics, effectivePosMs)
                }
                val listState = rememberLazyListState()

                // 全曲同步模式按时间轴滚动；30 秒精华副歌模式首次展开自动定位到中段副歌区
                LaunchedEffect(activeIndex, lyrics) {
                    if (activeIndex >= 0) {
                        val target = (activeIndex - 2).coerceAtLeast(0)
                        listState.animateScrollToItem(target)
                    } else if (lyrics.size >= 6 && listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0) {
                        val chorusTarget = (lyrics.size / 3 - 1).coerceAtLeast(0)
                        listState.scrollToItem(chorusTarget)
                    }
                }

                // 纵向分层布局：歌词滚动区独占上方 weight(1f)，底部工具胶囊独立占位，彻底消除文字与胶囊重叠
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0.0f to Color.Transparent,
                                        0.12f to Color.Black,
                                        0.87f to Color.Black,
                                        1.0f to Color.Transparent
                                    ),
                                    blendMode = BlendMode.DstIn
                                )
                            },
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 54.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        itemsIndexed(lyrics) { index, line ->
                            val isActive = index == activeIndex
                            val scale by animateFloatAsState(
                                targetValue = if (isActive) 1.07f else 0.96f,
                                animationSpec = tween(240),
                                label = "lyricScale"
                            )
                            val color by animateColorAsState(
                                targetValue = when {
                                    isActive -> FizzTextPrimary
                                    !line.isTimed -> FizzTextPrimary.copy(alpha = 0.78f)
                                    else -> Color.White.copy(alpha = 0.40f)
                                },
                                animationSpec = tween(260),
                                label = "lyricColor"
                            )
                            val renderedText = remember(line.text, simplifyChinese) {
                                ChineseTextNormalizer.normalizeIfEnabled(line.text, simplifyChinese)
                            }

                            Text(
                                text = renderedText,
                                color = color,
                                fontSize = if (isActive) 21.sp else 16.sp,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                lineHeight = if (isActive) 31.sp else 24.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                    }
                                    .clickable {
                                        if (line.isTimed) {
                                            onSeekTo((line.timeMs - lyricOffsetMs).coerceAtLeast(0L))
                                        } else {
                                            onExitLyrics()
                                        }
                                    }
                                    .padding(vertical = 2.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // 底部独立操作胶囊：歌词来源 + ±0.5s 时间轴微调 + 实时「简体/原繁」切换 + 「换歌词」
                    Row(
                        modifier = Modifier
                            .padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xBD0A0F18))
                            .border(1.dp, FizzGlassBorder, RoundedCornerShape(16.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (hasTimedLyrics) {
                            Text(
                                text = "-0.5s",
                                color = FizzTextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable { onAdjustLyricOffset(-500L) }
                            )
                            if (lyricOffsetMs != 0L) {
                                Text(
                                    text = " ${if (lyricOffsetMs > 0) "+" else ""}${"%.1f".format(lyricOffsetMs / 1000.0)}s ",
                                    color = accentColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable { onAdjustLyricOffset(0L) }
                                )
                            } else {
                                Text(
                                    text = " · ",
                                    color = FizzTextMuted.copy(alpha = 0.6f),
                                    fontSize = 11.sp
                                )
                            }
                            Text(
                                text = "+0.5s",
                                color = FizzTextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable { onAdjustLyricOffset(500L) }
                            )
                            Text(
                                text = "  ·  ",
                                color = FizzTextMuted.copy(alpha = 0.6f),
                                fontSize = 11.sp
                            )
                        } else {
                            Text(
                                text = lyricsSourceLabel ?: "歌词",
                                color = FizzTextMuted,
                                fontSize = 11.sp
                            )
                            Text(
                                text = "  ·  ",
                                color = FizzTextMuted.copy(alpha = 0.6f),
                                fontSize = 11.sp
                            )
                        }
                        Text(
                            text = if (simplifyChinese) "简体" else "原繁",
                            color = accentColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable(onClick = onToggleSimplifyChinese)
                        )
                        Text(
                            text = "  ·  ",
                            color = FizzTextMuted.copy(alpha = 0.6f),
                            fontSize = 11.sp
                        )
                        Text(
                            text = "换歌词",
                            color = accentColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable(onClick = onOpenLyricsSearch)
                        )
                    }
                }
            }
        }
    }
}

/**
 * 在线搜歌词并绑定抽屉（实时查询 LRCLIB 开源词库，支持同步/纯文本识别与一键永久缓存）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsSearchSheet(
    initialQuery: String,
    results: List<OnlineLyricCandidate>,
    isSearching: Boolean,
    simplifyChinese: Boolean = true,
    accentColor: Color,
    onSearch: (String) -> Unit,
    onSelectCandidate: (OnlineLyricCandidate) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }

    LaunchedEffect(initialQuery) {
        if (initialQuery.isNotBlank()) {
            onSearch(initialQuery)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E141D),
        contentColor = FizzTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 30.dp)
        ) {
            Text("在线搜索并绑定歌词", style = MaterialTheme.typography.titleMedium, color = FizzTextPrimary)
            Text("输入歌名或歌手，点选后将永久缓存给当前歌曲", color = FizzTextMuted, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("例如：秒针 / Payback / 小幸运") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { onSearch(query) },
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color(0xFF041014)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(52.dp)
                ) {
                    Text("搜索", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (isSearching) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = accentColor, modifier = Modifier.size(26.dp))
                }
            } else if (results.isEmpty()) {
                Text(
                    text = "暂无搜索结果，试着删掉歌名里的 Remix / 括号后缀再搜一次",
                    color = FizzTextMuted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 28.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(results, key = { it.id }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x16FFFFFF))
                                .border(1.dp, FizzGlassBorder, RoundedCornerShape(14.dp))
                                .clickable {
                                    onSelectCandidate(item)
                                    onDismiss()
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = ChineseTextNormalizer.normalizeIfEnabled(item.trackName, simplifyChinese),
                                        color = FizzTextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (item.hasSynced) accentColor.copy(alpha = 0.22f) else Color(0x22FFFFFF))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = if (item.hasSynced) "同步 LRC" else "纯文本",
                                            color = if (item.hasSynced) accentColor else FizzTextMuted,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "${ChineseTextNormalizer.normalizeIfEnabled(item.artistName, simplifyChinese)} · ${formatDuration(item.durationSec * 1000L)}",
                                    color = FizzTextMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("绑定", color = accentColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
