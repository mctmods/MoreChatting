package triangled.morechatting.client

import java.lang.reflect.Field
import java.lang.reflect.Modifier
import java.util.function.Consumer
import java.util.function.Predicate
import java.util.function.Supplier
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.ChatComponent
import net.minecraft.client.multiplayer.chat.GuiMessage
import org.polyfrost.chatting.chat.ChatScrolling
import org.polyfrost.chatting.chat.SmoothChat
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import triangled.morechatting.client.mixin.ChatComponentAccess

/**
 * One chat per set of categories a HUD shows, keyed by [CategoryChatHud.chatKey], and the context
 * their operations run in. Chatting keeps its HUD transform, scroll animation and new-message slide
 * in singletons that assume one chat, so inside [run] the mixins answer for the current HUD and
 * `Hud.getChat()`, and [StaticState] swaps in the current chat's animation state.
 */
object CategoryChats {
  private class Slot {
    val chat =
      ChatComponent(Minecraft.getInstance()).also { chat ->
        visibleMessageFilter?.let {
          (chat as ChatComponentAccess).`moreChatting$setVisibleMessageFilter`(it)
        }
      }
    var saved = fresh
  }

  private val state = StaticState(ChatScrolling::class.java, SmoothChat::class.java)
  private lateinit var fresh: List<Any?>
  private var mainSaved: List<Any?> = emptyList()

  // The main chat's choice of messages to show, such as none from players while chat is set to
  // commands only; null until the game first sets it
  private var visibleMessageFilter: Predicate<GuiMessage>? = null

  private val slots = HashMap<String, Slot>()

  private var current: Slot? = null
  private var currentHud: CategoryChatHud? = null

  /** Before any chat is drawn, while Chatting's singletons still hold a fresh game's state. */
  fun init() {
    fresh = state.capture()
  }

  @JvmStatic
  val active: Boolean
    get() = current != null

  /** The current chat; only inside [run]. */
  @JvmStatic
  val chat: ChatComponent
    get() = checkNotNull(current) { "not inside a category chat" }.chat

  /** The HUD the current chat is drawn in, if any shows it. */
  @JvmStatic
  val hud: CategoryChatHud?
    get() = currentHud

  @JvmStatic fun chatOf(chatKey: String): ChatComponent = slot(chatKey).chat

  @JvmStatic
  fun isMainChat(chat: Any): Boolean =
    !active &&
      chat === Minecraft.getInstance().gui.hud.chat &&
      slots.values.none { it.chat === chat }

  /** Inside [hud]'s chat, drawn in [hud]. */
  @JvmStatic
  fun run(hud: CategoryChatHud, block: Consumer<ChatComponent>) = call(hud) { block.accept(chat) }

  @JvmStatic
  fun <T> call(hud: CategoryChatHud, block: Supplier<T>): T = call(slot(hud.chatKey), hud, block)

  /** Runs [block] inside each placed chat, in drawing order. */
  @JvmStatic
  fun forEachPlaced(block: Consumer<ChatComponent>) {
    for (hud in CategoryChatHud.placedAll()) run(hud, block)
  }

  /** Runs [block] once inside each chat of a HUD, placed or not, showing any of [categoryIds]. */
  @JvmStatic
  fun forEachChatShowing(categoryIds: Collection<String>, block: Consumer<ChatComponent>) {
    HudManager.instances()
      .filterIsInstance<CategoryChatHud>()
      .filter { it.isReal && it.categoryIds.any(categoryIds::contains) }
      .map { it.chatKey }
      .distinct()
      .forEach { runChat(it, block) }
  }

  /** Runs [block] inside every chat made so far. */
  @JvmStatic
  fun forEachChat(block: Consumer<ChatComponent>) {
    for (key in slots.keys.toList()) runChat(key, block)
  }

  /** Has every chat, and each one made later, show only what the main chat's [filter] shows. */
  @JvmStatic
  fun mainFilterChanged(filter: Predicate<GuiMessage>) {
    visibleMessageFilter = filter
    forEachChat { it.setVisibleMessageFilter(filter) }
  }

  /** Drops the chats that show a deleted category. */
  fun retain(ids: Set<String>) {
    slots.keys.retainAll { key -> key.split(CategoryChatHud.SEPARATOR).all(ids::contains) }
  }

  // Framed by the first placed HUD showing the chat, if any
  private fun runChat(chatKey: String, block: Consumer<ChatComponent>) {
    val hud = CategoryChatHud.placedAll().firstOrNull { it.chatKey == chatKey }
    call(slot(chatKey), hud) { block.accept(chat) }
  }

  private fun slot(chatKey: String) = slots.getOrPut(chatKey, ::Slot)

  // Nested calls may switch chats, so each restores what was current before it
  private fun <T> call(slot: Slot, hud: CategoryChatHud?, block: Supplier<T>): T {
    val previous = current
    val previousHud = currentHud
    if (previous !== slot) switchTo(slot)
    currentHud = hud
    try {
      return block.get()
    } finally {
      if (previous !== slot) switchTo(previous)
      currentHud = previousHud
    }
  }

  private fun switchTo(slot: Slot?) {
    val saved = state.capture()
    val from = current
    if (from == null) mainSaved = saved else from.saved = saved
    state.restore(slot?.saved ?: mainSaved)
    current = slot
  }
}

/**
 * The static fields of Chatting singletons, found by reflection so that fields Chatting adds or
 * renames are followed without a mixin to update. A final collection is copied by its contents; a
 * mutable collection in a non-final field would be shared between chats.
 */
private class StaticState(vararg classes: Class<*>) {
  private val fields =
    classes
      .flatMap { it.declaredFields.asList() }
      .filter { Modifier.isStatic(it.modifiers) && (!it.isFinal || it.isCollection) }
      .onEach { it.isAccessible = true }

  fun capture(): List<Any?> = fields.map { field ->
    field.get(null).let { if (field.isFinal) ArrayList(it as Collection<*>) else it }
  }

  fun restore(state: List<Any?>) {
    fields.forEachIndexed { i, field ->
      if (field.isFinal) {
        @Suppress("UNCHECKED_CAST") val live = field.get(null) as MutableCollection<Any?>
        live.clear()
        live.addAll(state[i] as Collection<*>)
      } else {
        field.set(null, state[i])
      }
    }
  }

  private val Field.isFinal
    get() = Modifier.isFinal(modifiers)

  private val Field.isCollection
    get() = Collection::class.java.isAssignableFrom(type)
}
