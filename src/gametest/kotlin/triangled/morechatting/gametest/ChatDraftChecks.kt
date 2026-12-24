package triangled.morechatting.gametest

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext
import net.minecraft.client.gui.components.ChatComponent.ChatMethod
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.gui.screens.PauseScreen
import triangled.morechatting.client.MoreChattingConfig

internal fun checkChatDrafts(context: ClientGameTestContext) {
  val option = MoreChattingConfig.tree.getProp("disableChatDrafts")!!
  val enabled = MoreChattingConfig.tree.getProp("enabled")!!
  context.runOnClient<RuntimeException> { it.options.saveChatDrafts().set(false) }
  check(reopenedChat(context, "unsent") == "unsent") {
    "Minecraft keeps a draft when chat is interrupted, even with its own option off"
  }
  check(chatSurvivesWorldSwitch(context)) { "Minecraft reopens chat after a world switch" }
  context.runOnClient<RuntimeException> { option.setAs(true) }
  check(openChat(context) == "") { "a draft from before the option was turned on is dropped" }
  check(reopenedChat(context, "unsent") == "") { "an interrupted chat leaves no draft" }
  check(reopenedChat(context, "/unsent", ChatMethod.COMMAND) == "/") {
    "nor does an interrupted command"
  }
  check(!chatSurvivesWorldSwitch(context)) { "a world switch closes chat for good" }
  context.runOnClient<RuntimeException> { enabled.setAs(false) }
  check(reopenedChat(context, "unsent") == "unsent") { "drafts are back with the mod off" }
  context.runOnClient<RuntimeException> {
    enabled.setAs(true)
    option.setAs(false)
    it.gui.hud.chat.discardDraft()
  }
  context.setScreen { null }
}

/** What chat opens with after another screen replaced it while it held [text]. */
private fun reopenedChat(
  context: ClientGameTestContext,
  text: String,
  method: ChatMethod = ChatMethod.MESSAGE,
): String {
  context.setScreen { ChatScreen(text, false) }
  context.setScreen { PauseScreen(true) }
  return openChat(context, method)
}

/** Swaps screens as Minecraft does around its world loading screen. */
private fun chatSurvivesWorldSwitch(context: ClientGameTestContext): Boolean {
  context.setScreen { ChatScreen("unsent", false) }
  context.runOnClient<RuntimeException> { it.gui.hud.chat.preserveCurrentChatScreen() }
  context.setScreen { PauseScreen(true) }
  context.setScreen { null }
  return context.computeOnClient<Boolean, RuntimeException> { it.gui.screen() is ChatScreen }
}

private fun openChat(
  context: ClientGameTestContext,
  method: ChatMethod = ChatMethod.MESSAGE,
): String =
  context.computeOnClient<String, RuntimeException> {
    it.gui.hud.chat.openScreen(method, ::ChatScreen)
    (it.gui.screen() as ChatScreen).children().filterIsInstance<EditBox>().first().value
  }
