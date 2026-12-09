package triangled.morechatting.client.mixin;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import org.polyfrost.chatting.Chatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import triangled.morechatting.client.CategoryChats;
import triangled.morechatting.client.CategoryTabs;

// Priority below the default so the routing HEAD runs before ChatTweaks decorates the message
// (timestamp, compact counter) on the main chat; each forwarded call then decorates it once, in its
// category chat.
@Mixin(value = ChatComponent.class, priority = 500)
public class ChatComponentMixin {
  @Inject(method = "addMessage", at = @At("HEAD"), cancellable = true)
  private void moreChatting$route(
      Component contents,
      MessageSignature signature,
      GuiMessageSource source,
      GuiMessageTag tag,
      CallbackInfo callback) {
    if (!CategoryChats.isMainChat(this)) return;
    List<CategoryTabs.Active> matches = CategoryTabs.matching(contents);
    CategoryChats.forEachChatShowing(
        matches.stream().map(CategoryTabs.Active::getId).toList(),
        chat ->
            ((ChatComponentInvoker) chat)
                .moreChatting$addMessage(contents, signature, source, tag));
    if (matches.stream().anyMatch(CategoryTabs.Active::getRemoveFromMain)) callback.cancel();
  }

  @Inject(method = "tick", at = @At("RETURN"))
  private void moreChatting$tick(CallbackInfo callback) {
    if (CategoryChats.isMainChat(this)) CategoryChats.forEachChat(ChatComponent::tick);
  }

  @Inject(method = "deleteMessage", at = @At("RETURN"))
  private void moreChatting$deleteMessage(MessageSignature signature, CallbackInfo callback) {
    if (CategoryChats.isMainChat(this)) {
      CategoryChats.forEachChat(chat -> chat.deleteMessage(signature));
    }
  }

  @Inject(method = "clearMessages", at = @At("RETURN"))
  private void moreChatting$clearMessages(boolean history, CallbackInfo callback) {
    if (CategoryChats.isMainChat(this)) {
      CategoryChats.forEachChat(chat -> chat.clearMessages(history));
    }
  }

  @Inject(method = "rescaleChat", at = @At("RETURN"))
  private void moreChatting$rescaleChat(CallbackInfo callback) {
    if (CategoryChats.isMainChat(this)) CategoryChats.forEachChat(ChatComponent::rescaleChat);
  }

  // Chatting's peek scroll only scrolls the main chat; chat screen scrolling, which picks the
  // hovered chat, always has a screen open
  @Inject(method = "scrollChat", at = @At("RETURN"))
  private void moreChatting$peekScroll(int lines, CallbackInfo callback) {
    if (CategoryChats.isMainChat(this)
        && Chatting.INSTANCE.getPeeking()
        && Minecraft.getInstance().gui.screen() == null) {
      CategoryChats.forEachChat(chat -> chat.scrollChat(lines));
    }
  }

  @Inject(method = "resetChatScroll", at = @At("RETURN"))
  private void moreChatting$resetChatScroll(CallbackInfo callback) {
    if (CategoryChats.isMainChat(this)) CategoryChats.forEachChat(ChatComponent::resetChatScroll);
  }
}
