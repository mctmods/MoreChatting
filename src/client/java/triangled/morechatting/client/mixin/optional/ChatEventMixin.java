package triangled.morechatting.client.mixin.optional;

import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import triangled.morechatting.client.CategoryChats;
import triangled.morechatting.client.ChatAnnouncer;

/**
 * OneConfig posts a chat event from every addMessage call, which would repeat it for each category
 * chat's copy and skip it for messages kept out of the main chat.
 */
// Priority above OneConfig's, whose mixin adds the methods used here to ChatComponent
@Mixin(value = ChatComponent.class, priority = 1100)
public abstract class ChatEventMixin implements ChatAnnouncer {
  @Unique private boolean moreChatting$announced;

  @Dynamic("Added by OneConfig's Mixin_ChatReceiveEvent")
  @Shadow(remap = false)
  private boolean ocfg$post(Component contents) {
    throw new AssertionError();
  }

  @Dynamic("Added by OneConfig's Mixin_ChatReceiveEvent")
  @Shadow(remap = false)
  private Component ocfg$consume(Component contents) {
    throw new AssertionError();
  }

  @Override
  public Component moreChatting$announce(Component contents) {
    // Still set if the previous message never reached OneConfig's own hook
    moreChatting$announced = false;
    boolean cancelled = ocfg$post(contents);
    Component edited = ocfg$consume(contents);
    moreChatting$announced = true;
    return cancelled ? null : edited;
  }

  @Dynamic("Added by OneConfig's Mixin_ChatReceiveEvent")
  @Inject(method = "ocfg$post", at = @At("HEAD"), cancellable = true, remap = false)
  private void moreChatting$postOnce(Component contents, CallbackInfoReturnable<Boolean> callback) {
    if (CategoryChats.getActive()) {
      callback.setReturnValue(false);
    } else if (moreChatting$announced) {
      moreChatting$announced = false;
      callback.setReturnValue(false);
    }
  }
}
