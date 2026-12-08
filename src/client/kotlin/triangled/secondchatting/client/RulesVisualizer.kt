@file:OptIn(ExperimentalDesignUiApi::class)

package triangled.secondchatting.client

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.unit.dp
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.components.rememberReorderState
import org.polyfrost.design.ui.components.reorderHandle
import org.polyfrost.design.ui.components.reorderItem
import org.polyfrost.design.ui.components.withItemMoved
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.oneconfig.api.config.v1.Property
import org.polyfrost.oneconfig.api.config.v1.TreeList
import org.polyfrost.oneconfig.api.config.v1.Visualizer

/**
 * Draws each rule as one row, pattern then server, on the config's own page; OneConfig's tree list
 * still holds, saves and loads the rules.
 */
class RulesVisualizer : Visualizer {
    @Composable
    override fun visualize(prop: Property<*>) {
        @Suppress("UNCHECKED_CAST") val list = TreeList.of(prop) as TreeList<Any?>
        // The entries themselves key the rows: the tree list keeps each one through moves
        var order by remember(list) { mutableStateOf(list.entries()) }
        DisposableEffect(list) {
            val listener = Runnable { order = list.entries() }
            list.addListener(listener)
            onDispose { list.removeListener(listener) }
        }
        val reorder =
            rememberReorderState(
                Orientation.Vertical,
                { from, to -> order.withItemMoved(from, to)?.let { order = it } },
                { if (order != list.entries()) list.replace(order) },
            )
        val handleColor = PolyTheme.current.textColorSecondary
        version // redraw when a field changes
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            order.forEachIndexed { index, entry ->
                val tree = list.treeOf(entry) ?: return@forEachIndexed
                @Suppress("UNCHECKED_CAST")
                val pattern = tree.getProp("pattern") as Property<String>
                @Suppress("UNCHECKED_CAST") val server = tree.getProp("server") as Property<String>
                key(entry) {
                    Row(
                        Modifier.fillMaxWidth().reorderItem(reorder, entry as Any, index, false),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            "dots-grid",
                            "Drag to reorder",
                            Modifier.size(16.dp)
                                .pointerHoverIcon(PointerIcon.Hand)
                                .reorderHandle(reorder, entry),
                            tint = handleColor,
                        )
                        TextField(
                            pattern.get().orEmpty(),
                            pattern::set,
                            Modifier.weight(2f),
                            placeholder = "Message regex, e.g. \\[Party\\] .*",
                        )
                        TextField(
                            server.get().orEmpty(),
                            server::set,
                            Modifier.weight(1f),
                            placeholder = "Server IP regex (any)",
                        )
                        TextButton(
                            "Delete",
                            { list.remove(list.indexOf(entry)) },
                            style = ControlStyle.Danger,
                            size = ControlSize.Compact,
                        )
                    }
                }
            }
            TextButton(
                "+ New pattern",
                { list.add() },
                Modifier.fillMaxWidth(),
                size = ControlSize.Compact,
                fillWidth = true,
            )
        }
    }

    companion object {
        /** Bumped on every field change, since property values are not Compose state. */
        var version by mutableIntStateOf(0)
    }
}
