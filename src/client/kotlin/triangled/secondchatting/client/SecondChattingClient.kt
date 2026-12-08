package triangled.secondchatting.client

import net.fabricmc.api.ClientModInitializer
import org.polyfrost.oneconfig.api.hud.v1.HudManager

object SecondChattingClient : ClientModInitializer {
    override fun onInitializeClient() {
        SecondChattingConfig.preload()
        HudManager.register(SecondChatHud())
    }
}
