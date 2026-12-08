package triangled.secondchatting.client.mixin;

import org.polyfrost.chatting.chat.ChatScrolling;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import triangled.secondchatting.client.ChattingState;

@Mixin(value = ChatScrolling.class, remap = false)
public abstract class ChatScrollingMixin implements ChattingState {
  @Shadow private static boolean shouldSmooth;
  @Shadow private static float current;
  @Shadow private static float from;
  @Shadow private static float to;
  @Shadow private static long startNanos;
  @Shadow private static float durationMs;
  @Shadow private static boolean initialized;
  @Shadow private static int frozen;

  @Override
  public Object secondchatting$capture() {
    return new Object[] {
      shouldSmooth, current, from, to, startNanos, durationMs, initialized, frozen
    };
  }

  @Override
  public void secondchatting$restore(Object state) {
    Object[] s =
        state == null ? new Object[] {false, 0f, 0f, 0f, 0L, 0f, false, 0} : (Object[]) state;
    shouldSmooth = (boolean) s[0];
    current = (float) s[1];
    from = (float) s[2];
    to = (float) s[3];
    startNanos = (long) s[4];
    durationMs = (float) s[5];
    initialized = (boolean) s[6];
    frozen = (int) s[7];
  }
}
