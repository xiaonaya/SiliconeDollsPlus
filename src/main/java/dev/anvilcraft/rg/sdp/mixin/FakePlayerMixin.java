package dev.anvilcraft.rg.sdp.mixin;

import com.mojang.authlib.GameProfile;
import dev.anvilcraft.rg.sd.entity.FakePlayer;
import dev.anvilcraft.rg.sdp.DollManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FakePlayer.class)
public abstract class FakePlayerMixin {
    /**
     * 原模组的 /player 命令在生成假人时只给了名字，没有皮肤属性。
     * 这里在创建假人之前，如果这个名字对应一个已经加入过的玩家，
     * 就把他的 GameProfile 属性（含 textures）复制过去，客户端收到的
     * PlayerInfo 就会带正确皮肤。
     */
    @Inject(method = "create", at = @At("HEAD"))
    private static void siliconeDollsPlus$copySkin(MinecraftServer server, ServerLevel level,
                                                   GameProfile profile, ClientInformation information,
                                                   boolean shadow, CallbackInfoReturnable<FakePlayer> cir) {
        if (profile == null || !profile.getProperties().get("textures").isEmpty()) return;
        // 本附属生成的假人由 DollCommands / DollData 负责皮肤，不能在这里
        // 又把正在游玩的本地玩家（可能是棕色本地皮）套到 _doll 身上。
        if (profile.getName() != null && profile.getName().endsWith("_doll")) return;
        ServerPlayer online = server.getPlayerList().getPlayerByName(profile.getName());
        if (online != null) {
            DollManager.copyProperties(online.getGameProfile(), profile);
            return;
        }
        GameProfileCache cache = server.getProfileCache();
        if (cache != null) {
            cache.get(profile.getName()).ifPresent(cached -> DollManager.copyProperties(cached, profile));
        }
    }

    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void siliconeDollsPlus$die(DamageSource source, CallbackInfo ci) {
        FakePlayer self = (FakePlayer) (Object) this;
        if (DollManager.handleDollDeath(self, source)) {
            ci.cancel();
        }
    }

    @Inject(method = "kill(Lnet/minecraft/network/chat/Component;)V", at = @At("HEAD"), cancellable = true)
    private void siliconeDollsPlus$kill(Component reason, CallbackInfo ci) {
        FakePlayer self = (FakePlayer) (Object) this;
        if (DollManager.handleDollKill(self, reason)) {
            ci.cancel();
            return;
        }
        DollManager.onDollRemoved(self);
    }
}
