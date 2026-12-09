package triangled.morechatting.client;

import org.jspecify.annotations.Nullable;

/** Snapshot access to the private state of a Chatting singleton. */
public interface ChattingState {
  Object morechatting$capture();

  /** {@code null} resets to the state of a fresh game. */
  void morechatting$restore(@Nullable Object state);
}
