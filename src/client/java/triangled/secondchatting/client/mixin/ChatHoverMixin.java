package triangled.secondchatting.client.mixin;

import net.minecraft.client.gui.components.ChatComponent;
import org.polyfrost.chatting.chat.ChatHover;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import triangled.secondchatting.client.SecondChat;
import triangled.secondchatting.client.SecondChatHud;

/**
 * The second chat draws over the main chat, so where they overlap only the second chat is hovered:
 * no main chat highlight, buttons or right-click copy under it.
 */
@Mixin(value = ChatHover.class, remap = false)
public abstract class ChatHoverMixin {
  @Inject(
      method = "hoveredLine(Lnet/minecraft/client/gui/components/ChatComponent;DD)I",
      at = @At("HEAD"),
      cancellable = true)
  private static void secondchatting$secondChatOnTop(
      ChatComponent chat, double mouseX, double mouseY, CallbackInfoReturnable<Integer> cir) {
    if (!SecondChat.getActive() && SecondChatHud.isMouseOver()) cir.setReturnValue(-1);
  }
}
