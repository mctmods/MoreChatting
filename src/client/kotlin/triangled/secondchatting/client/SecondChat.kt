package triangled.secondchatting.client

import java.util.function.Supplier
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.ChatComponent

/** The second chat and the context its operations run in. */
object SecondChat {
    @JvmStatic val chat: ChatComponent by lazy { ChatComponent(Minecraft.getInstance()) }

    private var depth = 0

    @JvmStatic
    val active: Boolean
        get() = depth > 0

    @JvmStatic
    fun isMainChat(chat: Any): Boolean =
        !active && chat !== this.chat && chat === Minecraft.getInstance().gui.hud.chat

    @JvmStatic fun run(block: Runnable) = call { block.run() }

    @JvmStatic
    fun <T> call(block: Supplier<T>): T {
        depth++
        try {
            return block.get()
        } finally {
            depth--
        }
    }
}
