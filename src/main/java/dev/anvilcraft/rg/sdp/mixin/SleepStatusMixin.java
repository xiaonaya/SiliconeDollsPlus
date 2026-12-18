package dev.anvilcraft.rg.sdp.mixin;

import dev.anvilcraft.rg.sd.entity.FakePlayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.SleepStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.ArrayList;
import java.util.List;

/**
 * 假人也是 ServerPlayer，会被原版算进“需要睡觉的人数”里，
 * 结果一个人睡永远凑不够百分比、跳过不了夜晚。
 * 这里在统计前把假人剔掉，只按真人算。
 */
@Mixin(SleepStatus.class)
public abstract class SleepStatusMixin {
    @ModifyVariable(method = "update", at = @At("HEAD"), argsOnly = true)
    private List<ServerPlayer> sdp$filterDolls(List<ServerPlayer> players) {
        if (players == null || players.isEmpty()) return players;
        List<ServerPlayer> filtered = new ArrayList<>(players.size());
        for (ServerPlayer player : players) {
            if (player instanceof FakePlayer) continue;
            filtered.add(player);
        }
        return filtered.size() == players.size() ? players : filtered;
    }
}