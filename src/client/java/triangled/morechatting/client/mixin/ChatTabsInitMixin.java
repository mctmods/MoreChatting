package triangled.morechatting.client.mixin;

import org.polyfrost.chatting.chat.ChatTabs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import triangled.morechatting.client.CategoryTabs;

/** Replaces the tabs Chatting just loaded from its chattabs.json with our categories. */
@Mixin(value = ChatTabs.class, remap = false)
public class ChatTabsInitMixin {
  @Inject(method = "initialize", at = @At("RETURN"))
  private void moreChatting$categoryTabs(CallbackInfo callback) {
    CategoryTabs.chattingLoaded();
  }
}
