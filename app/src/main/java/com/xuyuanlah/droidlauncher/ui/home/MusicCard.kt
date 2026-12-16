package com.xuyuanlah.droidlauncher.ui.home

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xuyuanlah.droidlauncher.data.LyricLine
import com.xuyuanlah.droidlauncher.data.Lyrics
import com.xuyuanlah.droidlauncher.data.LyricsLogic
import com.xuyuanlah.droidlauncher.data.LyricsState
import com.xuyuanlah.droidlauncher.data.MusicInfo
import com.xuyuanlah.droidlauncher.ui.theme.LocalLook
import kotlinx.coroutines.delay

private val CARD_SHAPE = RoundedCornerShape(22.dp)
private val ART_SHAPE = RoundedCornerShape(12.dp)

/**
 * The home screen music player: a card with the cover art blurred behind it, the cover, title and
 * artist, a progress bar you can tap to seek, the transport buttons, and synced lyrics when they are
 * turned on. Over cover art the text is white on a dark veil so it reads on any picture; without
 * art the card is a soft tint in the home text color.
 */
@Composable
fun MusicCard(track: MusicInfo, lyrics: LyricsState, controls: MusicControls, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    val style = look.style
    val art = remember(track.art) { track.art?.asImageBitmap() }
    val onArt = style.musicArt && art != null
    val text = if (onArt) Color.White else look.text
    val dim = text.copy(alpha = 0.72f)
    val title = look.label.copy(color = text, fontWeight = FontWeight.SemiBold)
    val small = look.info.copy(color = dim, fontSize = look.info.fontSize * 0.9f)

    // Ticks while playing so the progress bar and lyrics follow the song; idle when paused.
    val position by produceState(track.positionMs, track) {
        while (true) {
            value = LyricsLogic.position(
                track.positionMs, track.positionAtMs, track.speed, track.playing,
                SystemClock.elapsedRealtime(), track.durationMs,
            )
            if (!track.playing) break
            delay(200)
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp)
            .clip(CARD_SHAPE),
    ) {
        if (onArt && art != null) {
            // A new song's cover blends over the old one rather than cutting.
            Crossfade(art, animationSpec = tween(500), modifier = Modifier.matchParentSize(), label = "art") { picture ->
                Image(
                    bitmap = picture,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().blur(36.dp),
                )
            }
            Box(
                Modifier
                    .matchParentSize()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Black.copy(alpha = 0.6f)))),
            )
        } else {
            Box(Modifier.matchParentSize().background(look.text.copy(alpha = 0.08f)))
        }

        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (art != null) {
                    Crossfade(art, animationSpec = tween(400), label = "cover") { picture ->
                        Image(
                            bitmap = picture,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(ART_SHAPE)
                                .then(rememberPressClick(controls.onOpen))
                                // The title next to it opens the player too; one stop for screen readers.
                                .semantics { hideFromAccessibility() },
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                }
                // Title and artist fade over to the next song's together.
                val sub = listOf(track.artist, track.album).filter { it.isNotBlank() }.joinToString("  ·  ")
                Crossfade(track.title to sub, animationSpec = tween(350), modifier = Modifier.weight(1f), label = "song") { (name, line) ->
                    Column(rememberPressClick(controls.onOpen, onClickLabel = "Open the player")) {
                        Text(name, style = title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (line.isNotEmpty()) Text(line, style = small, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            if (style.musicProgress && track.durationMs > 0) {
                Spacer(Modifier.height(12.dp))
                val seek: ((Float) -> Unit)? = if (track.canSeek) {
                    { f -> controls.onSeek((f * track.durationMs).toLong()) }
                } else {
                    null
                }
                ProgressBar(
                    fraction = position.toFloat() / track.durationMs,
                    color = text,
                    onSeek = seek,
                    spoken = "${LyricsLogic.clock(position)} of ${LyricsLogic.clock(track.durationMs)}",
                )
                Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Text(LyricsLogic.clock(position), style = small.copy(fontSize = small.fontSize * 0.85f))
                    Spacer(Modifier.weight(1f))
                    Text(LyricsLogic.clock(track.durationMs), style = small.copy(fontSize = small.fontSize * 0.85f))
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val glyph = look.info.copy(color = text, fontSize = look.info.fontSize * 1.35f)
                // U+FE0E asks for text glyphs so the buttons match the font instead of color emoji.
                TransportButton("⏮︎", "Previous", glyph, controls.onPrevious)
                PlayButton(track.playing, fill = text, controls.onPlayPause)
                TransportButton("⏭︎", "Next", glyph, controls.onNext)
            }

            if (style.musicLyrics) {
                LyricsArea(lyrics, position, text, dim, controls)
            }
        }
    }
}

/** Thin rounded bar; tapping it seeks when the player allows. */
@Composable
private fun ProgressBar(fraction: Float, color: Color, onSeek: ((Float) -> Unit)?, spoken: String) {
    val shown by animateFloatAsState(fraction.coerceIn(0f, 1f), label = "progress")
    val currentSeek by rememberUpdatedState(onSeek)
    Box(
        Modifier
            .fillMaxWidth()
            .height(16.dp)
            // A slider for screen readers: reads "1:02 of 3:45" and, when the player allows, moves by swipes.
            .semantics {
                contentDescription = "Song position"
                stateDescription = spoken
                progressBarRangeInfo = ProgressBarRangeInfo(fraction.coerceIn(0f, 1f), 0f..1f)
                if (onSeek != null) {
                    setProgress { f ->
                        onSeek(f.coerceIn(0f, 1f))
                        true
                    }
                }
            }
            .then(
                if (onSeek != null) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures { offset -> currentSeek?.invoke((offset.x / size.width).coerceIn(0f, 1f)) }
                    }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(color.copy(alpha = 0.25f)))
        Box(Modifier.fillMaxWidth(shown).height(4.dp).clip(CircleShape).background(color))
    }
}

@Composable
private fun TransportButton(symbol: String, label: String, style: TextStyle, onClick: () -> Unit) {
    Box(
        Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        // The glyph is drawn only; the label is read.
        Text(text = symbol, style = style, modifier = Modifier.clearAndSetSemantics { })
    }
}

/** Round play or pause button, filled in the card's text color. */
@Composable
private fun PlayButton(playing: Boolean, fill: Color, onClick: () -> Unit) {
    val look = LocalLook.current
    val label = if (playing) "Pause" else "Play"
    val glyphColor = if (fill.luminanceIsLight()) Color.Black else Color.White
    Box(
        rememberPressClick(onClick)
            .size(48.dp)
            .clip(CircleShape)
            .background(fill)
            .semantics {
                contentDescription = label
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(playing, animationSpec = tween(180), label = "play") { isPlaying ->
            Text(
                text = if (isPlaying) "⏸︎" else "▶︎",
                style = look.info.copy(color = glyphColor, fontSize = look.info.fontSize * 1.25f),
                // The glyph is drawn only; the label is read.
                modifier = Modifier.clearAndSetSemantics { },
            )
        }
    }
}

private fun Color.luminanceIsLight(): Boolean = (0.2126f * red + 0.7152f * green + 0.0722f * blue) > 0.5f

/** Three lines of synced lyrics around the current one; tap for the full lyrics. */
@Composable
private fun LyricsArea(state: LyricsState, position: Long, text: Color, dim: Color, controls: MusicControls) {
    val look = LocalLook.current
    var full by remember { mutableStateOf(false) }
    val line = look.lyrics.copy(color = text, textAlign = TextAlign.Center)
    val faint = look.lyrics.copy(
        color = dim.copy(alpha = 0.55f),
        fontSize = look.lyrics.fontSize * 0.9f,
        fontWeight = FontWeight.Normal,
        textAlign = TextAlign.Center,
    )

    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = state is LyricsState.Ready, onClickLabel = "Show all lyrics") { full = true }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (state) {
            LyricsState.Off -> Unit
            LyricsState.Loading -> Text("Finding lyrics…", style = faint)
            LyricsState.Missing -> Text("No lyrics found for this song", style = faint)
            is LyricsState.Ready -> {
                val words = state.lyrics
                when {
                    words.synced.isNotEmpty() -> {
                        val index = LyricsLogic.indexAt(words.synced, position)
                        AnimatedContent(
                            targetState = index,
                            transitionSpec = {
                                (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut())
                            },
                            label = "lyrics",
                        ) { i ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(words.synced.getOrNull(i - 1)?.text.orEmpty(), style = faint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    words.synced.getOrNull(i)?.text?.ifBlank { "♪" } ?: "♪",
                                    style = line,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(vertical = 2.dp),
                                )
                                Text(words.synced.getOrNull(i + 1)?.text.orEmpty(), style = faint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    words.instrumental -> Text("♪ Instrumental", style = faint)
                    else -> Text("Lyrics (not synced) · tap to read", style = faint)
                }
            }
        }
    }

    if (full && state is LyricsState.Ready) {
        FullLyrics(state.lyrics, position, onSeek = controls.onSeek, onDismiss = { full = false })
    }
}

/** Every line, the current one highlighted and kept in view; tapping a synced line seeks to it. */
@Composable
private fun FullLyrics(lyrics: Lyrics, position: Long, onSeek: (Long) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Lyrics") },
        text = {
            if (lyrics.synced.isNotEmpty()) {
                SyncedList(lyrics.synced, position, onSeek)
            } else {
                Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                    Text(lyrics.plain ?: "Instrumental", fontFamily = LocalLook.current.lyrics.fontFamily)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun SyncedList(lines: List<LyricLine>, position: Long, onSeek: (Long) -> Unit) {
    val current = LyricsLogic.indexAt(lines, position)
    val listState = rememberLazyListState()
    LaunchedEffect(current) {
        if (current >= 0) listState.animateScrollToItem((current - 2).coerceAtLeast(0))
    }
    LazyColumn(state = listState, modifier = Modifier.heightIn(max = 460.dp)) {
        itemsIndexed(lines) { i, line ->
            Text(
                line.text.ifBlank { "♪" },
                fontFamily = LocalLook.current.lyrics.fontFamily,
                fontWeight = if (i == current) FontWeight.Bold else FontWeight.Normal,
                color = LocalContentColor.current.copy(alpha = if (i == current) 1f else 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = "Play from this line") { onSeek(line.timeMs) }
                    .heightIn(min = 48.dp)
                    .wrapContentHeight(Alignment.CenterVertically)
                    .padding(vertical = 6.dp),
            )
        }
    }
}
