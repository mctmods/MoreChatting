package triangled.morechatting.client.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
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
            ((ChatComponentAccess) chat).moreChatting$addMessage(contents, signature, source, tag));
    ChatComponentAccess main = (ChatComponentAccess) this;
    GuiMessage message =
        new GuiMessage(
            Minecraft.getInstance().gui.hud.getGuiTicks(), contents, signature, source, tag);
    boolean shown = main.moreChatting$getVisibleMessageFilter().test(message);
    if (matches.stream().anyMatch(CategoryTabs.Active::getRemoveFromMain)) {
      // Logged as the main chat would have, since category chats leave logging to it
      if (shown) main.moreChatting$logChatMessage(message);
      callback.cancel();
    } else if (shown) {
      // Tabs only filter the main chat, so a message it doesn't show leaves them read
      CategoryTabs.markUnread(matches);
    }
  }

  // A category chat holds a copy of a message the main chat logs
  @WrapWithCondition(
      method = "addMessage",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/gui/components/ChatComponent;logChatMessage(Lnet/minecraft/client/multiplayer/chat/GuiMessage;)V"))
  private boolean moreChatting$logOnlyMainChat(ChatComponent chat, GuiMessage message) {
    return !CategoryChats.getActive();
  }

  @Inject(method = "setVisibleMessageFilter", at = @At("RETURN"))
  private void moreChatting$setVisibleMessageFilter(
      Predicate<GuiMessage> filter, CallbackInfo callback) {
    if (CategoryChats.isMainChat(this)) {
      CategoryChats.mainFilterChanged(filter);
    }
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
