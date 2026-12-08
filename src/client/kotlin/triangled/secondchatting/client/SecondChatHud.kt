package triangled.secondchatting.client

import kotlin.math.min
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import org.polyfrost.chatting.chat.ChatButtons
import org.polyfrost.chatting.chat.ChatDimensions
import org.polyfrost.chatting.hud.ChatWindowHud
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import org.polyfrost.oneconfig.api.hud.v1.LegacyHud

/**
 * Only a frame: Chatting draws the second chat itself, scaled and moved into this frame while
 * [SecondChat] answers Chatting's ChatWindowHud queries with this HUD.
 */
class SecondChatHud :
    LegacyHud(id = "second_chat.json", title = "Second Chat", category = Category.INFO) {

    init {
        instance = this
    }

    // Mirrors the main chat window so both use Chatting's chat width, height and chat scale
    override val width: Float
        get() = ChatWindowHud.instance?.width ?: 320f

    override val height: Float
        get() = ChatWindowHud.instance?.height ?: 90f

    override fun update(): Boolean = false

    override fun hasBackground() = false

    override val previewsBehindMenu: Boolean
        get() = false

    override fun multipleInstancesAllowed() = false

    override fun deletable() = false

    override fun showByDefault() = true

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
    }

    companion object {
        private const val BOTTOM_MARGIN = 40

        @JvmStatic
        var instance: SecondChatHud? = null
            private set

        @JvmStatic fun placed(): SecondChatHud? = instance?.takeIf { it.isReal && !it.hidden }

        @JvmStatic fun isEditing(): Boolean = placed()?.let(HudManager::isPreviewing) == true

        // Same rules ChatWindowHud.shouldHideForVisibility applies to the main chat
        @JvmStatic
        fun shouldHide(chatFocused: Boolean): Boolean {
            val hud = placed() ?: return true
            if (HudManager.isPreviewing(hud)) return false
            if (HudManager.isDebugScreenVisible && !hud.showInF3) return true
            if (HudManager.isTabListVisible && !hud.showInTab) return true
            return HudManager.isGuiScreenOpen && !chatFocused && !hud.showInScreens
        }

        /** Over the chat as drawn: taller while chat is open, plus Chatting's line buttons. */
        @JvmStatic
        fun isMouseOver(): Boolean {
            val hud = placed() ?: return false
            val mc = Minecraft.getInstance()
            val x = mc.mouseHandler.getScaledXPos(mc.window)
            val y = mc.mouseHandler.getScaledYPos(mc.window)
            val bottom = hud.frameY + hud.scaledHeight
            var top = hud.frameY
            var right = hud.frameX + hud.scaledWidth
            if (SecondChat.chat.isChatFocused) {
                val chatScale = mc.options.chatScale().get().toFloat()
                val focused =
                    min(ChatDimensions.height(true) * chatScale, mc.window.guiScaledHeight - 40f)
                top = bottom - focused * hud.frameScale
                right += ChatButtons.perLineButtonsWidth() * chatScale * hud.frameScale
            }
            return x >= hud.frameX && x < right && y >= top && y < bottom
        }
    }
}
