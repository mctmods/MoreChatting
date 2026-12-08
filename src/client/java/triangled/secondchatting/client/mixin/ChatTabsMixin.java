package triangled.secondchatting.client.mixin;

import org.polyfrost.chatting.chat.ChatTabs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import triangled.secondchatting.client.SecondChat;

/** Tabs only filter the main chat; the second chat always shows every routed message. */
@Mixin(value = ChatTabs.class, remap = false)
public abstract class ChatTabsMixin {
  @Inject(method = "shouldFilter", at = @At("HEAD"), cancellable = true)
  private void secondchatting$noTabsInSecondChat(CallbackInfoReturnable<Boolean> cir) {
    if (SecondChat.getActive()) cir.setReturnValue(false);
  }
}
