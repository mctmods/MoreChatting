package triangled.morechatting.client.mixin;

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
import triangled.morechatting.client.ChattingButtons;
import triangled.morechatting.client.SecondChat;
import triangled.morechatting.client.SecondChatHud;

// Priority above Chatting's so the TAIL button pass runs after Chatting's own one, and the wrapped
// mouseClicked includes Chatting's click handling.
@Mixin(value = ChatScreen.class, priority = 1100)
public abstract class ChatScreenMixin {
  @Unique private boolean[] morechatting$clicks;

  @WrapOperation(
      method = "extractRenderState",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/gui/components/ChatComponent;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;IIILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V"))
  private void morechatting$extractSecondChat(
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
  private void morechatting$scrollHoveredChat(
      ChatComponent chat, int lines, Operation<Void> original) {
    if (SecondChatHud.isMouseOver()) {
      SecondChat.run(() -> original.call(SecondChat.getChat(), lines));
    } else {
      original.call(chat, lines);
    }
  }

  @WrapMethod(method = "mouseClicked")
  private boolean morechatting$clickHoveredChat(
      MouseButtonEvent event, boolean doubleClick, Operation<Boolean> original) {
    if (!SecondChatHud.isMouseOver()) return original.call(event, doubleClick);
    return SecondChat.call(() -> original.call(event, doubleClick));
  }

  @Inject(method = "extractRenderState", at = @At("HEAD"))
  private void morechatting$latchClicks(
      GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
    morechatting$clicks = ChattingButtons.clicks((ChatScreen) (Object) this);
  }

  @Inject(method = "extractRenderState", at = @At("TAIL"))
  private void morechatting$lineButtons(
      GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
    ChattingButtons.screenshotOnRightClick(
        (ChatScreen) (Object) this, mouseX, mouseY, morechatting$clicks);
    if (!SecondChatHud.isMouseOver()) return;
    ChattingButtons.draw((ChatScreen) (Object) this, graphics, mouseX, mouseY, morechatting$clicks);
  }
}
