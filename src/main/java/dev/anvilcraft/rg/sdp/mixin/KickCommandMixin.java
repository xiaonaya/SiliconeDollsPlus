package dev.anvilcraft.rg.sdp.mixin;

import dev.anvilcraft.rg.sdp.DollManager;
import dev.anvilcraft.rg.sd.entity.FakePlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.commands.KickCommand;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;

/**
 * 让 /kick 能移除假人，并且单人模式（未 publish）也能用：
 * 原版 KickCommand 在 isPublished() 为 false 时直接抛 ERROR_SINGLEPLAYER，
 * 所以在方法开头把含假人的目标接管掉。
 */
@Mixin(KickCommand.class)
public abstract class KickCommandMixin {
    @Inject(method = "kickPlayers", at = @At("HEAD"), cancellable = true)
    private static void sdp$kickPlayers(CommandSourceStack source, Collection<ServerPlayer> targets,
                                        Component reason, CallbackInfoReturnable<Integer> cir) {
        boolean hasDoll = false;
        for (ServerPlayer target : targets) {
            if (target instanceof FakePlayer) {
                hasDoll = true;
                break;
            }
        }
        if (!hasDoll) return;

        int count = 0;
        for (ServerPlayer target : targets) {
            if (target instanceof FakePlayer doll) {
                DollManager.removeDoll(doll, reason);
                source.sendSuccess(() -> Component.translatable(
                        "commands.kick.success", doll.getDisplayName(), reason), true);
                count++;
                continue;
            }
            if (source.getServer().isSingleplayerOwner(target.getGameProfile())) continue;
            target.connection.disconnect(reason);
            source.sendSuccess(() -> Component.translatable(
                    "commands.kick.success", target.getDisplayName(), reason), true);
            count++;
        }
        cir.setReturnValue(count);
    }
}
