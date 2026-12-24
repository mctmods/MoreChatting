package triangled.morechatting.client;

import net.minecraft.network.chat.Component;

/** A chat that can tell OneConfig's chat listeners about a message before it is routed. */
public interface ChatAnnouncer {
  /** The message as the listeners left it, or null if one of them cancelled it. */
  Component moreChatting$announce(Component contents);
}
