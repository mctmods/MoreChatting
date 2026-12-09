package triangled.morechatting.client.mixin.optional;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.polyfrost.chatting.chat.ChatScreenshot;
import org.polyfrost.chatting.config.ChattingConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import triangled.morechatting.client.ChattingButtons;

/** A category chat's screenshot is only saved to a file, so the clipboard keeps the main chat's. */
@Mixin(value = ChatScreenshot.class, remap = false)
public class ChatScreenshotMixin {
  @WrapOperation(
      method = "persist",
      at =
          @At(
              value = "INVOKE",
              target = "Lorg/polyfrost/chatting/config/ChattingConfig;getCopyMode()I"))
  private static int moreChatting$fileOnly(ChattingConfig config, Operation<Integer> original) {
    int mode = original.call(config);
    return ChattingButtons.persistingFileOnly() ? 0 : mode;
  }
}
