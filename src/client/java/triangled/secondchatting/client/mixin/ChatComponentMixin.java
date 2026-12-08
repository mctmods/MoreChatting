package triangled.secondchatting.client.mixin;

import net.minecraft.ChatFormatting;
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
import triangled.secondchatting.client.SecondChat;
import triangled.secondchatting.client.SecondChattingConfig;

// Priority below the default so the routing HEAD runs before ChatTweaks decorates the message
// (timestamp, compact counter) on the main chat; the forwarded call then decorates it once, on the
// second chat.
@Mixin(value = ChatComponent.class, priority = 500)
public abstract class ChatComponentMixin {
  @Inject(method = "addMessage", at = @At("HEAD"), cancellable = true)
  private void secondchatting$route(
      Component contents,
      MessageSignature signature,
      GuiMessageSource source,
      GuiMessageTag tag,
      CallbackInfo ci) {
    if (!SecondChat.isMainChat(this)) return;
    String text = ChatFormatting.stripFormatting(contents.getString());
    if (text == null || !SecondChattingConfig.INSTANCE.matches(text)) return;
    SecondChat.run(() ->
        ((ChatComponentInvoker) SecondChat.getChat())
            .secondchatting$addMessage(contents, signature, source, tag));
    ci.cancel();
  }

  @Inject(method = "tick", at = @At("RETURN"))
  private void secondchatting$tick(CallbackInfo ci) {
    if (SecondChat.isMainChat(this)) SecondChat.run(() -> SecondChat.getChat().tick());
  }

  @Inject(method = "deleteMessage", at = @At("RETURN"))
  private void secondchatting$deleteMessage(MessageSignature signature, CallbackInfo ci) {
    if (SecondChat.isMainChat(this)) {
      SecondChat.run(() -> SecondChat.getChat().deleteMessage(signature));
    }
  }

  @Inject(method = "clearMessages", at = @At("RETURN"))
  private void secondchatting$clearMessages(boolean history, CallbackInfo ci) {
    if (SecondChat.isMainChat(this)) {
      SecondChat.run(() -> SecondChat.getChat().clearMessages(history));
    }
  }

  @Inject(method = "rescaleChat", at = @At("RETURN"))
  private void secondchatting$rescaleChat(CallbackInfo ci) {
    if (SecondChat.isMainChat(this)) SecondChat.run(() -> SecondChat.getChat().rescaleChat());
  }

  // Chatting's peek scroll only scrolls the main chat; chat screen scrolling, which picks the
  // hovered chat, always has a screen open
  @Inject(method = "scrollChat", at = @At("RETURN"))
  private void secondchatting$peekScroll(int lines, CallbackInfo ci) {
    if (SecondChat.isMainChat(this)
        && Chatting.INSTANCE.getPeeking()
        && Minecraft.getInstance().gui.screen() == null) {
      SecondChat.run(() -> SecondChat.getChat().scrollChat(lines));
    }
  }

  @Inject(method = "resetChatScroll", at = @At("RETURN"))
  private void secondchatting$resetChatScroll(CallbackInfo ci) {
    if (SecondChat.isMainChat(this)) SecondChat.run(() -> SecondChat.getChat().resetChatScroll());
  }
}
