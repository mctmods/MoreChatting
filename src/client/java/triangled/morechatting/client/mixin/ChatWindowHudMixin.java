package triangled.morechatting.client.mixin;

import org.polyfrost.chatting.hud.ChatWindowHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import triangled.morechatting.client.SecondChat;
import triangled.morechatting.client.SecondChatHud;

/**
 * Chatting moves and scales whichever chat it draws to the frame these return, and maps the mouse
 * back through them, so inside the second chat context they describe {@link SecondChatHud}.
 * mapMouseX/Y and anchorTop call these from inside the companion and follow along.
 */
@Mixin(value = ChatWindowHud.Companion.class, remap = false)
public abstract class ChatWindowHudMixin {
  @Inject(method = "isActive", at = @At("HEAD"), cancellable = true)
  private void morechatting$isActive(CallbackInfoReturnable<Boolean> cir) {
    if (SecondChat.getActive()) cir.setReturnValue(SecondChatHud.placed() != null);
  }

  @Inject(method = "isEditing", at = @At("HEAD"), cancellable = true)
  private void morechatting$isEditing(CallbackInfoReturnable<Boolean> cir) {
    if (SecondChat.getActive()) cir.setReturnValue(SecondChatHud.isEditing());
  }

  @Inject(method = "shouldHideForVisibility", at = @At("HEAD"), cancellable = true)
  private void morechatting$shouldHide(boolean focused, CallbackInfoReturnable<Boolean> cir) {
    if (SecondChat.getActive()) cir.setReturnValue(SecondChatHud.shouldHide(focused));
  }

  @Inject(method = "chatScale", at = @At("HEAD"), cancellable = true)
  private void morechatting$chatScale(CallbackInfoReturnable<Float> cir) {
    SecondChatHud hud = SecondChat.getActive() ? SecondChatHud.placed() : null;
    if (hud != null) cir.setReturnValue(hud.getFrameScale());
  }

  @Inject(method = "chatTranslateX", at = @At("HEAD"), cancellable = true)
  private void morechatting$chatTranslateX(CallbackInfoReturnable<Float> cir) {
    SecondChatHud hud = SecondChat.getActive() ? SecondChatHud.placed() : null;
    if (hud != null) cir.setReturnValue(hud.getFrameX());
  }

  @Inject(method = "chatTranslateY", at = @At("HEAD"), cancellable = true)
  private void morechatting$chatTranslateY(CallbackInfoReturnable<Float> cir) {
    SecondChatHud hud = SecondChat.getActive() ? SecondChatHud.placed() : null;
    if (hud != null) cir.setReturnValue(hud.getFrameY());
  }
}
