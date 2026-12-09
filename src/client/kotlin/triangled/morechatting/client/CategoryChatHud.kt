@file:OptIn(ExperimentalDesignUiApi::class)

package triangled.morechatting.client

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.math.min
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import org.polyfrost.chatting.chat.ChatButtons
import org.polyfrost.chatting.chat.ChatDimensions
import org.polyfrost.chatting.hud.ChatWindowHud
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.MultiSelect
import org.polyfrost.oneconfig.api.config.v1.MetaKeys
import org.polyfrost.oneconfig.api.config.v1.Property
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.config.v1.Visualizer
import org.polyfrost.oneconfig.api.config.v1.annotations.Text
import org.polyfrost.oneconfig.api.config.v1.set
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import org.polyfrost.oneconfig.api.hud.v1.LegacyHud

/**
 * Only a frame, one per placed chat: Chatting draws the chat of [chatKey] itself, scaled and moved
 * into this frame while [CategoryChats] answers Chatting's ChatWindowHud queries with this HUD.
 */
class CategoryChatHud :
    LegacyHud(id = "category_chat.json", title = "Chat Category", category = Category.INFO) {

    // Not named category, which Hud already uses. Comma-separated category ids.
    @field:Text(title = "Categories", description = "Categories this chat shows")
    var chatCategory: String = ""

    val categoryIds: List<String>
        get() = MoreChattingConfig.resolveCategoryIds(chatCategory)

    /** HUDs showing the same categories share one chat. */
    val chatKey: String
        get() = categoryIds.sorted().joinToString(SEPARATOR)

    override fun addCallbacks(tree: Tree) {
        tree.getProp("chatCategory")?.set(MetaKeys.VISUALIZER, CategoryPicker())
    }

    // Mirrors the main chat window so all chats use Chatting's chat width, height and chat scale
    override val width: Float
        get() = ChatWindowHud.instance?.width ?: 320f

    override val height: Float
        get() = ChatWindowHud.instance?.height ?: 90f

    override fun update(): Boolean = false

    override fun shouldShow() = MoreChattingConfig.enabled

    override fun hasBackground() = false

    override val previewsBehindMenu: Boolean
        get() = false

    override fun multipleInstancesAllowed() = true

    // The first default category is ALL, which only filters as a tab and has no chat to show
    override fun showByDefault() = false

    // In OneConfig's HUD space, which need not match Minecraft's GUI scale
    override fun defaultPosition(): Pair<Float, Float> =
        (HudManager.guiScreenWidth - scaledWidth) to
            (HudManager.guiScreenHeight - BOTTOM_MARGIN - scaledHeight)

    override fun render(mcCtx: GuiGraphicsExtractor) {
        if (!HudManager.isPreviewing(this)) return
        val w = width.toInt()
        val h = height.toInt()
        mcCtx.fill(0, 0, w, h, 0x40000000)
        val border = 0x80FFFFFF.toInt()
        mcCtx.fill(0, 0, w, 1, border)
        mcCtx.fill(0, h - 1, w, h, border)
        mcCtx.fill(0, 0, 1, h, border)
        mcCtx.fill(w - 1, 0, w, h, border)
        val name =
            categoryIds
                .mapNotNull { MoreChattingConfig.category(it)?.label }
                .ifEmpty { listOf("No category") }
                .joinToString(", ")
        mcCtx.text(Minecraft.getInstance().font, name, 4, 4, 0xFFFFFFFF.toInt(), true)
    }

    val isEditing: Boolean
        get() = HudManager.isPreviewing(this)

    // Same rules ChatWindowHud.shouldHideForVisibility applies to the main chat
    fun shouldHide(chatFocused: Boolean): Boolean {
        if (isEditing) return false
        if (HudManager.isDebugScreenVisible && !showInF3) return true
        if (HudManager.isTabListVisible && !showInTab) return true
        return HudManager.isGuiScreenOpen && !chatFocused && !showInScreens
    }

    /** Over the chat as drawn: taller while chat is open, plus Chatting's line buttons. */
    fun isMouseOver(): Boolean {
        val mc = Minecraft.getInstance()
        val x = mc.mouseHandler.getScaledXPos(mc.window)
        val y = mc.mouseHandler.getScaledYPos(mc.window)
        val bottom = frameY + scaledHeight
        var top = frameY
        var right = frameX + scaledWidth
        if (CategoryChats.chatOf(chatKey).isChatFocused) {
            val chatScale = mc.options.chatScale().get().toFloat()
            val focused =
                min(ChatDimensions.height(true) * chatScale, mc.window.guiScaledHeight - 40f)
            top = bottom - focused * frameScale
            right += ChatButtons.perLineButtonsWidth() * chatScale * frameScale
        }
        return x >= frameX && x < right && y >= top && y < bottom
    }

    companion object {
        private const val BOTTOM_MARGIN = 40
        const val SEPARATOR = ","

        /** Placed, shown HUDs with a category that applies here, in drawing order. */
        @JvmStatic
        fun placedAll(): List<CategoryChatHud> =
            HudManager.instances().filterIsInstance<CategoryChatHud>().filter {
                it.isReal && !it.hidden && it.categoryIds.any(CategoryTabs::isActive)
            }

        /** The topmost placed chat under the mouse. */
        @JvmStatic fun hovered(): CategoryChatHud? = placedAll().lastOrNull { it.isMouseOver() }
    }
}

/** Picks categories by id, listed by name; categories change at runtime, so no fixed options. */
private class CategoryPicker : Visualizer {
    @Composable
    override fun visualize(prop: Property<*>) {
        @Suppress("UNCHECKED_CAST") val picked = prop as Property<String>
        MoreChattingConfig.version // follow renames, additions and deletions
        val categories = MoreChattingConfig.categories
        var value by remember(picked) { mutableStateOf(picked.get().orEmpty()) }
        MultiSelect(
            MoreChattingConfig.resolveCategoryIds(value).toSet(),
            categories.map { it.id },
            { ids ->
                // At least one: an empty choice would silently fall back to the first category
                if (ids.isNotEmpty()) {
                    value =
                        categories
                            .map { it.id }
                            .filter { it in ids }
                            .joinToString(CategoryChatHud.SEPARATOR)
                    picked.set(value)
                }
            },
            label = { id -> categories.find { it.id == id }?.label.orEmpty() },
        )
    }
}
