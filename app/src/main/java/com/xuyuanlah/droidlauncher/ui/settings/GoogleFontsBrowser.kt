package com.xuyuanlah.droidlauncher.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xuyuanlah.droidlauncher.data.FontCategory
import com.xuyuanlah.droidlauncher.data.FontIds
import com.xuyuanlah.droidlauncher.data.GoogleFont
import com.xuyuanlah.droidlauncher.data.GoogleFontsLogic
import com.xuyuanlah.droidlauncher.ui.home.HomeViewModel
import kotlinx.coroutines.launch

private enum class Download { Running, Failed }

/**
 * Browse, search and download Google Fonts. Each name is drawn in its own face from a tiny preview
 * font. A downloaded family joins "Your fonts" and every font picker, like an imported file.
 * With [onUse] (opened from a font picker), tapping a family downloads it if needed and uses it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoogleFontsBrowser(vm: HomeViewModel, onDismiss: () -> Unit, onUse: ((String) -> Unit)? = null) {
    val imported by vm.importedFonts.collectAsStateWithLifecycle()
    val catalog by produceState<List<GoogleFont>?>(null) { value = vm.googleFonts.catalog() }
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<FontCategory?>(null) }
    val downloads = remember { mutableStateMapOf<String, Download>() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    LaunchedEffect(query, category) { listState.scrollToItem(0) }

    fun act(font: GoogleFont) {
        val id = FontIds.fileId(GoogleFontsLogic.folderName(font.family))
        if (GoogleFontsLogic.folderName(font.family) in imported) {
            onUse?.invoke(id)
            return
        }
        if (downloads[font.family] == Download.Running) return
        downloads[font.family] = Download.Running
        scope.launch {
            val got = vm.downloadGoogleFont(font)
            if (got == null) {
                downloads[font.family] = Download.Failed
            } else {
                downloads.remove(font.family)
                onUse?.invoke(got)
            }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Google Fonts", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("Done") }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search ${catalog?.size ?: ""} families") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(selected = category == null, onClick = { category = null }, label = { Text("All") })
                    FontCategory.entries.forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = if (category == c) null else c }, label = { Text(c.label) })
                    }
                }
                val all = catalog
                val shown = remember(all, query, category) { all?.let { GoogleFontsLogic.search(it, query, category) } }
                AnimatedContent(
                    targetState = shown == null,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    modifier = Modifier.weight(1f),
                    label = "catalog",
                ) { loading ->
                    if (loading || shown == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    } else if (shown.isEmpty()) {
                        Box(Modifier.fillMaxSize().padding(top = 24.dp), contentAlignment = Alignment.TopCenter) {
                            Hint("No families match.")
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(shown, key = { it.family }) { font ->
                                FontRow(
                                    vm = vm,
                                    font = font,
                                    downloaded = GoogleFontsLogic.folderName(font.family) in imported,
                                    state = downloads[font.family],
                                    useLabel = if (onUse != null) "Use" else null,
                                    modifier = Modifier.animateItem(),
                                    onClick = { act(font) },
                                )
                            }
                        }
                    }
                }
                Hint("Previews and downloads come from Google Fonts. Fonts are free under open licenses.")
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun FontRow(
    vm: HomeViewModel,
    font: GoogleFont,
    downloaded: Boolean,
    state: Download?,
    useLabel: String?,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    // Starts in the default face and switches once the preview arrives; offline it simply stays.
    val preview by produceState<FontFamily?>(null, font.family) {
        value = vm.googleFonts.preview(font.family)?.let { FontFamily(it) }
    }
    Row(
        modifier.bubble(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                font.family,
                fontFamily = preview,
                fontSize = 22.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Subtitle(
                buildString {
                    append(font.category.label)
                    append(" · ")
                    append(if (font.weights.size == 1) "1 weight" else "${font.weights.size} weights")
                    if (state == Download.Failed) append(" · Couldn't download, tap to retry")
                },
            )
        }
        Spacer(Modifier.width(8.dp))
        when {
            state == Download.Running -> CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            downloaded -> Text(useLabel ?: "Downloaded ✓", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            else -> Text("Download", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}
