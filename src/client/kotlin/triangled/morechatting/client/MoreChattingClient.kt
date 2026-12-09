package triangled.morechatting.client

import net.fabricmc.api.ClientModInitializer
import org.polyfrost.oneconfig.api.hud.v1.HudManager

object MoreChattingClient : ClientModInitializer {
    override fun onInitializeClient() {
        MoreChattingConfig.preload()
        HudManager.register(SecondChatHud())
    }
}
