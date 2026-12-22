@file:OptIn(org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi::class)

package triangled.morechatting.gametest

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
import net.minecraft.world.entity.player.ChatVisiblity
import org.polyfrost.chatting.Chatting
import org.polyfrost.chatting.chat.ChatScrolling
import org.polyfrost.chatting.chat.ChatSearch
import org.polyfrost.chatting.chat.ChatTabs
import org.polyfrost.chatting.chat.ChatTabsRenderer
import org.polyfrost.chatting.config.ChattingConfig
import org.polyfrost.chatting.mixin.ChatComponentAccessor
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.oneconfig.api.config.v1.ConfigManager
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.config.v1.TreeList
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import org.polyfrost.oneconfig.api.ui.v1.OneConfigUI
import org.polyfrost.oneconfig.api.ui.v1.page.OneConfigDestination
import org.polyfrost.oneconfig.api.ui.v1.page.OneConfigPages
import org.polyfrost.oneconfig.internal.ui.navigation.graph.ModConfigRoute
import triangled.morechatting.client.CategoryChatHud
import triangled.morechatting.client.CategoryChats
import triangled.morechatting.client.CategoryTabs
import triangled.morechatting.client.MoreChattingConfig

class MoreChattingClientGameTest : FabricClientGameTest {
  override fun runTest(context: ClientGameTestContext) {
    context.runOnClient<RuntimeException> { checkDefaultCategories() }
    context.runOnClient<RuntimeException> { addTestCategories() }
    context.runOnClient<RuntimeException> { checkCategoryPersistence() }
    context.runOnClient<RuntimeException> { checkServerRules() }

    context.worldBuilder().create().use { world ->
      world.connection.waitForChunksRender()
      context.waitTicks(5)
      placeHuds(context)
      checkRouting(context)
      context.runOnClient<RuntimeException> { checkChatEvents(it, alex) }
      checkVisibleMessageFilter(context)
      checkMultiCategoryHud(context)
      checkChattingStyle(context)
      checkTabs(context)
      context.runOnClient<RuntimeException> { checkTabColors() }
      checkCompacting(context)
      checkPeekScrolling(context)
      checkChatOpen(context)
      checkRightClickCopy(context)
      checkSearch(context)
      checkScreenshots(context)
      context.runOnClient<RuntimeException> { ChatSearch.close() }
      context.setScreen { null }
    }

    checkConfigScreens(context)
  }

  private fun checkDefaultCategories() {
    val defaults = MoreChattingConfig.categories
    check(defaults.map { it.name } == listOf("PARTY", "GUILD", "PM")) {
      "the default categories are Chatting's default tabs, got ${defaults.map { it.name }}"
    }
    check(defaults.map { it.prefix } == listOf("/pc ", "/gc ", "/r ")) {
      "with Chatting's chat prefixes, got ${defaults.map { it.prefix }}"
    }
    check(ChatTabs.tabs.isEmpty()) {
      "off Hypixel no category applies, so there is no ALL tab either, got " +
        ChatTabs.tabs.map { it.name }
    }
    check(ChattingConfig.hypixelOnlyChatTabs && ChattingConfig.chatTabs) {
      "Chatting's tabs are on off Hypixel, even though its default is Hypixel-only"
    }
    CategoryTabs.rebuild("MC.Hypixel.net")
    check(ChatTabs.tabs.map { it.name } == listOf("ALL", "PARTY", "GUILD", "PM")) {
      "on Hypixel they replace Chatting's own tabs, got ${ChatTabs.tabs.map { it.name }}"
    }
    // Hypixel sends these with legacy color codes in the text
    check(matching("§9Party §8> §bAlex§f: hi") == listOf("PARTY")) {
      "PARTY matches Hypixel party chat by its color codes"
    }
    check(matching("§2Guild > §bSam§f: hi") == listOf("GUILD")) {
      "GUILD matches without color codes"
    }
    check(matching("§dFrom §bKim§f: §rhey") == listOf("PM")) { "PM matches private messages" }
    check(matching("Party > not colored").isEmpty()) { "PARTY needs the color codes" }
    CategoryTabs.rebuild(null)
  }

  private fun addTestCategories() {
    val list = TreeList.of(MoreChattingConfig.tree.getProp("categories")!!)!!
    while (list.size > 0) list.remove(0)
    party =
      addCategory(
        "Party",
        "\\[Party\\] .*",
        "[unclosed",
        prefix = "/pc ",
        removeFromMain = true,
      )
    // Only applies on a server at that address, never in singleplayer
    addCategory("Guild", "\\[Guild\\] .*", server = "(mc\\.)?example\\.org")
    addCategory("Trade", "\\[Trade\\] .*", server = "[unclosed")
    alex = addCategory("Alex", ".*Alex.*", prefix = "/msg Alex ")
    addCategory("Shout", "\\[Shout\\] .*", removeFromMain = true)
    addCategory("Off", "hello main", enabled = false)
  }

  private fun checkCategoryPersistence() {
    val tree = MoreChattingConfig.tree
    @Suppress("UNCHECKED_CAST")
    val list = TreeList.of(tree.getProp("categories")!!) as TreeList<Any?>
    val saved = categoryValues()
    check(ConfigManager.active().save(tree)) { "the config saves" }
    val beforeReload = list.entries()
    // As the backend applies a reload: every entry is replaced by a fresh one read from the file
    tree.overwrite(ConfigManager.active().load(tree.id)!!, true)
    check(categoryValues() == saved) {
      "categories survive a save and reload, got ${categoryValues()} instead of $saved"
    }
    // What a list screen still holding the entries from before the reload would commit
    list.replace(beforeReload)
    check(categoryValues() == saved) {
      "entries from before a reload keep their settings, got ${categoryValues()} instead of $saved"
    }
  }

  private fun categoryValues() =
    MoreChattingConfig.categories.map {
      listOf(
        it.id,
        it.name,
        it.server,
        it.colorCodes,
        it.prefix,
        it.removeFromMain,
        it.enabled,
        it.rules,
      )
    }

  private fun checkServerRules() {
    fun on(server: String?, text: String): List<String> {
      CategoryTabs.rebuild(server)
      return matching(text)
    }
    check(on("MC.Example.org", "[Guild] Sam: hi") == listOf("Guild")) {
      "a category's server regex matches the address, ignoring case"
    }
    check(on("example.org", "[Guild] Sam: hi") == listOf("Guild")) {
      "including its optional parts"
    }
    check(on("notexample.org", "[Guild] Sam: hi").isEmpty()) {
      "the server regex matches the whole address"
    }
    check(on("example.org", "[Trade] Bo: hi").isEmpty()) {
      "a category with an invalid server regex is skipped"
    }
    check(on(null, "[Guild] Sam: hi").isEmpty()) { "and never singleplayer" }
    check(matching("[Party] Alex: hi") == listOf("Party", "Alex")) {
      "a message belongs to every matching category"
    }
    check(matching("hello main").isEmpty()) { "a disabled category is ignored" }
  }

  private fun placeHuds(context: ClientGameTestContext) {
    context.runOnClient<RuntimeException> {
      check(CategoryChatHud.placedAll().isEmpty()) { "no chat shows by default" }
    }
    // Narrow enough that both chats stay clear of the OneConfig welcome toast
    context.runOnClient<RuntimeException> { it.options.chatWidth().set(0.4) }
    context.waitTicks(2) // the HUD frame picks up the new chat width before it is placed
    placeHud(context)
    context.runOnClient<RuntimeException> {
      val hud = HudManager.instances().filterIsInstance<CategoryChatHud>().single { it.isReal }
      check(hud.categoryIds.isEmpty() && CategoryChatHud.placedAll().isEmpty()) {
        "a new chat window shows nothing until a category is picked, got ${hud.categoryIds}"
      }
      hud.chatCategory = party
    }
    context.runOnClient<RuntimeException> {
      // A second chat in the top right, clear of the first and of the welcome toast
      val hud =
        (HudManager.getProvider(CategoryChatHud::class.java)!!.make(null) as CategoryChatHud)
          .apply {
            hidden = false
            chatCategory = alex
          }
          .also(HudManager::addInstance)
      hud.setAbsolutePosition(HudManager.guiScreenWidth - hud.scaledWidth, 4f)
    }
  }

  private fun checkRouting(context: ClientGameTestContext) {
    context.runOnClient<RuntimeException> {
      val chat = it.gui.hud.chat
      chat.addClientSystemMessage(Component.literal("hello main"))
      chat.addClientSystemMessage(Component.literal("[Party] Alex: hi"))
      chat.addClientSystemMessage(Component.literal("not [Party] at the start"))
      chat.addClientSystemMessage(Component.literal("[Guild] Sam: elsewhere"))
      chat.addClientSystemMessage(Component.literal("[Shout] Kim: no HUD"))
      chat.addClientSystemMessage(Component.literal("Alex waves"))
    }
    context.waitTicks(2)

    check(texts(context, party) == listOf("[Party] Alex: hi")) {
      "the category's chat holds its message, got ${texts(context, party)}"
    }
    check(texts(context, alex) == listOf("Alex waves", "[Party] Alex: hi")) {
      "so does every other matching category's, got ${texts(context, alex)}"
    }
    check("[Party] Alex: hi" !in texts(context, null)) {
      "one matching category removing it takes it out of the main chat"
    }
    check("Alex waves" in texts(context, null)) {
      "a category that keeps its messages in main leaves them there"
    }
    check("[Shout] Kim: no HUD" !in texts(context, null)) {
      "removing works without a chat window too"
    }
    check("hello main" in texts(context, null)) { "other messages stay in main" }
    check("[Guild] Sam: elsewhere" in texts(context, null)) {
      "a category for another server leaves the message in main"
    }

    context.takeScreenshot("morechatting-1-hud")
  }

  // Chat set to commands only hides the player chat that the main chat already shows
  private fun checkVisibleMessageFilter(context: ClientGameTestContext) {
    val said = "Alex says hi"
    context.runOnClient<RuntimeException> { it.player!!.connection.sendChat(said) }
    context.waitFor { mc -> visible(mc, alex).any { it.endsWith(said) } }
    context.runOnClient<RuntimeException> {
      it.options.chatVisibility().set(ChatVisiblity.SYSTEM)
    }
    check(visible(context, null).none { it.endsWith(said) }) { "the game hides it in main" }
    check(visible(context, alex).none { it.endsWith(said) }) {
      "category chats hide it too, got ${visible(context, alex)}"
    }
    check("Alex waves" in visible(context, alex)) { "and keep showing other messages" }
    context.runOnClient<RuntimeException> { it.options.chatVisibility().set(ChatVisiblity.FULL) }
    check(visible(context, alex).any { it.endsWith(said) }) { "and show it again after" }
  }

  private fun checkMultiCategoryHud(context: ClientGameTestContext) {
    val both = listOf(party, alex).sorted().joinToString(",")
    val alexHud =
      context.computeOnClient<CategoryChatHud, RuntimeException> {
        CategoryChatHud.placedAll().single { hud -> hud.chatKey == alex }
      }
    context.runOnClient<RuntimeException> {
      alexHud.chatCategory = "$party,$alex"
      val chat = it.gui.hud.chat
      chat.addClientSystemMessage(Component.literal("[Party] Alex: both"))
      chat.addClientSystemMessage(Component.literal("[Party] Sam: party only"))
      chat.addClientSystemMessage(Component.literal("Alex: alex only"))
    }
    context.waitTicks(2)
    check(
      texts(context, both) ==
        listOf("Alex: alex only", "[Party] Sam: party only", "[Party] Alex: both")
    ) {
      "a HUD showing several categories gets each of their messages once, got " +
        texts(context, both)
    }
    context.runOnClient<RuntimeException> { alexHud.chatCategory = alex }
  }

  // Category chats have no look of their own: Chatting's settings restyle every chat
  private fun checkChattingStyle(context: ClientGameTestContext) {
    context.runOnClient<RuntimeException> {
      ChattingConfig.roundedChatCorners = true
      ChattingConfig.textRenderType = 0
      ChattingConfig.chatBackgroundColor = PolyColor.rgba(40, 60, 160, 255)
    }
    context.waitTicks(2)
    context.takeScreenshot("morechatting-2-chatting-style")
    context.runOnClient<RuntimeException> {
      ChattingConfig.roundedChatCorners = false
      ChattingConfig.textRenderType = 1
      ChattingConfig.chatBackgroundColor = PolyColor.rgba(0, 0, 0, 255)
    }
  }

  private fun checkTabs(context: ClientGameTestContext) {
    context.runOnClient<RuntimeException> {
      ChattingConfig.chatTabs = true
      check(ChattingConfig.hypixelOnlyChatTabs && ChattingConfig.chatTabs) {
        "category tabs that apply here show even though Chatting's tabs are Hypixel-only"
      }
      check(ChatTabsRenderer.isActive()) { "so Chatting draws the tab bar" }
      val hud = CategoryChatHud.placedAll().first()
      check(CategoryChats.call(hud) { !ChatTabs.shouldFilter() }) {
        "tabs never filter category chats"
      }
      val names = ChatTabs.tabs.map { it.name }
      check(names == listOf("ALL", "Alex")) {
        "the tabs are ALL and the categories that apply here and keep messages in " +
          "main, got $names"
      }
      MoreChattingConfig.allEnabledProp.set(false)
      check(ChatTabs.tabs.map { tab -> tab.name } == listOf("Alex")) { "ALL can be turned off" }
      MoreChattingConfig.allEnabledProp.set(true)
      checkMasterToggle(it)
      ChatTabs.click(ChatTabs.tabs.single { tab -> tab.name == "Alex" }, false)
      check(ChatTabs.applyPrefix("hi") == "/msg Alex hi") { "the open tab's prefix is sent" }
      val alexName = MoreChattingConfig.category(alex)!!.nameProp
      alexName.set("Alexander")
      check(ChatTabs.currentTabs.map { tab -> tab.name } == listOf("Alexander")) {
        "renaming a category keeps its tab selected, got " +
          ChatTabs.currentTabs.map { tab -> tab.name }
      }
      alexName.set("Alex")
      val chat = it.gui.hud.chat
      chat.addClientSystemMessage(Component.literal("Alex tabbed"))
      chat.addClientSystemMessage(Component.literal("main tabbed"))
    }
    context.waitTicks(2)
    check("Alex tabbed" in visible(context, null) && "main tabbed" !in visible(context, null)) {
      "the Alex tab shows only Alex messages, got ${visible(context, null)}"
    }
    context.setScreen { ChatScreen("", false) }
    context.waitTicks(5)
    context.takeScreenshot("morechatting-tabs")
    context.setScreen { null }
    // The tab bar stays on in this world, so select ALL for the later checks to see every message
    context.runOnClient<RuntimeException> {
      ChatTabs.click(ChatTabs.tabs.single { tab -> tab.name == "ALL" }, false)
    }
  }

  private fun checkTabColors() {
    fun alex(mouseX: Int = -1, mouseY: Int = -1) =
      ChatTabsRenderer.views(mouseX, mouseY).single { it.name == "Alex" }
    fun alexColor() = alex().textColor and 0xFFFFFF
    fun click(name: String) = ChatTabs.click(ChatTabs.tabs.single { it.name == name }, false)
    fun Tree.setColor(id: String, argb: Long) = getProp(id)!!.setAs(PolyColor(argb.toInt()))
    val category = MoreChattingConfig.category(alex)!!
    MoreChattingConfig.tree.setColor("unselectedColor", 0xFF00FFFF)
    check(alexColor() == 0x00FFFF) { "a category uses the global tab colors by default" }
    category.overrideColorsProp.set(true)
    category.tree.setColor("selectedColor", 0xFF00FF00)
    category.tree.setColor("hoveredColor", 0xFFFFFF00)
    category.tree.setColor("unselectedColor", 0xFF0000FF)
    category.tree.setColor("unreadColor", 0xFFFF0000)
    check(alexColor() == 0x0000FF) { "an unselected tab has its unselected color" }
    Minecraft.getInstance().gui.hud.chat.addClientSystemMessage(Component.literal("Alex unread"))
    check(alexColor() == 0xFF0000) { "a message to an unselected tab marks it unread" }
    click("Alex")
    check(alexColor() == 0x00FF00) { "a selected tab has its selected color" }
    val hovered = alex().let { alex(it.x + 1, it.y + 1) }
    check(hovered.textColor and 0xFFFFFF == 0xFFFF00) { "a hovered selected tab has its color" }
    fun allColor() = ChatTabsRenderer.views(-1, -1).single { it.name == "ALL" }.textColor
    Minecraft.getInstance().gui.hud.chat.addClientSystemMessage(Component.literal("to ALL"))
    check(allColor() == MoreChattingConfig.tabColors.unread) { "ALL gets unread too" }
    click("ALL")
    check(alexColor() == 0x0000FF) { "selecting a tab clears its unread color" }
    Minecraft.getInstance().gui.hud.chat.addClientSystemMessage(Component.literal("[Party] Alex"))
    check(alexColor() == 0x0000FF) { "a message kept out of the main chat leaves tabs read" }
    category.overrideColorsProp.set(false)
    check(alexColor() == 0x00FFFF) { "turning the override off goes back to the global colors" }
    MoreChattingConfig.tree.setColor("unselectedColor", 0xFFA0A0A0)
  }

  private fun checkMasterToggle(mc: Minecraft) {
    val enabled = MoreChattingConfig.tree.getProp("enabled")!!
    enabled.setAs(false)
    check(ChatTabs.tabs.map { tab -> tab.name } == listOf("ALL", "PARTY", "GUILD", "PM")) {
      "turning the mod off brings back Chatting's own tabs, got " +
        ChatTabs.tabs.map { tab -> tab.name }
    }
    check(CategoryChatHud.placedAll().isEmpty()) { "and hides every category chat" }
    mc.gui.hud.chat.addClientSystemMessage(Component.literal("[Party] Alex: off"))
    check(
      (mc.gui.hud.chat as ChatComponentAccessor).`chatting$getAllMessages`().any { m ->
        m.content().string == "[Party] Alex: off"
      } &&
        (CategoryChats.chatOf(party) as ChatComponentAccessor).`chatting$getAllMessages`().none { m
          ->
          m.content().string == "[Party] Alex: off"
        }
    ) {
      "and leaves every message in the main chat"
    }
    enabled.setAs(true)
    check(ChatTabs.tabs.map { tab -> tab.name } == listOf("ALL", "Alex")) {
      "turning it back on brings back the category tabs"
    }
  }

  private fun checkCompacting(context: ClientGameTestContext) {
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
    val spam = texts(context, party).filter { it.contains("[Party] spam") }
    check(spam.size == 1) { "ChatTweaks compacts in category chats, got $spam" }
  }

  private fun checkPeekScrolling(context: ClientGameTestContext) {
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
    check(scrollPos(context, null) > 0 && scrollPos(context, party) > 0) {
      "peek scrolling scrolls both chats"
    }
    context.runOnClient<RuntimeException> {
      Chatting.peeking = false
      it.gui.hud.chat.resetChatScroll()
    }
    check(scrollPos(context, party) == 0) { "resetting the main chat resets both" }
  }

  private fun checkChatOpen(context: ClientGameTestContext) {
    context.setScreen { ChatScreen("", false) }
    context.waitTicks(5)
    // Over the party chat, in window pixels at GUI scale 2
    context.input.setCursorPos(100.0, 150.0)
    context.waitTicks(2)
    context.takeScreenshot("morechatting-3-chat-open")
    // Chatting's delete button for the hovered "[Party] line 28"
    context.input.setCursorPos(357.0, 143.0)
    context.waitTicks(2)
    context.input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT)
    context.waitTicks(2)
    check("[Party] line 28" !in texts(context, party)) {
      "the delete button removes the line from the party chat"
    }
    check("main line 28" in texts(context, null)) { "and leaves the main chat alone" }
    context.input.setCursorPos(100.0, 150.0)
    context.input.scroll(1.0)
    context.waitTicks(2)
    check(scrollPos(context, party) > 0) { "scrolling over it scrolls the party chat" }
    check(scrollPos(context, null) == 0) { "the main chat stays put" }
    context.input.setCursorPos(100.0, 400.0)
    context.input.scroll(1.0)
    context.waitTicks(2)
    check(scrollPos(context, null) > 0) { "scrolling elsewhere scrolls the main chat" }
    context.runOnClient<RuntimeException> {
      val mainPos = ChatScrolling.pos()
      CategoryChats.call(CategoryChatHud.placedAll().first()) { ChatScrolling.step(mainPos + 5) }
      check(ChatScrolling.pos() == mainPos) {
        "a category chat's scroll animation leaves the main chat's alone"
      }
    }
    context.takeScreenshot("morechatting-4-scrolled")
  }

  // Over the party chat, then over the main chat
  private fun checkRightClickCopy(context: ClientGameTestContext) {
    val alt = InputConstants.KEY_LALT
    val control = InputConstants.KEY_LCONTROL
    context.runOnClient<RuntimeException> {
      ChattingConfig.rightClickCopy = true
      ChattingConfig.rightClickCopyCtrl = true
    }
    for (y in listOf(150.0, 300.0)) {
      context.input.setCursorPos(100.0, y)
      context.waitTicks(2)
      check(rightClickCopy(context) == null) { "right click alone copies nothing" }
      val plain = rightClickCopy(context, control)
      check(plain != null && "line" in plain && "§" !in plain) {
        "Ctrl right click copies the plain message, got $plain"
      }
      val formatted = rightClickCopy(context, alt)
      check(formatted == "$plain§r") {
        "Alt right click copies the same message with formatting, got $formatted"
      }
    }
    val option = MoreChattingConfig.tree.getProp("altRightClickCopy")!!
    context.runOnClient<RuntimeException> { option.setAs(false) }
    check(rightClickCopy(context, alt) == null) { "Alt right click can be turned off" }
    val enabled = MoreChattingConfig.tree.getProp("enabled")!!
    context.runOnClient<RuntimeException> {
      option.setAs(true)
      enabled.setAs(false)
    }
    check(rightClickCopy(context, control) != null) { "Chatting still copies with the mod off" }
    check(rightClickCopy(context, alt) == null) { "but Alt right click does not" }
    context.runOnClient<RuntimeException> {
      enabled.setAs(true)
      ChattingConfig.rightClickCopyCtrl = false
    }
    val unrestricted = rightClickCopy(context, alt)
    check(unrestricted != null && "§" !in unrestricted) {
      "without the shortcut key option Alt changes nothing, got $unrestricted"
    }
    context.runOnClient<RuntimeException> {
      ChattingConfig.rightClickCopyCtrl = true
      ChattingConfig.rightClickCopy = false
    }
    check(rightClickCopy(context, alt) == null) { "nor without right-click copying" }
  }

  /** What a right click holding [key] puts on the clipboard, or null if it leaves it alone. */
  private fun rightClickCopy(context: ClientGameTestContext, key: Int? = null): String? {
    val untouched = "untouched"
    context.runOnClient<RuntimeException> { it.keyboardHandler.clipboard = untouched }
    key?.let(context.input::holdKey)
    context.input.pressMouse(InputConstants.MOUSE_BUTTON_RIGHT)
    context.waitTicks(2)
    key?.let(context.input::releaseKey)
    return context
      .computeOnClient<String, RuntimeException> { it.keyboardHandler.clipboard }
      .takeIf { it != untouched }
  }

  // Chatting's search button, then typing into its focused search box
  private fun checkSearch(context: ClientGameTestContext) {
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
    check(visible(context, party) == listOf("[Party] line 29")) {
      "search filters the party chat, got ${visible(context, party)}"
    }
    check(visible(context, null) == listOf("main line 29")) {
      "search filters the main chat, got ${visible(context, null)}"
    }
    context.takeScreenshot("morechatting-5-search")
  }

  // Chatting's whole chat screenshot button captures every chat with visible lines: here
  // "main line 29" and the wider "[Party] line 29", but not the Alex chat, which search empties
  private fun checkScreenshots(context: ClientGameTestContext) {
    context.runOnClient<RuntimeException> {
      ChattingConfig.chatScreenshot = true
      ChattingConfig.copyMode = 0 // file only, no clipboard on the test machine
    }
    context.input.setCursorPos(840.0, 440.0)
    context.waitTicks(2)
    val shots = chatScreenshots(context).sortedBy { it.width }
    check(
      shots.size == 2 && shots[0].height == shots[1].height && shots[1].width > shots[0].width
    ) {
      "the screenshot button captures the main and the party chat, got " +
        shots.joinToString { "${it.width}x${it.height}" }
    }
    // Clipboard only: the main chat goes to the clipboard, the party chat still to a file
    context.runOnClient<RuntimeException> { ChattingConfig.copyMode = 1 }
    val fileShots = chatScreenshots(context)
    check(fileShots.singleOrNull()?.width == shots[1].width) {
      "only category chats are kept out of the clipboard, got " +
        fileShots.joinToString { "${it.width}x${it.height}" }
    }
    context.runOnClient<RuntimeException> { ChattingConfig.copyMode = 0 }
  }

  private fun checkConfigScreens(context: ClientGameTestContext) {
    context.runOnClient<RuntimeException> {
      OneConfigUI.open(
        OneConfigDestination.ModConfig(OneConfigPages.modConfig("morechatting.json"))
      )
    }
    context.waitTicks(200) // until the screenshot notifications are gone
    context.takeScreenshot("morechatting-6-config")
    context.input.setCursorPos(500.0, 300.0)
    context.input.scroll(-20.0)
    context.waitTicks(20)
    context.takeScreenshot("morechatting-6-config-bottom")
    context.input.scroll(20.0)
    context.waitTicks(20)
    // As the ALL row's switch does
    context.runOnClient<RuntimeException> { MoreChattingConfig.allEnabledProp.set(false) }
    context.waitTicks(5)
    context.takeScreenshot("morechatting-6-all-off")
    context.runOnClient<RuntimeException> { MoreChattingConfig.allEnabledProp.set(true) }
    context.runOnClient<RuntimeException> {
      @Suppress("DEPRECATION")
      OneConfigUI.open(ModConfigRoute(MoreChattingConfig.id, submenu = "categories[0]"))
    }
    context.waitTicks(20)
    context.takeScreenshot("morechatting-7-rules")
    context.setScreen { null }
  }

  private lateinit var party: String
  private lateinit var alex: String

  private fun matching(text: String): List<String> =
    CategoryTabs.matching(Component.literal(text)).map {
      MoreChattingConfig.category(it.id)!!.name
    }

  private fun addCategory(
    name: String,
    vararg rules: String,
    server: String = "",
    prefix: String = "",
    removeFromMain: Boolean = false,
    enabled: Boolean = true,
  ): String {
    val list = TreeList.of(MoreChattingConfig.tree.getProp("categories")!!)!!
    check(list.add())
    val tree = list.tree(list.size - 1)!!
    val category = MoreChattingConfig.CategorySlot(tree)
    category.nameProp.set(name)
    category.rulesProp.set(arrayOf(*rules))
    tree.getProp("server")!!.setAs(server)
    tree.getProp("prefix")!!.setAs(prefix)
    tree.getProp("removeFromMain")!!.setAs(removeFromMain)
    category.enabledProp.set(enabled)
    return category.id
  }

  private fun chatScreenshots(context: ClientGameTestContext): List<BufferedImage> {
    val dir = File("screenshots/chat")
    val before = dir.listFiles().orEmpty().toSet()
    context.input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT)
    context.waitTicks(5) // each capture is read back from the GPU a few frames later
    return dir.listFiles().orEmpty().filter { it !in before }.map(ImageIO::read)
  }

  private fun placeHud(context: ClientGameTestContext) =
    context.runOnClient<RuntimeException> {
      val hud =
        CategoryChatHud.placedAll().firstOrNull()
          ?: HudManager.getProvider(CategoryChatHud::class.java)!!.make(null)
            .apply { hidden = false }
            .also(HudManager::addInstance)
      hud.setAbsolutePosition(0f, 4f)
    }

  /** The main chat for a null [category]. */
  private fun chatOf(mc: Minecraft, category: String?): ChatComponent =
    if (category == null) mc.gui.hud.chat else CategoryChats.chatOf(category)

  private fun scrollPos(context: ClientGameTestContext, category: String?): Int =
    context.computeOnClient<Int, RuntimeException> {
      val chat = chatOf(it, category)
      (chat as ChatComponentAccessor).`chatting$getScrollbarPos`()
    }

  private fun visible(context: ClientGameTestContext, category: String?): List<String> =
    context.computeOnClient<List<String>, RuntimeException> { visible(it, category) }

  private fun visible(mc: Minecraft, category: String?): List<String> =
    (chatOf(mc, category) as ChatComponentAccessor).`chatting$getTrimmedMessages`().map { line ->
      val text = StringBuilder()
      line.content().accept { _, _, codePoint -> text.appendCodePoint(codePoint).let { true } }
      text.toString()
    }

  private fun texts(context: ClientGameTestContext, category: String?): List<String> =
    context.computeOnClient<List<String>, RuntimeException> {
      val chat = chatOf(it, category)
      (chat as ChatComponentAccessor).`chatting$getAllMessages`().map { m ->
        m.content().string
      }
    }
}
