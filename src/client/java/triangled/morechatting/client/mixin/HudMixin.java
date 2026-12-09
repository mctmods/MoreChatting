package triangled.morechatting.client.mixin;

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
import triangled.morechatting.client.CategoryChats;

@Mixin(Hud.class)
public class HudMixin {
  // Chatting reaches "the chat" through getChat(), so this points all of it at the current chat
  @Inject(method = "getChat", at = @At("HEAD"), cancellable = true)
  private void moreChatting$getChat(CallbackInfoReturnable<ChatComponent> callback) {
    if (CategoryChats.getActive()) callback.setReturnValue(CategoryChats.getChat());
  }

  @WrapOperation(
      method = "extractChat",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/gui/components/ChatComponent;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;IIILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V"))
  private void moreChatting$extractCategoryChats(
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
    CategoryChats.forEachPlaced(
        c -> original.call(c, graphics, font, ticks, mouseX, mouseY, mode, changeCursor));
  }
}
