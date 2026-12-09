package triangled.secondchatting.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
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
 * Runs Chatting's per-line copy and delete buttons, which Chatting merges into {@link ChatScreen}
 * as private members, a second time for the second chat.
 */
public final class ChattingButtons {
  private static final Logger LOG = LoggerFactory.getLogger("SecondChatting");

  private static final Method LINE_BUTTONS;
  private static final Method DRAW_TOOLTIP;
  private static final Field LEFT_CLICKED;
  private static final Field RIGHT_CLICKED;
  private static final Field TOOLTIP;
  private static final Field TOOLTIP_FIXED;
  private static final Method VISIBLE_LINES;

  static {
    Method lineButtons = null;
    Method drawTooltip = null;
    Field left = null;
    Field right = null;
    Field tooltip = null;
    Field tooltipFixed = null;
    try {
      lineButtons = method("chatting$lineButtons");
      drawTooltip = method("chatting$drawTooltip");
      left = field("chatting$leftClicked");
      right = field("chatting$rightClicked");
      tooltip = field("chatting$tooltip");
      tooltipFixed = field("chatting$tooltipFixed");
    } catch (ReflectiveOperationException e) {
      lineButtons = null;
      LOG.warn("Chatting's line buttons changed, the second chat has no copy or delete buttons", e);
    }
    Method visibleLines = null;
    try {
      visibleLines =
          ChatScreen.class.getDeclaredMethod(
              "chatting$visibleLines", ChatComponent.class, ChatComponentAccessor.class);
      visibleLines.setAccessible(true);
    } catch (ReflectiveOperationException e) {
      LOG.warn(
          "Chatting's chat screenshot changed, right click no longer captures the second chat", e);
    }
    VISIBLE_LINES = visibleLines;
    LINE_BUTTONS = lineButtons;
    DRAW_TOOLTIP = drawTooltip;
    LEFT_CLICKED = left;
    RIGHT_CLICKED = right;
    TOOLTIP = tooltip;
    TOOLTIP_FIXED = tooltipFixed;
  }

  private ChattingButtons() {}

  /**
   * Chatting's clicks of this frame, latched in mouseClicked and cleared by its own button pass.
   */
  public static boolean[] clicks(ChatScreen screen) {
    if (LINE_BUTTONS == null) return null;
    try {
      return new boolean[] {LEFT_CLICKED.getBoolean(screen), RIGHT_CLICKED.getBoolean(screen)};
    } catch (IllegalAccessException e) {
      return null;
    }
  }

  public static void draw(
      ChatScreen screen, Object graphics, int mouseX, int mouseY, boolean[] clicks) {
    if (LINE_BUTTONS == null || clicks == null) return;
    try {
      LEFT_CLICKED.setBoolean(screen, clicks[0]);
      RIGHT_CLICKED.setBoolean(screen, clicks[1]);
      TOOLTIP.set(screen, null);
      TOOLTIP_FIXED.setBoolean(screen, false);
      SecondChat.run(() -> invoke(LINE_BUTTONS, screen, graphics, mouseX, mouseY));
      DRAW_TOOLTIP.invoke(screen, graphics, mouseX, mouseY);
      LEFT_CLICKED.setBoolean(screen, false);
      RIGHT_CLICKED.setBoolean(screen, false);
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException(e);
    }
  }

  /** Right clicking Chatting's whole chat screenshot button captures the second chat instead. */
  public static void screenshotOnRightClick(
      ChatScreen screen, int mouseX, int mouseY, boolean[] clicks) {
    if (VISIBLE_LINES == null || clicks == null || !clicks[1]) return;
    if (!ChattingConfig.INSTANCE.getChatScreenshot() || SecondChatHud.placed() == null) return;
    // Where Chatting draws the rightmost global button, below the chat
    int x = screen.width - 12;
    int y = screen.height - 24;
    int size = ChatButtons.BUTTON_WIDTH;
    if (mouseX < x || mouseX > x + size || mouseY < y || mouseY > y + size) return;
    ChatComponent chat = SecondChat.getChat();
    SecondChat.run(() -> {
      try {
        ChatScreenshot.copyImage((List<GuiMessage.Line>) VISIBLE_LINES.invoke(screen, chat, chat));
      } catch (ReflectiveOperationException e) {
        throw new IllegalStateException(e);
      }
    });
  }

  private static void invoke(Method method, Object target, Object... args) {
    try {
      method.invoke(target, args);
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException(e);
    }
  }

  private static Method method(String name) throws NoSuchMethodException {
    Method method = ChatScreen.class.getDeclaredMethod(name, Object.class, int.class, int.class);
    method.setAccessible(true);
    return method;
  }

  private static Field field(String name) throws NoSuchFieldException {
    Field field = ChatScreen.class.getDeclaredField(name);
    field.setAccessible(true);
    return field;
  }
}
