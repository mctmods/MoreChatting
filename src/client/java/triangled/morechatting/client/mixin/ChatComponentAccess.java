package triangled.morechatting.client.mixin;

import java.util.function.Predicate;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The private parts of a chat that routing messages into category chats needs. */
@Mixin(ChatComponent.class)
public interface ChatComponentAccess {
  @Invoker("addMessage")
  void moreChatting$addMessage(
      Component contents, MessageSignature signature, GuiMessageSource source, GuiMessageTag tag);

  @Invoker("logChatMessage")
  void moreChatting$logChatMessage(GuiMessage message);

  @Accessor("visibleMessageFilter")
  Predicate<GuiMessage> moreChatting$getVisibleMessageFilter();

  /** Sets the filter without re-filtering, for a chat that has no messages yet. */
  @Accessor("visibleMessageFilter")
  void moreChatting$setVisibleMessageFilter(Predicate<GuiMessage> filter);
}
