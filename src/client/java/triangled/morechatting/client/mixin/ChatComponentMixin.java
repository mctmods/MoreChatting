package triangled.morechatting.client.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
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
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import triangled.morechatting.client.CategoryChats;
import triangled.morechatting.client.CategoryTabs;
import triangled.morechatting.client.ChatAnnouncer;
import triangled.morechatting.client.MoreChattingConfig;

@Mixin(ChatComponent.class)
public class ChatComponentMixin {
  // Around every other hook, so ChatTweaks decorates each chat's copy (timestamp, compact counter)
  // once and categories match the undecorated message
  @WrapMethod(method = "addMessage")
  private void moreChatting$route(
      Component received,
      MessageSignature signature,
      GuiMessageSource source,
      GuiMessageTag tag,
      Operation<Void> original) {
    if (!CategoryChats.isMainChat(this)) {
      original.call(received, signature, source, tag);
      return;
    }
    Component contents =
        this instanceof ChatAnnouncer announcer
            ? announcer.moreChatting$announce(received)
            : received;
    if (contents == null) return;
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
      return;
    }
    // Tabs only filter the main chat, so a message it doesn't show leaves them read
    if (shown) CategoryTabs.markUnread(matches);
    original.call(contents, signature, source, tag);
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

  // On opening rather than closing, so a draft from before the option was turned on goes too
  @Inject(method = "createScreen", at = @At("HEAD"))
  private void moreChatting$dropDraft(CallbackInfoReturnable<ChatScreen> callback) {
    if (MoreChattingConfig.INSTANCE.getDisableChatDrafts()) {
      ((ChatComponent) (Object) this).discardDraft();
    }
  }

  // Switching worlds reopens the same chat screen, text included, without going through a draft
  @Inject(method = "preserveCurrentChatScreen", at = @At("HEAD"), cancellable = true)
  private void moreChatting$closeOnWorldSwitch(CallbackInfo callback) {
    if (MoreChattingConfig.INSTANCE.getDisableChatDrafts()) callback.cancel();
  }

  @Inject(method = "resetChatScroll", at = @At("RETURN"))
  private void moreChatting$resetChatScroll(CallbackInfo callback) {
    if (CategoryChats.isMainChat(this)) CategoryChats.forEachChat(ChatComponent::resetChatScroll);
  }
}
