package triangled.morechatting.client

import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import org.polyfrost.oneconfig.api.hud.v1.HudManager

object MoreChattingClient : ClientModInitializer {
    override fun onInitializeClient() {
        CategoryChats.init()
        MoreChattingConfig.preload()
        HudManager.register(CategoryChatHud())
        // Chatting may load its tabs before or after this; rebuilding again covers both orders
        CategoryTabs.rebuild()
        ClientPlayConnectionEvents.JOIN.register { _, _, _ -> CategoryTabs.rebuild() }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> CategoryTabs.rebuild() }
    }
}
