package triangled.morechatting.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.UndeclaredThrowableException;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.stream.Stream;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.polyfrost.chatting.chat.ChatButtons;
import org.polyfrost.chatting.chat.ChatScreenshot;
import org.polyfrost.chatting.config.ChattingConfig;
import org.polyfrost.chatting.mixin.ChatComponentAccessor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Runs Chatting's per-line copy and delete buttons and its whole chat screenshot button, which
 * Chatting merges into {@link ChatScreen} as private members, a second time for category chats.
 * Each feature turns itself off with a warning if Chatting changes those members.
 */
public final class ChattingButtons {
  private static final Logger LOG = LoggerFactory.getLogger("MoreChatting");
  private static final String BUTTONS = "Chatting's line buttons";
  private static final String SCREENSHOT = "Chatting's chat screenshot button";

  private static final Method LINE_BUTTONS =
      method(BUTTONS, "chatting$lineButtons", Object.class, int.class, int.class);
  private static final Method DRAW_TOOLTIP =
      method(BUTTONS, "chatting$drawTooltip", Object.class, int.class, int.class);
  private static final Field LEFT_CLICKED = field(BUTTONS, "chatting$leftClicked");
  private static final Field RIGHT_CLICKED = field(BUTTONS, "chatting$rightClicked");
  private static final Field TOOLTIP = field(BUTTONS, "chatting$tooltip");
  private static final Field TOOLTIP_FIXED = field(BUTTONS, "chatting$tooltipFixed");
  private static final Method VISIBLE_LINES =
      method(SCREENSHOT, "chatting$visibleLines", ChatComponent.class, ChatComponentAccessor.class);

  private static boolean buttonsWork =
      Stream.of(LINE_BUTTONS, DRAW_TOOLTIP, LEFT_CLICKED, RIGHT_CLICKED, TOOLTIP, TOOLTIP_FIXED)
          .allMatch(Objects::nonNull);
  private static boolean screenshotWorks = VISIBLE_LINES != null;

  private ChattingButtons() {}

  /**
   * Chatting's clicks of this frame, latched in mouseClicked and cleared by its own button pass.
   */
  public static boolean[] clicks(ChatScreen screen) {
    if (!buttonsWork) return null;
    try {
      return new boolean[] {LEFT_CLICKED.getBoolean(screen), RIGHT_CLICKED.getBoolean(screen)};
    } catch (ReflectiveOperationException e) {
      buttonsWork = false;
      LOG.warn("{} failed, category chats no longer have them", BUTTONS, e);
      return null;
    }
  }

  public static void draw(
      ChatScreen screen,
      CategoryChatHud hud,
      Object graphics,
      int mouseX,
      int mouseY,
      boolean[] clicks) {
    if (!buttonsWork || clicks == null) return;
    try {
      LEFT_CLICKED.setBoolean(screen, clicks[0]);
      RIGHT_CLICKED.setBoolean(screen, clicks[1]);
      TOOLTIP.set(screen, null);
      TOOLTIP_FIXED.setBoolean(screen, false);
      CategoryChats.run(hud, chat -> invoke(LINE_BUTTONS, screen, graphics, mouseX, mouseY));
      DRAW_TOOLTIP.invoke(screen, graphics, mouseX, mouseY);
      LEFT_CLICKED.setBoolean(screen, false);
      RIGHT_CLICKED.setBoolean(screen, false);
    } catch (ReflectiveOperationException | UndeclaredThrowableException e) {
      buttonsWork = false;
      LOG.warn("{} failed, category chats no longer have them", BUTTONS, e);
    }
  }

  /**
   * After Chatting's whole chat screenshot button captures the main chat, captures each placed
   * category chat too. Only the main chat goes to the clipboard; the others are saved as files.
   */
  public static void screenshotAll(ChatScreen screen, int mouseX, int mouseY, boolean[] clicks) {
    if (!screenshotWorks || clicks == null || !clicks[0]) return;
    if (!ChattingConfig.INSTANCE.getChatScreenshot()) return;
    // Where Chatting draws the rightmost global button, below the chat
    int x = screen.width - 12;
    int y = screen.height - 24;
    int size = ChatButtons.BUTTON_WIDTH;
    if (mouseX < x || mouseX > x + size || mouseY < y || mouseY > y + size) return;
    Set<String> captured = new HashSet<>();
    try {
      for (CategoryChatHud hud : CategoryChatHud.placedAll()) {
        if (captured.add(hud.getChatKey()))
          CategoryChats.run(hud, chat -> screenshot(screen, chat));
      }
    } catch (UndeclaredThrowableException e) {
      screenshotWorks = false;
      LOG.warn("{} failed, it no longer captures category chats", SCREENSHOT, e);
    }
  }

  private static void screenshot(ChatScreen screen, ChatComponent chat) {
    @SuppressWarnings("unchecked")
    List<GuiMessage.Line> lines = (List<GuiMessage.Line>) invoke(VISIBLE_LINES, screen, chat, chat);
    // An empty chat would only show Chatting's "Chat window is empty" error
    if (lines.isEmpty()) return;
    fileOnly = true;
    try {
      ChatScreenshot.copyImage(lines);
    } finally {
      fileOnly = false;
    }
  }

  private static boolean fileOnly;

  // Chatting reads a capture back from the GPU and persists it frames later, in capture order
  private static final Queue<Boolean> PENDING = new ConcurrentLinkedQueue<>();

  /** Called as each screenshot capture starts its readback. */
  public static void captureStarted() {
    PENDING.add(fileOnly);
  }

  /** Whether the screenshot being persisted is a category chat's, kept out of the clipboard. */
  public static boolean persistingFileOnly() {
    return Boolean.TRUE.equals(PENDING.poll());
  }

  private static Object invoke(Method method, Object target, Object... args) {
    try {
      return method.invoke(target, args);
    } catch (ReflectiveOperationException e) {
      throw new UndeclaredThrowableException(e);
    }
  }

  private static Method method(String feature, String name, Class<?>... parameters) {
    try {
      Method method = ChatScreen.class.getDeclaredMethod(name, parameters);
      method.setAccessible(true);
      return method;
    } catch (NoSuchMethodException e) {
      LOG.warn("Chatting no longer has ChatScreen.{}, so {} skip category chats", name, feature);
      return null;
    }
  }

  private static Field field(String feature, String name) {
    try {
      Field field = ChatScreen.class.getDeclaredField(name);
      field.setAccessible(true);
      return field;
    } catch (NoSuchFieldException e) {
      LOG.warn("Chatting no longer has ChatScreen.{}, so {} skip category chats", name, feature);
      return null;
    }
  }
}
