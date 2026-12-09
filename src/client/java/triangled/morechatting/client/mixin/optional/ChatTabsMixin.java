package triangled.morechatting.client.mixin.optional;

import org.polyfrost.chatting.chat.ChatTabs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import triangled.morechatting.client.CategoryChats;

/** Tabs only filter the main chat; category chats always show every routed message. */
@Mixin(value = ChatTabs.class, remap = false)
public class ChatTabsMixin {
  @Inject(method = "shouldFilter", at = @At("HEAD"), cancellable = true)
  private void moreChatting$noTabsInCategoryChats(CallbackInfoReturnable<Boolean> callback) {
    if (CategoryChats.getActive()) callback.setReturnValue(false);
  }
}
