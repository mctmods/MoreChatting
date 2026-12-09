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
import triangled.morechatting.client.CategoryChatHud;
import triangled.morechatting.client.CategoryChats;
import triangled.morechatting.client.ChattingButtons;

// Priority above Chatting's so the TAIL button pass runs after Chatting's own one, and the wrapped
// mouseClicked includes Chatting's click handling.
@Mixin(value = ChatScreen.class, priority = 1100)
public class ChatScreenMixin {
  @Unique private boolean[] moreChatting$clicks;

  @WrapOperation(
      method = "extractRenderState",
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

  @WrapOperation(
      method = {"keyPressed", "mouseScrolled"},
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/client/gui/components/ChatComponent;scrollChat(I)V"))
  private void moreChatting$scrollHoveredChat(
      ChatComponent chat, int lines, Operation<Void> original) {
    CategoryChatHud hovered = CategoryChatHud.hovered();
    if (hovered != null) {
      CategoryChats.run(hovered, c -> original.call(c, lines));
    } else {
      original.call(chat, lines);
    }
  }

  @WrapMethod(method = "mouseClicked")
  private boolean moreChatting$clickHoveredChat(
      MouseButtonEvent event, boolean doubleClick, Operation<Boolean> original) {
    CategoryChatHud hovered = CategoryChatHud.hovered();
    if (hovered == null) return original.call(event, doubleClick);
    return CategoryChats.call(hovered, () -> original.call(event, doubleClick));
  }

  @Inject(method = "extractRenderState", at = @At("HEAD"))
  private void moreChatting$latchClicks(
      GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo callback) {
    moreChatting$clicks = ChattingButtons.clicks((ChatScreen) (Object) this);
  }

  @Inject(method = "extractRenderState", at = @At("TAIL"))
  private void moreChatting$lineButtons(
      GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo callback) {
    ChatScreen screen = (ChatScreen) (Object) this;
    ChattingButtons.screenshotAll(screen, mouseX, mouseY, moreChatting$clicks);
    CategoryChatHud hovered = CategoryChatHud.hovered();
    if (hovered != null) {
      ChattingButtons.draw(screen, hovered, graphics, mouseX, mouseY, moreChatting$clicks);
    }
  }
}
