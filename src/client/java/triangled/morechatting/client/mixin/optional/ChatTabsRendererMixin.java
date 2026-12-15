package triangled.morechatting.client.mixin.optional;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.polyfrost.chatting.chat.ChatTab;
import org.polyfrost.chatting.chat.ChatTabsRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import triangled.morechatting.client.CategoryTabs;

/** Draws a tab that got messages while unselected in its unread color. */
@Mixin(value = ChatTabsRenderer.class, remap = false)
public class ChatTabsRendererMixin {
  @ModifyReturnValue(method = "textColor", at = @At("RETURN"))
  private int moreChatting$unreadColor(int color, ChatTab tab) {
    return CategoryTabs.textColor(tab, color);
  }
}
