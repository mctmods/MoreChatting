package triangled.secondchatting.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.client.gui.screens.ChatScreen;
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
