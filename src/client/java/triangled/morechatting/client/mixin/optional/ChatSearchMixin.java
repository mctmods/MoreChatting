package triangled.morechatting.client.mixin.optional;

import org.polyfrost.chatting.chat.ChatSearch;
import org.polyfrost.chatting.hook.ChatComponentHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import triangled.morechatting.client.CategoryChats;

/** Chatting only re-filters the main chat when the search changes. */
@Mixin(value = ChatSearch.class, remap = false)
public class ChatSearchMixin {
  @Inject(method = "refresh", at = @At("RETURN"))
  private void moreChatting$refreshCategoryChats(CallbackInfo callback) {
    if (CategoryChats.getActive()) return;
    CategoryChats.forEachChat(chat -> ((ChatComponentHook) chat).chatting$refresh());
  }
}
