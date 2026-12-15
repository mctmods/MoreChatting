package triangled.morechatting.client

import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import org.polyfrost.chatting.chat.ChatTab
import org.polyfrost.chatting.chat.ChatTabs
import org.polyfrost.chatting.compat.TextTunnelsCompat
import org.polyfrost.chatting.config.ChattingConfig
import org.polyfrost.oneconfig.api.notifications.v1.Notifications
import org.slf4j.LoggerFactory

/**
 * Each category that applies on the current server, as one of Chatting's own tabs. Chatting's tab
 * matching decides both what a tab shows and which category chats a message goes to, so the two
 * never disagree.
 */
object CategoryTabs {
  private val log = LoggerFactory.getLogger("MoreChatting")

  class Active(val id: String, val removeFromMain: Boolean, val tab: ChatTab)

  @Volatile private var active: List<Active> = emptyList()

  // Chatting loads its chattabs.json only once, so they are kept to bring back while disabled
  private var chattingTabs: List<ChatTab> = emptyList()

  @Volatile private var showsTabs = false

  /** Whether this game session already said that category servers beat Chatting's switch. */
  var overrideNoticeShown = false
    private set

  private var textTunnelsWarned = false

  /** Right after Chatting loaded its own tabs, before they are replaced. */
  @JvmStatic
  fun chattingLoaded() {
    chattingTabs = ChatTabs.tabs.toList()
    rebuild()
  }

  @JvmStatic fun rebuild() = rebuild(Minecraft.getInstance().currentServer?.ip)

  /** [server] is the address from the server list, null in singleplayer. */
  fun rebuild(server: String?) {
    if (MoreChattingConfig.tree == null) return
    val enabled = MoreChattingConfig.enabled
    val selected = ChatTabs.currentTabs.map { selectionKey(it, active) }.toSet()
    active =
      MoreChattingConfig.categories
        .filter { enabled && it.enabled && appliesOn(it, server) }
        .map { Active(it.id, it.removeFromMain, tabOf(it)) }
    // A category whose messages never reach the main chat would only have an empty tab
    val categoryTabs = active.filterNot { it.removeFromMain }.map { it.tab }
    // As in Chatting, ALL is a tab without rules, so it shows every message
    val tabs =
      if (!enabled) chattingTabs
      else if (categoryTabs.isNotEmpty() && MoreChattingConfig.allEnabled)
        listOf(tab(MoreChattingConfig.allName, true, null, "")) + categoryTabs
      else categoryTabs
    ChatTabs.tabs.clear()
    ChatTabs.tabs.addAll(tabs)
    ChatTabs.currentTabs.clear()
    ChatTabs.currentTabs.addAll(
      tabs.filter { selectionKey(it, active) in selected }.ifEmpty { tabs.take(1) }
    )
    val showed = showsTabs
    showsTabs = enabled && tabs.isNotEmpty()
    ChatTabs.refresh()
    if (showsTabs != showed) reevaluateTextTunnels()
    noticeOverride(server)
  }

  /**
   * While category tabs show, their server regexes replace Chatting's "Enable Tabs Only on Hypixel"
   * (see ChattingConfigMixin). Without any, Chatting's switch still decides, so mods it turns off
   * while its tabs are active, such as Text Tunnels, keep working.
   */
  @JvmStatic fun overridesHypixelOnly(): Boolean = showsTabs

  // Chatting rechecks whether to turn off Text Tunnels only on its own events, not on ours
  private fun reevaluateTextTunnels() {
    try {
      TextTunnelsCompat.reevaluate()
    } catch (e: LinkageError) {
      if (!textTunnelsWarned) {
        textTunnelsWarned = true
        log.warn("Chatting no longer has TextTunnelsCompat.reevaluate, so it is skipped", e)
      }
    }
  }

  /** Says once per session when category tabs show where Chatting's switch would hide them. */
  private fun noticeOverride(server: String?) {
    if (overrideNoticeShown || Minecraft.getInstance().connection == null) return
    // Chatting's own Hypixel check: an address containing "hypixel", in any case
    val onHypixel = server?.contains("hypixel", ignoreCase = true) == true
    if (!ChattingConfig.chatTabs || !ChattingConfig.hypixelOnlyChatTabs || onHypixel) return
    overrideNoticeShown = true
    Notifications.info(
      "MoreChatting",
      "Showing your category tabs here although Chatting's \"Enable Tabs Only on Hypixel\" is " +
        "on. Each category's Server IP decides where its tab shows.",
    )
  }

  // A category's tab stays selected by its id through renames; ALL and Chatting's tabs go by name
  private fun selectionKey(tab: ChatTab, categories: List<Active>): String =
    categories.find { it.tab === tab }?.id ?: tab.name

  /** As in Chatting, a category without rules matches every message. */
  @JvmStatic
  fun matching(message: Component): List<Active> = active.filter { it.tab.shouldRender(message) }

  @JvmStatic fun isActive(categoryId: String): Boolean = active.any { it.id == categoryId }

  private fun appliesOn(category: MoreChattingConfig.CategorySlot, server: String?): Boolean {
    val regex = category.server.trim()
    if (regex.isEmpty()) return true
    return try {
      server != null && Pattern.compile(regex, Pattern.CASE_INSENSITIVE).matcher(server).matches()
    } catch (e: PatternSyntaxException) {
      log.warn("Skipping category {} with invalid server {}", category.label, e.pattern)
      false
    }
  }

  private fun tabOf(category: MoreChattingConfig.CategorySlot) =
    tab(category.label, !category.colorCodes, category.rules, category.prefix)

  private fun tab(name: String, unformatted: Boolean, rules: List<String>?, prefix: String) =
    ChatTab(
        true,
        name,
        unformatted = unformatted,
        lowercase = false,
        startsWith = null,
        contains = null,
        endsWith = null,
        equals = null,
        uncompiledRegex = rules,
        ignoreStartsWith = null,
        ignoreContains = null,
        ignoreEndsWith = null,
        ignoreEquals = null,
        uncompiledIgnoreRegex = null,
        color = ChatTab.COLOR,
        hoveredColor = ChatTab.HOVERED_COLOR,
        selectedColor = ChatTab.SELECTED_COLOR,
        prefix = prefix,
      )
      .apply { initialize() }
}
