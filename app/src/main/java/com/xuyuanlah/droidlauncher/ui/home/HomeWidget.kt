package com.xuyuanlah.droidlauncher.ui.home

import android.os.Bundle
import android.util.SizeF
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.xuyuanlah.droidlauncher.data.WidgetRepository

/**
 * The home screen's one widget, below the favorites. Draws nothing when the widget is gone
 * (its app was uninstalled, or a restored backup named a widget from another phone).
 */
@Composable
fun HomeWidget(widgetId: Int, heightDp: Int, widgets: WidgetRepository, modifier: Modifier = Modifier) {
    val info = remember(widgetId) { widgets.info(widgetId) } ?: return
    val density = LocalDensity.current
    key(widgetId) {
        val holder = remember { arrayOfNulls<android.appwidget.AppWidgetHostView>(1) }
        AndroidView(
            factory = { context ->
                widgets.host.createView(context, widgetId, info).also { holder[0] = it }
            },
            modifier = modifier
                .fillMaxWidth()
                .height(heightDp.dp)
                .onSizeChanged { size ->
                    // Tells the widget the space it has, so it picks the right layout.
                    val w = with(density) { size.width.toDp().value }
                    val h = with(density) { size.height.toDp().value }
                    runCatching { holder[0]?.updateAppWidgetSize(Bundle(), listOf(SizeF(w, h))) }
                },
        )
    }
}
