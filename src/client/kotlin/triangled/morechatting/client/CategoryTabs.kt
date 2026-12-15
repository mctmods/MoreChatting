package triangled.morechatting.client

import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import org.polyfrost.chatting.chat.ChatTab
import org.polyfrost.chatting.chat.ChatTabs
import org.slf4j.LoggerFactory

/**
 * Each category that applies on the current server, as one of Chatting's own tabs. Chatting's tab
 * matching decides both what a tab shows and which category chats a message goes to, so the two
 * never disagree.
 */
object CategoryTabs {
  private val log = LoggerFactory.getLogger("MoreChatting")

  class Active(
    val id: String,
    val removeFromMain: Boolean,
    val colors: MoreChattingConfig.TabColors,
    val tab: ChatTab,
  )

  @Volatile private var active: List<Active> = emptyList()

  @Volatile private var allTab: ChatTab? = null

  /**
   * Ids of categories, or [ALL], whose tab got a message while unselected, until it is next
   * selected.
   */
  private val unread: MutableSet<String> = ConcurrentHashMap.newKeySet()

  // Category ids are UUIDs, so this never clashes with one
  private const val ALL = "all"

  // Chatting loads its chattabs.json only once, so they are kept to bring back while disabled
  private var chattingTabs: List<ChatTab> = emptyList()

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
        .map {
          val colors = it.tabColors
          Active(it.id, it.removeFromMain, colors, tabOf(it, colors))
        }
    // A category whose messages never reach the main chat would only have an empty tab
    val categoryTabs = active.filterNot { it.removeFromMain }.map { it.tab }
    // As in Chatting, ALL is a tab without rules, so it shows every message
    val all =
      tab(MoreChattingConfig.allName, true, null, "", MoreChattingConfig.tabColors).takeIf {
        enabled && categoryTabs.isNotEmpty() && MoreChattingConfig.allEnabled
      }
    allTab = all
    unread.retainAll(active.map { it.id }.toSet() + listOfNotNull(all?.let { ALL }))
    val tabs = if (!enabled) chattingTabs else listOfNotNull(all) + categoryTabs
    ChatTabs.tabs.clear()
    ChatTabs.tabs.addAll(tabs)
    ChatTabs.currentTabs.clear()
    ChatTabs.currentTabs.addAll(
      tabs.filter { selectionKey(it, active) in selected }.ifEmpty { tabs.take(1) }
    )
    ChatTabs.refresh()
  }

  // A category's tab stays selected by its id through renames; ALL and Chatting's tabs go by name
  private fun selectionKey(tab: ChatTab, categories: List<Active>): String =
    categories.find { it.tab === tab }?.id ?: tab.name

  /** As in Chatting, a category without rules matches every message. */
  @JvmStatic
  fun matching(message: Component): List<Active> = active.filter { it.tab.shouldRender(message) }

  @JvmStatic
  fun markUnread(matches: List<Active>) {
    for (match in matches) if (!ChatTabs.isSelected(match.tab)) unread += match.id
    allTab?.let { if (!ChatTabs.isSelected(it)) unread += ALL }
  }

  /** [color] is what Chatting picked for [tab]'s text; an unread tab overrides it. */
  @JvmStatic
  fun textColor(tab: ChatTab, color: Int): Int {
    val (key, unreadColor) =
      if (tab === allTab) ALL to MoreChattingConfig.tabColors.unread
      else active.find { it.tab === tab }?.let { it.id to it.colors.unread } ?: return color
    if (ChatTabs.isSelected(tab)) {
      unread -= key
      return color
    }
    return if (key in unread) unreadColor else color
  }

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

  private fun tabOf(
    category: MoreChattingConfig.CategorySlot,
    colors: MoreChattingConfig.TabColors,
  ) = tab(category.label, !category.colorCodes, category.rules, category.prefix, colors)

  private fun tab(
    name: String,
    unformatted: Boolean,
    rules: List<String>?,
    prefix: String,
    colors: MoreChattingConfig.TabColors,
  ) =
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
        // Chatting draws a selected tab in color and an unselected one in selectedColor
        color = colors.selected,
        hoveredColor = colors.hovered,
        selectedColor = colors.unselected,
        prefix = prefix,
      )
      .apply { initialize() }
}
