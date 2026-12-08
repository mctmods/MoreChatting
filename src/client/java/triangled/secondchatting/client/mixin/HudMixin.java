package triangled.secondchatting.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import triangled.secondchatting.client.SecondChat;
import triangled.secondchatting.client.SecondChatHud;

@Mixin(Hud.class)
public abstract class HudMixin {
  // Chatting reaches "the chat" through getChat(), so this points all of it at the second chat
  @Inject(method = "getChat", at = @At("HEAD"), cancellable = true)
  private void secondchatting$getChat(CallbackInfoReturnable<ChatComponent> cir) {
    if (SecondChat.getActive()) cir.setReturnValue(SecondChat.getChat());
  }

  @WrapOperation(
      method = "extractChat",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/gui/components/ChatComponent;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;IIILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V"))
  private void secondchatting$extractSecondChat(
      ChatComponent chat,
      GuiGraphicsExtractor graphics,
      Font font,
      int ticks,
      int mouseX,
      int mouseY,
      ChatComponent.DisplayMode mode,
      boolean changeCursor,
      Operation<Void> original) {
    original.call(chat, graphics, font, ticks, mouseX, mouseY, mode, changeCursor);
    if (SecondChatHud.placed() == null) return;
    SecondChat.run(() ->
        original.call(
            SecondChat.getChat(), graphics, font, ticks, mouseX, mouseY, mode, changeCursor));
  }
}
