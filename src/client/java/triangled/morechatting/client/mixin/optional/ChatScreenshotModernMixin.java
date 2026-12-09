package triangled.morechatting.client.mixin.optional;

import com.mojang.blaze3d.pipeline.RenderTarget;
import org.polyfrost.chatting.chat.ChatScreenshotModern;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import triangled.morechatting.client.ChattingButtons;

// Only captures that reach the readback get persisted, so this is where each one is counted
@Mixin(value = ChatScreenshotModern.class, remap = false)
public class ChatScreenshotModernMixin {
  @Inject(method = "readbackAndPersist", at = @At("HEAD"))
  private static void moreChatting$captureStarted(RenderTarget target, CallbackInfo callback) {
    ChattingButtons.captureStarted();
  }
}
