package triangled.secondchatting.client

import net.fabricmc.api.ClientModInitializer

object SecondChattingClient : ClientModInitializer {
    override fun onInitializeClient() {
        SecondChattingConfig.preload()
    }
}
