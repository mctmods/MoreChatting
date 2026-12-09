@file:OptIn(ExperimentalDesignUiApi::class)

package triangled.morechatting.client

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.unit.dp
import java.util.concurrent.atomic.AtomicInteger
import java.util.function.Predicate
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
import org.polyfrost.oneconfig.api.config.v1.Visualizer

/** One category's rules, one regular expression per row. */
class RulesVisualizer : Visualizer {
    @Composable
    override fun visualize(prop: Property<*>) {
        @Suppress("UNCHECKED_CAST") val rulesProp = prop as Property<Array<String>>
        val nextKey = remember(rulesProp) { AtomicInteger() }
        fun keyed(raws: List<String>) = raws.map { ListRow(nextKey.getAndIncrement(), it) }
        var rows by
            remember(rulesProp) { mutableStateOf(keyed(rulesProp.get().orEmpty().toList())) }
        DisposableEffect(rulesProp) {
            val listener =
                Predicate<Array<String>> { values ->
                    if (values.orEmpty().toList() != rows.map { it.raw })
                        rows = keyed(values.orEmpty().toList())
                    false
                }
            rulesProp.addCallback(listener)
            onDispose { rulesProp.removeCallback(listener) }
        }
        fun set(list: List<ListRow>) {
            rows = list
            rulesProp.set(list.map { it.raw }.toTypedArray())
        }
        // A drag moves the rows on screen and saves the order once let go, as OneConfig's own lists
        // do
        val reorder =
            rememberReorderState(
                Orientation.Vertical,
                { from, to -> rows.withItemMoved(from, to)?.let { rows = it } },
                { if (rows.map { it.raw } != rulesProp.get().orEmpty().toList()) set(rows) },
            )
        val handleColor = PolyTheme.current.textColorSecondary
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            rows.forEachIndexed { index, row ->
                key(row.key) {
                    Row(
                        Modifier.fillMaxWidth().reorderItem(reorder, row.key, index, false),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            "dots-grid",
                            "Drag to reorder",
                            Modifier.size(16.dp)
                                .pointerHoverIcon(PointerIcon.Hand)
                                .reorderHandle(reorder, row.key),
                            tint = handleColor,
                        )
                        TextField(
                            row.raw,
                            { value ->
                                set(
                                    rows.toMutableList().apply {
                                        this[index] = row.copy(raw = value)
                                    }
                                )
                            },
                            Modifier.weight(1f),
                            placeholder = "Message regex, e.g. \\[Party\\] .*",
                        )
                        TextButton(
                            "Delete",
                            { set(rows.filterIndexed { i, _ -> i != index }) },
                            style = ControlStyle.Danger,
                            size = ControlSize.Compact,
                        )
                    }
                }
            }
            TextButton(
                "+ New rule",
                { set(rows + keyed(listOf(""))) },
                Modifier.fillMaxWidth(),
                size = ControlSize.Compact,
                fillWidth = true,
            )
        }
    }
}

/** One row of the list; [key] follows it through moves, since two rows may hold the same rule. */
private data class ListRow(val key: Int, val raw: String)
