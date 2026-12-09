package triangled.morechatting.client.mixin;

import org.polyfrost.chatting.chat.ChatSearch;
import org.polyfrost.chatting.hook.ChatComponentHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import triangled.morechatting.client.SecondChat;

/** Chatting only re-filters the main chat when the search changes. */
@Mixin(value = ChatSearch.class, remap = false)
public abstract class ChatSearchMixin {
  @Inject(method = "refresh", at = @At("RETURN"))
  private void morechatting$refreshSecondChat(CallbackInfo ci) {
    if (SecondChat.getActive()) return;
    SecondChat.run(() -> ((ChatComponentHook) SecondChat.getChat()).chatting$refresh());
  }
}
