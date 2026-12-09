package triangled.morechatting.client.mixin;

import org.polyfrost.chatting.hud.ChatWindowHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import triangled.morechatting.client.CategoryChatHud;
import triangled.morechatting.client.CategoryChats;

/**
 * Chatting moves and scales whichever chat it draws to the frame these return, and maps the mouse
 * back through them, so inside a category chat they describe the {@link CategoryChatHud} it is
 * drawn in. mapMouseX/Y and anchorTop call these from inside the companion and follow along.
 */
@Mixin(value = ChatWindowHud.Companion.class, remap = false)
public class ChatWindowHudMixin {
  @Inject(method = "isActive", at = @At("HEAD"), cancellable = true)
  private void moreChatting$isActive(CallbackInfoReturnable<Boolean> callback) {
    if (CategoryChats.getActive()) callback.setReturnValue(CategoryChats.getHud() != null);
  }

  @Inject(method = "isEditing", at = @At("HEAD"), cancellable = true)
  private void moreChatting$isEditing(CallbackInfoReturnable<Boolean> callback) {
    if (CategoryChats.getActive()) {
      CategoryChatHud hud = CategoryChats.getHud();
      callback.setReturnValue(hud != null && hud.isEditing());
    }
  }

  @Inject(method = "shouldHideForVisibility", at = @At("HEAD"), cancellable = true)
  private void moreChatting$shouldHide(boolean focused, CallbackInfoReturnable<Boolean> callback) {
    if (CategoryChats.getActive()) {
      CategoryChatHud hud = CategoryChats.getHud();
      callback.setReturnValue(hud == null || hud.shouldHide(focused));
    }
  }

  @Inject(method = "chatScale", at = @At("HEAD"), cancellable = true)
  private void moreChatting$chatScale(CallbackInfoReturnable<Float> callback) {
    CategoryChatHud hud = CategoryChats.getHud();
    if (hud != null) callback.setReturnValue(hud.getFrameScale());
  }

  @Inject(method = "chatTranslateX", at = @At("HEAD"), cancellable = true)
  private void moreChatting$chatTranslateX(CallbackInfoReturnable<Float> callback) {
    CategoryChatHud hud = CategoryChats.getHud();
    if (hud != null) callback.setReturnValue(hud.getFrameX());
  }

  @Inject(method = "chatTranslateY", at = @At("HEAD"), cancellable = true)
  private void moreChatting$chatTranslateY(CallbackInfoReturnable<Float> callback) {
    CategoryChatHud hud = CategoryChats.getHud();
    if (hud != null) callback.setReturnValue(hud.getFrameY());
  }
}
