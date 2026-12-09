package triangled.morechatting.client

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import java.util.UUID
import java.util.function.Predicate
import org.polyfrost.oneconfig.api.config.v1.Config
import org.polyfrost.oneconfig.api.config.v1.MetaKeys
import org.polyfrost.oneconfig.api.config.v1.Properties
import org.polyfrost.oneconfig.api.config.v1.Property
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.config.v1.TreeList
import org.polyfrost.oneconfig.api.config.v1.annotations.MasterToggle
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

    /** Only holds the list; each category's values live in its tree. */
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
            tree
                ?.getProp("categories")
                ?.let { TreeList.of(it) }
                ?.trees()
                .orEmpty()
                .map(::CategorySlot)

    fun category(id: String): CategorySlot? = categories.find { it.id == id }

    /** The [chosen] categories that still exist, or the first category while none do. */
    fun resolveCategoryIds(chosen: String): List<String> {
        val ids = chosen.split(CategoryChatHud.SEPARATOR).toSet()
        return categories.filter { it.id in ids }.ifEmpty { categories.take(1) }.map { it.id }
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
                    }
            put(prop)
            // ALL is drawn as the pinned first row of the list, not as options of its own
            @Suppress("UNCHECKED_CAST")
            for (option in
                listOf(
                    getProp("enabled"),
                    hidden(ALL_ENABLED, true),
                    hidden(ALL_NAME, "ALL"),
                )) (option as Property<Any?>).addCallback(changed)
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
                    "Only use the tab and chat window on servers matching this regex, ignoring case",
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
            switch(
                REMOVE_FROM_MAIN,
                "Remove from main chat",
                entry.removeFromMain,
                description = "Show matches only in its chat window and hide its tab",
            )
            // Set on the category's row in the list
            hidden(ENABLED, true)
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
            @Suppress("UNCHECKED_CAST")
            onAllProps { _, prop -> (prop as Property<Any?>).addCallback(changed) }
        }

    private const val ENABLED = "enabled"
    private const val REMOVE_FROM_MAIN = "removeFromMain"
    private const val ALL_ENABLED = "allEnabled"
    private const val ALL_NAME = "allName"

    /**
     * A category's starting values; [id] is how HUDs refer to it. Plain, settable fields so
     * OneConfig can copy it.
     */
    private class CategoryEntry(
        var id: String = UUID.randomUUID().toString(),
        var name: String = "",
        var server: String = "",
        var colorCodes: Boolean = false,
        var prefix: String = "",
        var removeFromMain: Boolean = false,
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
    }
}
