package triangled.secondchatting.client.mixin;

import java.util.HashSet;
import net.minecraft.util.FormattedCharSequence;
import org.polyfrost.chatting.chat.SmoothChat;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import triangled.secondchatting.client.ChattingState;

@Mixin(value = SmoothChat.class, remap = false)
public abstract class SmoothChatMixin implements ChattingState {
  @Shadow private static long startNanos;
  @Shadow private static float durationMs;
  @Shadow private static boolean animating;
  @Shadow @Final private static HashSet<FormattedCharSequence> newLines;

  @Override
  public Object secondchatting$capture() {
    return new Object[] {startNanos, durationMs, animating, new HashSet<>(newLines)};
  }

  @Override
  @SuppressWarnings("unchecked")
  public void secondchatting$restore(Object state) {
    newLines.clear();
    if (state == null) {
      startNanos = 0L;
      durationMs = 0f;
      animating = false;
      return;
    }
    Object[] s = (Object[]) state;
    startNanos = (long) s[0];
    durationMs = (float) s[1];
    animating = (boolean) s[2];
    newLines.addAll((HashSet<FormattedCharSequence>) s[3]);
  }
}
