@file:OptIn(org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi::class)

package triangled.secondchatting.gametest

import com.mojang.blaze3d.platform.InputConstants
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.ChatComponent
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.network.chat.Component
import org.polyfrost.chatting.Chatting
import org.polyfrost.chatting.chat.ChatSearch
import org.polyfrost.chatting.chat.ChatTabs
import org.polyfrost.chatting.config.ChattingConfig
import org.polyfrost.chatting.hud.ChatWindowHud
import org.polyfrost.chatting.mixin.ChatComponentAccessor
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.oneconfig.api.config.v1.TreeList
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import org.polyfrost.oneconfig.api.ui.v1.OneConfigUI
import org.polyfrost.oneconfig.api.ui.v1.page.OneConfigDestination
import org.polyfrost.oneconfig.api.ui.v1.page.OneConfigPages
import triangled.secondchatting.client.SecondChat
import triangled.secondchatting.client.SecondChatHud
import triangled.secondchatting.client.SecondChattingConfig

class SecondChattingClientGameTest : FabricClientGameTest {
    override fun runTest(context: ClientGameTestContext) {
        context.runOnClient<RuntimeException> {
            // The guild rule only applies on a server at that address, never in singleplayer
            addRule("\\[Party\\] .*")
            addRule("\\[Guild\\] .*", server = "(mc\\.)?example\\.org")
            addRule("\\[Trade\\] .*", server = "[unclosed")
            addRule("[unclosed")
        }

        context.runOnClient<RuntimeException> {
            check(SecondChattingConfig.matches("[Guild] Sam: hi", "MC.Example.org")) {
                "a server rule applies on servers its regex matches, ignoring case"
            }
            check(SecondChattingConfig.matches("[Guild] Sam: hi", "example.org")) {
                "including its optional parts"
            }
            check(!SecondChattingConfig.matches("[Guild] Sam: hi", "notexample.org")) {
                "the server regex matches the whole address"
            }
            check(!SecondChattingConfig.matches("[Trade] Bo: hi", "example.org")) {
                "a rule with an invalid server regex is skipped"
            }
            check(!SecondChattingConfig.matches("[Guild] Sam: hi", "other.org")) {
                "and nowhere else"
            }
            check(SecondChattingConfig.matches("[Party] Alex: hi", "other.org")) {
                "a rule without a server applies everywhere"
            }
        }

        context.worldBuilder().create().use { world ->
            world.connection.waitForChunksRender()
            context.waitTicks(5)
            checkDefaultPosition(context)
            // Narrow enough that both chats stay clear of the OneConfig welcome toast
            context.runOnClient<RuntimeException> { it.options.chatWidth().set(0.4) }
            context.waitTicks(2) // the HUD frame picks up the new chat width before it is placed
            placeHud(context)

            context.runOnClient<RuntimeException> {
                val chat = it.gui.hud.chat
                chat.addClientSystemMessage(Component.literal("hello main"))
                chat.addClientSystemMessage(Component.literal("[Party] Alex: hi"))
                chat.addClientSystemMessage(Component.literal("not [Party] at the start"))
                chat.addClientSystemMessage(Component.literal("[Guild] Sam: elsewhere"))
            }
            context.waitTicks(2)

            check(texts(context, main = false) == listOf("[Party] Alex: hi")) {
                "second chat holds only the matching message, got ${texts(context, main = false)}"
            }
            check("[Party] Alex: hi" !in texts(context, main = true)) {
                "matching message left the main chat, got ${texts(context, main = true)}"
            }
            check("hello main" in texts(context, main = true)) { "other messages stay in main" }
            check("[Guild] Sam: elsewhere" in texts(context, main = true)) {
                "a rule for another server leaves the message in main"
            }

            context.takeScreenshot("secondchatting-1-hud")

            // The second chat has no look of its own: Chatting's settings restyle both chats
            context.runOnClient<RuntimeException> {
                ChattingConfig.roundedChatCorners = true
                ChattingConfig.textRenderType = 0
                ChattingConfig.chatBackgroundColor = PolyColor.rgba(40, 60, 160, 255)
            }
            context.waitTicks(2)
            context.takeScreenshot("secondchatting-2-chatting-style")
            context.runOnClient<RuntimeException> {
                ChattingConfig.roundedChatCorners = false
                ChattingConfig.textRenderType = 1
                ChattingConfig.chatBackgroundColor = PolyColor.rgba(0, 0, 0, 255)
            }

            context.runOnClient<RuntimeException> {
                ChattingConfig.hypixelOnlyChatTabs = false
                ChattingConfig.chatTabs = true
                check(SecondChat.call { !ChatTabs.shouldFilter() }) {
                    "tabs never filter the second chat"
                }
            }

            context.runOnClient<RuntimeException> {
                repeat(3) { _ ->
                    Minecraft.getInstance()
                        .gui
                        .hud
                        .chat
                        .addClientSystemMessage(Component.literal("[Party] spam"))
                }
            }
            context.waitTicks(2)
            val spam = texts(context, main = false).filter { it.contains("[Party] spam") }
            check(spam.size == 1) { "ChatTweaks compacts in the second chat, got $spam" }

            context.runOnClient<RuntimeException> {
                val chat = it.gui.hud.chat
                for (i in 1..30) chat.addClientSystemMessage(Component.literal("[Party] line $i"))
                for (i in 1..30) chat.addClientSystemMessage(Component.literal("main line $i"))
            }
            // Chatting's chat peek scrolls both chats from the world
            context.runOnClient<RuntimeException> {
                ChattingConfig.chatPeek = true
                ChattingConfig.peekScrolling = true
                Chatting.peeking = true
            }
            context.input.scroll(1.0)
            context.waitTicks(2)
            check(scrollPos(context, main = true) > 0 && scrollPos(context, main = false) > 0) {
                "peek scrolling scrolls both chats"
            }
            context.runOnClient<RuntimeException> {
                Chatting.peeking = false
                it.gui.hud.chat.resetChatScroll()
            }
            check(scrollPos(context, main = false) == 0) { "resetting the main chat resets both" }

            context.setScreen { ChatScreen("", false) }
            context.waitTicks(5)
            // Over the second chat, in window pixels at GUI scale 2
            context.input.setCursorPos(100.0, 150.0)
            context.waitTicks(2)
            context.takeScreenshot("secondchatting-3-chat-open")
            // Chatting's delete button for the hovered "[Party] line 28"
            context.input.setCursorPos(357.0, 143.0)
            context.waitTicks(2)
            context.input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT)
            context.waitTicks(2)
            check("[Party] line 28" !in texts(context, main = false)) {
                "the delete button removes the line from the second chat"
            }
            check("main line 28" in texts(context, main = true)) {
                "and leaves the main chat alone"
            }
            context.input.setCursorPos(100.0, 150.0)
            context.input.scroll(1.0)
            context.waitTicks(2)
            check(scrollPos(context, main = false) > 0) {
                "scrolling over it scrolls the second chat"
            }
            check(scrollPos(context, main = true) == 0) { "the main chat stays put" }
            context.input.setCursorPos(100.0, 400.0)
            context.input.scroll(1.0)
            context.waitTicks(2)
            check(scrollPos(context, main = true) > 0) {
                "scrolling elsewhere scrolls the main chat"
            }
            context.takeScreenshot("secondchatting-4-scrolled")

            // Chatting's search button, then typing into its focused search box
            context.runOnClient<RuntimeException> {
                ChattingConfig.chatSearch = true
                ChatScreen::class
                    .java
                    .getDeclaredMethod("chatting\$toggleSearch")
                    .apply { isAccessible = true }
                    .invoke(it.gui.screen())
            }
            context.input.typeChars("line 29")
            context.waitTicks(2)
            check(visible(context, main = false) == listOf("[Party] line 29")) {
                "search filters the second chat, got ${visible(context, main = false)}"
            }
            check(visible(context, main = true) == listOf("main line 29")) {
                "search filters the main chat, got ${visible(context, main = true)}"
            }
            context.takeScreenshot("secondchatting-5-search")

            // Chatting's whole chat screenshot button: left click captures the main chat, right
            // click the second one, here only "main line 29" and the wider "[Party] line 29"
            context.runOnClient<RuntimeException> {
                ChattingConfig.chatScreenshot = true
                ChattingConfig.copyMode = 0 // file only, no clipboard on the test machine
            }
            context.input.setCursorPos(840.0, 440.0)
            context.waitTicks(2)
            val mainShot = chatScreenshot(context, InputConstants.MOUSE_BUTTON_LEFT)
            val secondShot = chatScreenshot(context, InputConstants.MOUSE_BUTTON_RIGHT)
            check(secondShot.height == mainShot.height && secondShot.width > mainShot.width) {
                "right clicking the screenshot button captures the second chat, got " +
                    "${secondShot.width}x${secondShot.height} vs main ${mainShot.width}x${mainShot.height}"
            }
            context.runOnClient<RuntimeException> { ChatSearch.close() }
            context.setScreen { null }
        }

        context.runOnClient<RuntimeException> {
            OneConfigUI.open(
                OneConfigDestination.ModConfig(OneConfigPages.modConfig("secondchatting.json"))
            )
        }
        context.waitTicks(20)
        context.takeScreenshot("secondchatting-6-config")
        context.setScreen { null }
    }

    private fun addRule(pattern: String, server: String = "") {
        val rules = TreeList.of(SecondChattingConfig.tree.getProp("rules")!!)!!
        check(rules.add())
        val rule = rules.tree(rules.size - 1)!!
        rule.getProp("pattern")!!.setAs(pattern)
        rule.getProp("server")!!.setAs(server)
    }

    /** Chatting's default chat spot, but flush with the right edge of the screen. */
    private fun checkDefaultPosition(context: ClientGameTestContext) =
        context.runOnClient<RuntimeException> {
            val hud = checkNotNull(SecondChatHud.placed()) { "the second chat shows by default" }
            val main = ChatWindowHud.instance!!
            val right = hud.frameX + hud.scaledWidth
            check(right == HudManager.guiScreenWidth && hud.frameY == main.frameY) {
                "second chat sits right aligned at the main chat's height, got " +
                    "${hud.frameX},${hud.frameY} ${hud.scaledWidth}x${hud.scaledHeight}, main " +
                    "${main.frameX},${main.frameY}, screen ${HudManager.guiScreenWidth}"
            }
        }

    private fun chatScreenshot(context: ClientGameTestContext, button: Int): BufferedImage {
        val dir = File("screenshots/chat")
        val before = dir.listFiles().orEmpty().toSet()
        context.input.pressMouse(button)
        context.waitTicks(2)
        val shot = dir.listFiles().orEmpty().single { it !in before }
        return ImageIO.read(shot)
    }

    private fun placeHud(context: ClientGameTestContext) =
        context.runOnClient<RuntimeException> {
            val hud =
                SecondChatHud.placed()
                    ?: HudManager.getProvider(SecondChatHud::class.java)!!.make(null)
                        .apply { hidden = false }
                        .also(HudManager::addInstance)
            hud.setAbsolutePosition(0f, 4f)
        }

    private fun scrollPos(context: ClientGameTestContext, main: Boolean): Int =
        context.computeOnClient<Int, RuntimeException> {
            val chat: ChatComponent = if (main) it.gui.hud.chat else SecondChat.chat
            (chat as ChatComponentAccessor).`chatting$getScrollbarPos`()
        }

    private fun visible(context: ClientGameTestContext, main: Boolean): List<String> =
        context.computeOnClient<List<String>, RuntimeException> {
            val chat: ChatComponent = if (main) it.gui.hud.chat else SecondChat.chat
            (chat as ChatComponentAccessor).`chatting$getTrimmedMessages`().map { line ->
                val text = StringBuilder()
                line.content().accept { _, _, codePoint ->
                    text.appendCodePoint(codePoint).let { true }
                }
                text.toString()
            }
        }

    private fun texts(context: ClientGameTestContext, main: Boolean): List<String> =
        context.computeOnClient<List<String>, RuntimeException> {
            val chat: ChatComponent = if (main) it.gui.hud.chat else SecondChat.chat
            (chat as ChatComponentAccessor).`chatting$getAllMessages`().map { m ->
                m.content().string
            }
        }
}
