package dev.anvilcraft.rg.sdp.mixin;

import dev.anvilcraft.rg.sdp.DollManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.commands.GameModeCommand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 附身状态下 /gamemode 的反馈改成“假人的内部名 + 已将自己的游戏模式设置为…”。
 * 指令补全、选择器里的内部名不受影响。
 */
@Mixin(GameModeCommand.class)
public abstract class GameModeCommandMixin {
    @Inject(method = "logGamemodeChange", at = @At("HEAD"), cancellable = true)
    private static void sdp$logGamemodeChange(CommandSourceStack source, ServerPlayer player,
                                               GameType gameType, CallbackInfo ci) {
        if (source.getEntity() != player) return;
        String bodyName = DollManager.commandBodyName(player);
        if (bodyName == null) return;
        source.sendSuccess(() -> Component.translatable(
                "commands.gamemode.success.other",
                Component.literal(bodyName),
                gameType.getLongDisplayName()
        ), true);
        ci.cancel();
    }
}
