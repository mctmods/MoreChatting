package triangled.secondchatting.client

import java.util.function.Supplier
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.ChatComponent
import org.polyfrost.chatting.chat.ChatScrolling
import org.polyfrost.chatting.chat.SmoothChat

/**
 * The second chat and the context its operations run in. Chatting keeps its HUD transform, scroll
 * animation and new-message slide in singletons that assume one chat, so while [active] the mixins
 * point those singletons, and `Hud.getChat()`, at the second chat.
 */
object SecondChat {
    @JvmStatic val chat: ChatComponent by lazy { ChatComponent(Minecraft.getInstance()) }

    private var depth = 0

    private var mainScrolling: Any? = null
    private var mainSmooth: Any? = null
    private var secondScrolling: Any? = null
    private var secondSmooth: Any? = null

    @JvmStatic
    val active: Boolean
        get() = depth > 0

    @JvmStatic
    fun isMainChat(chat: Any): Boolean =
        !active && chat !== this.chat && chat === Minecraft.getInstance().gui.hud.chat

    @JvmStatic fun run(block: Runnable) = call { block.run() }

    @JvmStatic
    fun <T> call(block: Supplier<T>): T {
        enter()
        try {
            return block.get()
        } finally {
            exit()
        }
    }

    private fun scrolling() = (ChatScrolling as Any) as ChattingState

    private fun smooth() = (SmoothChat as Any) as ChattingState

    private fun enter() {
        if (depth++ > 0) return
        mainScrolling = scrolling().`secondchatting$capture`()
        mainSmooth = smooth().`secondchatting$capture`()
        scrolling().`secondchatting$restore`(secondScrolling)
        smooth().`secondchatting$restore`(secondSmooth)
    }

    private fun exit() {
        if (--depth > 0) return
        secondScrolling = scrolling().`secondchatting$capture`()
        secondSmooth = smooth().`secondchatting$capture`()
        scrolling().`secondchatting$restore`(mainScrolling)
        smooth().`secondchatting$restore`(mainSmooth)
    }
}
