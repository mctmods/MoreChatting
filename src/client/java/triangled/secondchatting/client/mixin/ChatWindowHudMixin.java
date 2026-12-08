package triangled.secondchatting.client.mixin;

import org.polyfrost.chatting.hud.ChatWindowHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import triangled.secondchatting.client.SecondChat;
import triangled.secondchatting.client.SecondChatHud;

/**
 * Chatting moves and scales whichever chat it draws to the frame these return, and maps the mouse
 * back through them, so inside the second chat context they describe {@link SecondChatHud}.
 * mapMouseX/Y and anchorTop call these from inside the companion and follow along.
 */
@Mixin(value = ChatWindowHud.Companion.class, remap = false)
public abstract class ChatWindowHudMixin {
  @Inject(method = "isActive", at = @At("HEAD"), cancellable = true)
  private void secondchatting$isActive(CallbackInfoReturnable<Boolean> cir) {
    if (SecondChat.getActive()) cir.setReturnValue(SecondChatHud.placed() != null);
  }

  @Inject(method = "isEditing", at = @At("HEAD"), cancellable = true)
  private void secondchatting$isEditing(CallbackInfoReturnable<Boolean> cir) {
    if (SecondChat.getActive()) cir.setReturnValue(SecondChatHud.isEditing());
  }

  @Inject(method = "shouldHideForVisibility", at = @At("HEAD"), cancellable = true)
  private void secondchatting$shouldHide(boolean focused, CallbackInfoReturnable<Boolean> cir) {
    if (SecondChat.getActive()) cir.setReturnValue(SecondChatHud.shouldHide(focused));
  }

  @Inject(method = "chatScale", at = @At("HEAD"), cancellable = true)
  private void secondchatting$chatScale(CallbackInfoReturnable<Float> cir) {
    SecondChatHud hud = SecondChat.getActive() ? SecondChatHud.placed() : null;
    if (hud != null) cir.setReturnValue(hud.getFrameScale());
  }

  @Inject(method = "chatTranslateX", at = @At("HEAD"), cancellable = true)
  private void secondchatting$chatTranslateX(CallbackInfoReturnable<Float> cir) {
    SecondChatHud hud = SecondChat.getActive() ? SecondChatHud.placed() : null;
    if (hud != null) cir.setReturnValue(hud.getFrameX());
  }

  @Inject(method = "chatTranslateY", at = @At("HEAD"), cancellable = true)
  private void secondchatting$chatTranslateY(CallbackInfoReturnable<Float> cir) {
    SecondChatHud hud = SecondChat.getActive() ? SecondChatHud.placed() : null;
    if (hud != null) cir.setReturnValue(hud.getFrameY());
  }
}
