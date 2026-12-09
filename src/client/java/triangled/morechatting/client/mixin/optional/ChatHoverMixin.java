package triangled.morechatting.client.mixin.optional;

import net.minecraft.client.gui.components.ChatComponent;
import org.polyfrost.chatting.chat.ChatHover;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import triangled.morechatting.client.CategoryChatHud;
import triangled.morechatting.client.CategoryChats;

/**
 * Category chats draw over the main chat, so where they overlap only the category chat is hovered:
 * no main chat highlight, buttons or right-click copy under it.
 */
@Mixin(value = ChatHover.class, remap = false)
public class ChatHoverMixin {
  @Inject(
      method = "hoveredLine(Lnet/minecraft/client/gui/components/ChatComponent;DD)I",
      at = @At("HEAD"),
      cancellable = true)
  private static void moreChatting$categoryChatOnTop(
      ChatComponent chat, double mouseX, double mouseY, CallbackInfoReturnable<Integer> callback) {
    if (!CategoryChats.getActive() && CategoryChatHud.hovered() != null)
      callback.setReturnValue(-1);
  }
}
