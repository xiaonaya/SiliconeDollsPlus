package dev.anvilcraft.rg.sdp.mixin;

import dev.anvilcraft.rg.sdp.client.SdpHeadSkin;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 给 Chat Heads 的每条消息记录皮肤快照。
 * Chat Heads 不在编译依赖里，所以用 targets 字符串，缺少这个 Mod 时整组 mixin 是可选的。
 */
@Mixin(targets = "dzwdz.chat_heads.HeadData", remap = false)
public abstract class HeadDataMixin implements SdpHeadSkin {
    @Unique
    private PlayerInfo sdp$playerInfo;

    @Unique
    private PlayerSkin sdp$skin;

    @Inject(method = "<init>(Lnet/minecraft/client/multiplayer/PlayerInfo;I)V", at = @At("TAIL"), remap = false)
    private void sdp$captureSkin(PlayerInfo playerInfo, int codePointIndex, CallbackInfo ci) {
        this.sdp$playerInfo = playerInfo;
        try {
            this.sdp$skin = playerInfo == null ? null : playerInfo.getSkin();
        } catch (Throwable ignored) {
            this.sdp$skin = null;
        }
    }

    @Override
    public PlayerInfo sdp$playerInfo() {
        return this.sdp$playerInfo;
    }

    @Override
    public PlayerSkin sdp$skin() {
        return this.sdp$skin;
    }
}
