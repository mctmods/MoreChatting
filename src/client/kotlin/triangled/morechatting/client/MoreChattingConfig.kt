package triangled.morechatting.client

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import java.util.UUID
import java.util.function.Predicate
import kotlin.reflect.KMutableProperty0
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.oneconfig.api.config.v1.Config
import org.polyfrost.oneconfig.api.config.v1.MetaKeys
import org.polyfrost.oneconfig.api.config.v1.Properties
import org.polyfrost.oneconfig.api.config.v1.Property
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.config.v1.TreeList
import org.polyfrost.oneconfig.api.config.v1.annotations.MasterToggle
import org.polyfrost.oneconfig.api.config.v1.color
import org.polyfrost.oneconfig.api.config.v1.hidden
import org.polyfrost.oneconfig.api.config.v1.set
import org.polyfrost.oneconfig.api.config.v1.switch
import org.polyfrost.oneconfig.api.config.v1.text

/**
 * An ordered list of categories: chat tabs, as in Chatting, that can also be shown as a chat window
 * of their own. Categories are a OneConfig tree list: each has its own page, whose tree OneConfig
 * saves and loads. [CategoryTabs] puts them to use.
 */
object MoreChattingConfig : Config("morechatting.json", "MoreChatting", Category.QOL) {
  // @JvmField keeps this a static field, which OneConfig reads reflectively
  @JvmField @MasterToggle var enabled = true

  private fun defaults() =
    DefaultCategory.all.map {
      CategoryEntry(
        name = it.name,
        server = it.server,
        colorCodes = it.colorCodes,
        prefix = it.prefix,
        rules = it.rules.toTypedArray(),
      )
    }

  /** Each category's page reads and writes its entry here. */
  private var categoryList: List<CategoryEntry> = defaults()

  /** Bumped on every category change, since property values are not Compose state. */
  var version by mutableIntStateOf(0)
    private set

  private val changed =
    Predicate<Any?> {
      changed()
      false
    }

  private fun changed() {
    version++
    CategoryTabs.rebuild()
  }

  val categories: List<CategorySlot>
    get() =
      tree?.getProp("categories")?.let { TreeList.of(it) }?.trees().orEmpty().map(::CategorySlot)

  fun category(id: String): CategorySlot? = categories.find { it.id == id }

  /** The [chosen] categories that still exist. */
  fun resolveCategoryIds(chosen: String): List<String> {
    val ids = chosen.split(CategoryChatHud.SEPARATOR).toSet()
    return categories.filter { it.id in ids }.map { it.id }
  }

  @Suppress("UNCHECKED_CAST")
  val allEnabledProp
    get() = tree.getProp(ALL_ENABLED) as Property<Boolean>

  /** Whether the built-in ALL tab shows while any category has a tab. */
  val allEnabled: Boolean
    get() = tree?.getProp(ALL_ENABLED)?.get() != false

  @Suppress("UNCHECKED_CAST")
  val allNameProp
    get() = tree.getProp(ALL_NAME) as Property<String>

  val allName: String
    get() = (tree?.getProp(ALL_NAME)?.get() as String?).orEmpty().ifBlank { "ALL" }

  val altRightClickCopy: Boolean
    get() = tree?.getProp(ALT_RIGHT_CLICK_COPY)?.get() != false

  val disableChatDrafts: Boolean
    get() = enabled && tree?.getProp(DISABLE_CHAT_DRAFTS)?.get() == true

  class TabColors(val selected: Int, val hovered: Int, val unselected: Int, val unread: Int)

  /** The tab colors of categories that don't override them, and of ALL. */
  val tabColors: TabColors
    get() = tabColorsOf(tree)

  private fun tabColorsOf(tree: Tree?) =
    TabColors(
      colorOf(tree, SELECTED_COLOR, DEFAULT_SELECTED),
      colorOf(tree, HOVERED_COLOR, DEFAULT_HOVERED),
      colorOf(tree, UNSELECTED_COLOR, DEFAULT_UNSELECTED),
      colorOf(tree, UNREAD_COLOR, DEFAULT_UNREAD),
    )

  private fun colorOf(tree: Tree?, id: String, default: Int): Int =
    (tree?.getProp(id)?.get() as PolyColor?)?.argb ?: default

  override fun makeTree(): Tree =
    super.makeTree().apply {
      val prop =
        TreeList.property(
            "categories",
            "Categories",
            "Chat tabs that a Chat Category HUD can also show as a chat window",
            { categoryList },
            { categoryList = it },
            { CategoryEntry() },
            { entry, _ -> categoryTree(entry) },
            ::defaults,
          )
          .apply {
            this[MetaKeys.FULL_WIDTH] = true
            // Without a number, which would not follow a category dragged elsewhere
            addMetadata(TreeList.ENTRY_TITLE, "Category")
            this[MetaKeys.VISUALIZER] = CategoriesVisualizer()
            this[MetaKeys.SUBCATEGORY] = "Categories"
            // The subcategory header already names it
            this[MetaKeys.HIDE_LABEL] = true
          }
      put(prop)
      // ALL is drawn as the pinned first row of the list, not as options of its own
      @Suppress("UNCHECKED_CAST")
      for (option in
        listOf(
          getProp("enabled"),
          hidden(ALL_ENABLED, true),
          hidden(ALL_NAME, "ALL"),
        ) + colorOptions()) (option as Property<Any?>).addCallback(changed)
      switch(
        ALT_RIGHT_CLICK_COPY,
        "Alt Right Click to Copy Formatting",
        true,
        description =
          "Copy a chat message with its formatting codes. Needs both of Chatting's options for " +
            "right click copying: the copy itself and the shortcut key.",
        subcategory = "Copying",
      )
      switch(
        DISABLE_CHAT_DRAFTS,
        "Disable Chat Drafts",
        false,
        description =
          "Never bring back unsent text, even when a server menu or world switch closes chat. " +
            "Minecraft's \"Save Unsent Chats\" option only covers closing it yourself.",
        subcategory = "Drafts",
      )
      TreeList.of(prop)!!.addListener {
        changed()
        CategoryChats.retain(categories.map { it.id }.toSet())
      }
    }

  /** One category's page; OneConfig keeps it for as long as the category is in the list. */
  private fun categoryTree(entry: CategoryEntry): Tree =
    Tree.tree().apply {
      hidden("id", entry.id)
      text("name", "Name", entry.name, placeholder = "Category")
      text(
        "server",
        "Server IP",
        entry.server,
        placeholder = "Any server",
        description =
          "Only use the tab and chat window on servers matching this regex, ignoring case. " +
            "The tab ignores Chatting's \"Enable Tabs Only on Hypixel\" setting",
      )
      switch(
        "colorCodes",
        "Match color codes",
        entry.colorCodes,
        description = "Match against the message's color codes",
      )
      text(
        "prefix",
        "Chat prefix",
        entry.prefix,
        placeholder = "/pc ",
        description = "Added to messages sent from this tab",
      )
      tabColors(entry)
      switch(
        REMOVE_FROM_MAIN,
        "Remove from main chat",
        entry.removeFromMain,
        description = "Show matches only in its chat window and hide its tab",
      )
      // Set on the category's row in the list
      hidden(ENABLED, entry.enabled)
      put(
        Properties.simple(
            "rules",
            "Rules",
            "Regexes for the whole message, or none to match every message",
            entry.rules,
            Array<String>::class.java,
          )
          .apply {
            this[MetaKeys.VISUALIZER] = RulesVisualizer()
            this[MetaKeys.FULL_WIDTH] = true
          }
      )
      bind(entry::id)
      bind(entry::name)
      bind(entry::server)
      bind(entry::colorCodes)
      bind(entry::prefix)
      bind(entry::removeFromMain)
      bind(entry::enabled)
      bind(entry::rules)
      for (id in listOf("name", "server", "colorCodes", "prefix", REMOVE_FROM_MAIN, "rules")) {
        getProp(id)!![MetaKeys.SUBCATEGORY] = CATEGORY
      }
      @Suppress("UNCHECKED_CAST")
      onAllProps { _, prop -> (prop as Property<Any?>).addCallback(changed) }
    }

  private fun Tree.colorOptions(
    selected: PolyColor = PolyColor(DEFAULT_SELECTED),
    hovered: PolyColor = PolyColor(DEFAULT_HOVERED),
    unselected: PolyColor = PolyColor(DEFAULT_UNSELECTED),
    unread: PolyColor = PolyColor(DEFAULT_UNREAD),
  ): List<Property<PolyColor>> =
    listOf(
      color(SELECTED_COLOR, "Selected", selected, alpha = false, subcategory = TAB_COLORS),
      color(
        HOVERED_COLOR,
        "Hovered",
        hovered,
        alpha = false,
        description = "Selected tab while the mouse is over it",
        subcategory = TAB_COLORS,
      ),
      color(UNSELECTED_COLOR, "Unselected", unselected, alpha = false, subcategory = TAB_COLORS),
      color(
        UNREAD_COLOR,
        "Unread",
        unread,
        alpha = false,
        description = "Unselected tab with messages since it was last selected",
        subcategory = TAB_COLORS,
      ),
    )

  private fun Tree.tabColors(entry: CategoryEntry) {
    switch(
      OVERRIDE_COLORS,
      "Override global colors",
      entry.overrideColors,
      description = "Give this tab its own colors instead of the global tab colors",
      subcategory = TAB_COLORS,
    )
    colorOptions(entry.selectedColor, entry.hoveredColor, entry.unselectedColor, entry.unreadColor)
    bind(entry::overrideColors)
    bind(entry::selectedColor)
    bind(entry::hoveredColor)
    bind(entry::unselectedColor)
    bind(entry::unreadColor)
    // After binding, which replaces each option with a new property
    @Suppress("UNCHECKED_CAST") val override = getProp(OVERRIDE_COLORS) as Property<Boolean>
    for (id in listOf(SELECTED_COLOR, HOVERED_COLOR, UNSELECTED_COLOR, UNREAD_COLOR)) {
      getProp(id)!!.addDisplayCondition(override, true)
    }
  }

  private fun <T> Tree.bind(ref: KMutableProperty0<T>) {
    val built = getProp(ref.name)!!
    @Suppress("UNCHECKED_CAST")
    put(
      Properties.functional(
        ref::get,
        ref::set,
        ref.name,
        built.title,
        built.description,
        built.type as Class<T>,
      )
    )
  }

  private const val ENABLED = "enabled"
  private const val REMOVE_FROM_MAIN = "removeFromMain"
  private const val ALL_ENABLED = "allEnabled"
  private const val ALL_NAME = "allName"
  private const val ALT_RIGHT_CLICK_COPY = "altRightClickCopy"
  private const val DISABLE_CHAT_DRAFTS = "disableChatDrafts"
  private const val OVERRIDE_COLORS = "overrideColors"
  private const val TAB_COLORS = "Tab colors"
  private const val CATEGORY = "Category"
  private const val SELECTED_COLOR = "selectedColor"
  private const val HOVERED_COLOR = "hoveredColor"
  private const val UNSELECTED_COLOR = "unselectedColor"
  private const val UNREAD_COLOR = "unreadColor"

  // Chatting's own tab text colors
  private const val DEFAULT_SELECTED = 0xFFE0E0E0.toInt()
  private const val DEFAULT_HOVERED = 0xFFFFFFA0.toInt()
  private const val DEFAULT_UNSELECTED = 0xFFA0A0A0.toInt()
  private const val DEFAULT_UNREAD = 0xFFFFFF55.toInt()

  /**
   * A category's values, bound to its page; [id] is how HUDs refer to it. Plain, settable fields so
   * OneConfig can copy it.
   */
  private class CategoryEntry(
    var id: String = UUID.randomUUID().toString(),
    var name: String = "",
    var server: String = "",
    var colorCodes: Boolean = false,
    var prefix: String = "",
    var overrideColors: Boolean = false,
    var selectedColor: PolyColor = PolyColor(DEFAULT_SELECTED),
    var hoveredColor: PolyColor = PolyColor(DEFAULT_HOVERED),
    var unselectedColor: PolyColor = PolyColor(DEFAULT_UNSELECTED),
    var unreadColor: PolyColor = PolyColor(DEFAULT_UNREAD),
    var removeFromMain: Boolean = false,
    var enabled: Boolean = true,
    var rules: Array<String> = emptyArray(),
  )

  @Suppress("UNCHECKED_CAST")
  class CategorySlot(val tree: Tree) {
    val id: String
      get() = (tree.getProp("id")?.get() as String?).orEmpty()

    val enabledProp
      get() = tree.getProp(ENABLED) as Property<Boolean>

    val enabled
      get() = enabledProp.get() != false

    val nameProp
      get() = tree.getProp("name") as Property<String>

    val name: String
      get() = nameProp.get().orEmpty()

    val label: String
      get() = name.ifBlank { "Unnamed" }

    val rulesProp
      get() = tree.getProp("rules") as Property<Array<String>>

    val rules: List<String>
      get() = rulesProp.get().orEmpty().toList()

    val server: String
      get() = (tree.getProp("server")?.get() as String?).orEmpty()

    val colorCodes: Boolean
      get() = tree.getProp("colorCodes")?.get() == true

    val prefix: String
      get() = (tree.getProp("prefix")?.get() as String?).orEmpty()

    val removeFromMain: Boolean
      get() = tree.getProp(REMOVE_FROM_MAIN)?.get() == true

    val overrideColorsProp
      get() = tree.getProp(OVERRIDE_COLORS) as Property<Boolean>

    val tabColors: TabColors
      get() =
        if (overrideColorsProp.get() == true) tabColorsOf(tree) else MoreChattingConfig.tabColors
  }
}
