package triangled.morechatting.client.mixin.optional;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.polyfrost.chatting.config.ChattingConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import triangled.morechatting.client.CategoryTabs;

/**
 * While category tabs show, their own server regexes decide where they apply, so Chatting's "Enable
 * Tabs Only on Hypixel" no longer hides them elsewhere. Chatting's saved setting is left alone.
 */
@Mixin(value = ChattingConfig.class, remap = false)
public class ChattingConfigMixin {
  @ModifyExpressionValue(
      method = "getChatTabs",
      at =
          @At(
              value = "FIELD",
              target = "Lorg/polyfrost/chatting/config/ChattingConfig;hypixelOnlyChatTabs:Z"))
  private boolean moreChatting$categoryServersDecide(boolean hypixelOnly) {
    return hypixelOnly && !CategoryTabs.overridesHypixelOnly();
  }
}
