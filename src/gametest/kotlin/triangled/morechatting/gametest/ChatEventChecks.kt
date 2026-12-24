package triangled.morechatting.gametest

import java.util.function.Consumer
import net.kyori.adventure.text.Component as AdventureComponent
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.ChatComponent
import net.minecraft.network.chat.Component
import org.polyfrost.chatting.mixin.ChatComponentAccessor
import org.polyfrost.oneconfig.api.event.v1.EventManager
import org.polyfrost.oneconfig.api.event.v1.events.ChatEvent
import triangled.morechatting.client.CategoryChats

/** OneConfig announces each message once, however many chats show it. */
internal fun checkChatEvents(mc: Minecraft, alex: String) {
  val received = mutableListOf<String>()
  val handler =
    EventManager.register(
      ChatEvent.Receive::class.java,
      Consumer { event ->
        val text = event.fullyUnformattedMessage
        received += text
        if ("cancel" in text) event.cancelled = true
        if ("edit" in text) event.message = AdventureComponent.text("Alex edited")
      },
    )
  fun send(text: String) = mc.gui.hud.chat.addClientSystemMessage(Component.literal(text))
  fun texts(chat: ChatComponent) =
    (chat as ChatComponentAccessor).`chatting$getAllMessages`().map {
      it.content().string
    }
  try {
    val sent = listOf("Alex event", "[Party] Alex event", "[Shout] event", "Alex cancel", "edit")
    sent.forEach(::send)
    check(received == sent) { "listeners hear each message once, got $received" }
    for (chat in listOf(mc.gui.hud.chat, CategoryChats.chatOf(alex))) {
      check(texts(chat).none { "cancel" in it }) { "a cancelled message is in no chat" }
      check("Alex edited" in texts(chat)) { "an edited message is routed as edited" }
    }
  } finally {
    EventManager.INSTANCE.unregister(handler)
  }
}
