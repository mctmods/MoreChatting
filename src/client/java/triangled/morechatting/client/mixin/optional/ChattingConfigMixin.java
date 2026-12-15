package triangled.morechatting.client.mixin.optional;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.polyfrost.chatting.config.ChattingConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Category tabs have their own Server IP regexes, so Chatting's "Enable Tabs Only on Hypixel" would
 * only hide them on servers they were set up for. Chatting's saved setting is not changed.
 */
@Mixin(value = ChattingConfig.class, remap = false)
public class ChattingConfigMixin {
  @ModifyExpressionValue(
      method = "getChatTabs",
      at =
          @At(
              value = "FIELD",
              target = "Lorg/polyfrost/chatting/config/ChattingConfig;hypixelOnlyChatTabs:Z"))
  private boolean moreChatting$ignoreHypixelOnly(boolean hypixelOnly) {
    return false;
  }
}
