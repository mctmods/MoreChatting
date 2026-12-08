package triangled.secondchatting.client;

import org.jspecify.annotations.Nullable;

/** Snapshot access to the private state of a Chatting singleton. */
public interface ChattingState {
  Object secondchatting$capture();

  /** {@code null} resets to the state of a fresh game. */
  void secondchatting$restore(@Nullable Object state);
}
