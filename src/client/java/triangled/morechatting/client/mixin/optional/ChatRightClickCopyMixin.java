package triangled.morechatting.client.mixin.optional;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.polyfrost.chatting.config.ChattingConfig;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import triangled.morechatting.client.MoreChattingConfig;

/**
 * While Chatting's right-click copy needs its shortcut key, Alt right-click copies the message with
 * its formatting codes, as Alt does on Chatting's copy button.
 */
// Priority above Chatting's, whose mixin adds the methods targeted here to ChatScreen
@Mixin(value = ChatScreen.class, priority = 1100)
public class ChatRightClickCopyMixin {
  @Unique private boolean moreChatting$copyFormatted;

  @Inject(method = "mouseClicked", at = @At("HEAD"))
  private void moreChatting$latchAlt(
      MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> callback) {
    moreChatting$copyFormatted =
        Minecraft.getInstance().hasAltDown()
            && MoreChattingConfig.enabled
            && MoreChattingConfig.INSTANCE.getAltRightClickCopy()
            && ChattingConfig.INSTANCE.getRightClickCopyCtrl();
  }

  // Chatting only reads this here once both of its right-click copy options are on
  @Dynamic("Added by Chatting's ChatScreenMixin")
  @ModifyExpressionValue(
      method = "chatting$lineButtons",
      at = @At(value = "FIELD", target = "chatting$shortcutHeld:Z"),
      remap = false)
  private boolean moreChatting$altAlsoCopies(boolean shortcutHeld) {
    return shortcutHeld || moreChatting$copyFormatted;
  }

  @Dynamic("Added by Chatting's ChatScreenMixin")
  @ModifyArg(
      method = "chatting$copyLine",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lorg/polyfrost/chatting/chat/ChatScreenshot;copyText(Ljava/util/List;Lnet/minecraft/network/chat/Component;Z)V"),
      index = 2,
      remap = false)
  private boolean moreChatting$withFormatting(boolean formatted) {
    return moreChatting$copyFormatted;
  }
}
