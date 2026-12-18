package dev.anvilcraft.rg.sdp.mixin;

import dev.anvilcraft.rg.sdp.DollManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 附身时命令反馈里的执行者名字用假人内部名，和聊天头像保持一致。
 */
@Mixin(CommandSourceStack.class)
public abstract class CommandSourceStackMixin {
    @Inject(method = "getTextName", at = @At("HEAD"), cancellable = true)
    private void sdp$getTextName(CallbackInfoReturnable<String> cir) {
        CommandSourceStack self = (CommandSourceStack) (Object) this;
        if (self.getEntity() instanceof ServerPlayer player && DollManager.isPossessing(player)) {
            String body = DollManager.commandBodyName(player);
            if (body != null) cir.setReturnValue(body);
        }
    }

    @Inject(method = "getDisplayName", at = @At("HEAD"), cancellable = true)
    private void sdp$getDisplayName(CallbackInfoReturnable<Component> cir) {
        CommandSourceStack self = (CommandSourceStack) (Object) this;
        if (self.getEntity() instanceof ServerPlayer player && DollManager.isPossessing(player)) {
            String body = DollManager.commandBodyName(player);
            if (body != null) cir.setReturnValue(Component.literal(body));
        }
    }
}
