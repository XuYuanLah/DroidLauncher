package com.xuyuanlah.droidlauncher.ui.home

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.xuyuanlah.droidlauncher.data.QuickAction
import com.xuyuanlah.droidlauncher.data.QuickActionLogic
import com.xuyuanlah.droidlauncher.ui.theme.LocalLook

/** One search quick action as a single line of text: the verb in the accent color, then what it acts on. */
@Composable
fun QuickActionRow(action: QuickAction, onRun: (QuickAction) -> Unit, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    val (verb, rest) = when (action) {
        is QuickAction.Calc -> "=" to " ${action.result}"
        is QuickAction.Call -> "Call" to " ${action.number}"
        is QuickAction.Timer -> "Timer" to " ${QuickActionLogic.formatDuration(action.seconds)}"
        is QuickAction.WebSearch -> "Search the web" to " for “${action.query}”"
    }
    val clickLabel = when (action) {
        is QuickAction.Calc -> "Copy the result"
        is QuickAction.Call -> "Call"
        is QuickAction.Timer -> "Start the timer"
        is QuickAction.WebSearch -> "Search"
    }
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = look.accent)) { append(verb) }
            append(rest)
        },
        style = look.label.copy(textAlign = look.style.align.toTextAlign()),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .fillMaxWidth()
            .then(rememberPressClick(onClick = { onRun(action) }, onLongClick = null, onClickLabel = clickLabel))
            .heightIn(min = 48.dp)
            .padding(vertical = 10.dp),
    )
}
