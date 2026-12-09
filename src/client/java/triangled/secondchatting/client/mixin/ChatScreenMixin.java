package triangled.secondchatting.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import triangled.secondchatting.client.ChattingButtons;
import triangled.secondchatting.client.SecondChat;
import triangled.secondchatting.client.SecondChatHud;

// Priority above Chatting's so the TAIL button pass runs after Chatting's own one, and the wrapped
// mouseClicked includes Chatting's click handling.
@Mixin(value = ChatScreen.class, priority = 1100)
public abstract class ChatScreenMixin {
  @Unique private boolean[] secondchatting$clicks;

  @WrapOperation(
      method = "extractRenderState",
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

  @WrapOperation(
      method = {"keyPressed", "mouseScrolled"},
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/client/gui/components/ChatComponent;scrollChat(I)V"))
  private void secondchatting$scrollHoveredChat(
      ChatComponent chat, int lines, Operation<Void> original) {
    if (SecondChatHud.isMouseOver()) {
      SecondChat.run(() -> original.call(SecondChat.getChat(), lines));
    } else {
      original.call(chat, lines);
    }
  }

  @WrapMethod(method = "mouseClicked")
  private boolean secondchatting$clickHoveredChat(
      MouseButtonEvent event, boolean doubleClick, Operation<Boolean> original) {
    if (!SecondChatHud.isMouseOver()) return original.call(event, doubleClick);
    return SecondChat.call(() -> original.call(event, doubleClick));
  }

  @Inject(method = "extractRenderState", at = @At("HEAD"))
  private void secondchatting$latchClicks(
      GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
    secondchatting$clicks = ChattingButtons.clicks((ChatScreen) (Object) this);
  }

  @Inject(method = "extractRenderState", at = @At("TAIL"))
  private void secondchatting$lineButtons(
      GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
    ChattingButtons.screenshotOnRightClick(
        (ChatScreen) (Object) this, mouseX, mouseY, secondchatting$clicks);
    if (!SecondChatHud.isMouseOver()) return;
    ChattingButtons.draw(
        (ChatScreen) (Object) this, graphics, mouseX, mouseY, secondchatting$clicks);
  }
}
