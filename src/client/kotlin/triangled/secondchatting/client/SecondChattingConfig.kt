package triangled.secondchatting.client

import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException
import net.minecraft.client.Minecraft
import org.polyfrost.oneconfig.api.config.v1.Config
import org.polyfrost.oneconfig.api.config.v1.MetaKeys
import org.polyfrost.oneconfig.api.config.v1.Property
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.config.v1.TreeList
import org.polyfrost.oneconfig.api.config.v1.set
import org.polyfrost.oneconfig.api.config.v1.text
import org.slf4j.LoggerFactory

/**
 * The only settings of its own: which messages move to the second chat. Each rule is a OneConfig
 * tree list entry with its own page; its values live in that page's tree, which OneConfig saves and
 * loads.
 */
object SecondChattingConfig : Config("secondchatting.json", "SecondChatting", Category.QOL) {
    private val log = LoggerFactory.getLogger("SecondChatting")

    private class Rule(val pattern: Pattern, val server: Pattern?)

    /** A rule's starting values. Plain, settable fields so OneConfig can copy it. */
    private class RuleEntry(var pattern: String = "", var server: String = "")

    private var ruleList: List<RuleEntry> = emptyList()

    @Volatile private var dirty = true
    @Volatile private var rules: List<Rule> = emptyList()

    private val changed =
        java.util.function.Predicate<Any?> {
            dirty = true
            RulesVisualizer.version++
            false
        }

    /** Whether [text], with color codes removed, moves to the second chat on the current server. */
    fun matches(text: String): Boolean = matches(text, Minecraft.getInstance().currentServer?.ip)

    /** [server] is the address from the server list, null in singleplayer. */
    fun matches(text: String, server: String?): Boolean {
        if (dirty) compile()
        return rules.any {
            (it.server == null || (server != null && it.server.matcher(server).matches())) &&
                it.pattern.matcher(text).matches()
        }
    }

    override fun makeTree(): Tree =
        super.makeTree().apply {
            val prop =
                TreeList.property(
                        "rules",
                        "Patterns",
                        "Messages whose whole text, with color codes removed, matches a pattern " +
                            "move from the main chat to the second chat",
                        { ruleList },
                        { ruleList = it },
                        { RuleEntry() },
                        { entry, _ -> ruleTree(entry) },
                    )
                    .apply {
                        this[MetaKeys.FULL_WIDTH] = true
                        this[MetaKeys.VISUALIZER] = RulesVisualizer()
                    }
            put(prop)
            TreeList.of(prop)!!.addListener { dirty = true }
        }

    private fun ruleTree(entry: RuleEntry): Tree =
        Tree.tree().apply {
            text(
                "pattern",
                "Pattern",
                entry.pattern,
                description = "A Java regular expression for the whole message",
                placeholder = "\\[Party\\] .*",
            )
            text(
                "server",
                "Server IP",
                entry.server,
                description =
                    "Only apply on servers whose whole address, as in the server list, matches " +
                        "this regular expression, ignoring case",
                placeholder = "Any server",
            )
            @Suppress("UNCHECKED_CAST")
            onAllProps { _, prop -> (prop as Property<Any?>).addCallback(changed) }
        }

    private fun compile() {
        dirty = false
        val trees = tree?.getProp("rules")?.let { TreeList.of(it) }?.trees().orEmpty()
        rules = trees.mapNotNull { tree ->
            val pattern = (tree.getProp("pattern")?.get() as String?).orEmpty()
            val server = (tree.getProp("server")?.get() as String?)?.trim().orEmpty()
            if (pattern.isBlank()) return@mapNotNull null
            try {
                Rule(
                    Pattern.compile(pattern),
                    server.ifEmpty { null }?.let { Pattern.compile(it, Pattern.CASE_INSENSITIVE) },
                )
            } catch (e: PatternSyntaxException) {
                log.warn("Ignoring rule with invalid pattern {}: {}", e.pattern, e.description)
                null
            }
        }
    }
}
