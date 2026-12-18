package dev.anvilcraft.rg.sdp.mixin;

import dev.anvilcraft.rg.sdp.client.ClientAppearance;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

/**
 * 聊天头像 Mod 通常按消息发送者 UUID 查 PlayerInfo#getSkin。
 * 只改实体皮肤不够，这里把 PlayerInfo 的皮肤也按附身关系换掉。
 */
@Mixin(value = PlayerInfo.class, priority = 2000)
public abstract class PlayerInfoSkinMixin {
    @Inject(method = "getSkin", at = @At("HEAD"), cancellable = true)
    private void sdp$getSkin(CallbackInfoReturnable<PlayerSkin> cir) {
        if (ClientAppearance.resolvingRaw()) return;
        PlayerInfo self = (PlayerInfo) (Object) this;
        UUID id = self.getProfile().getId();
        PlayerSkin skin = ClientAppearance.appearanceSkin(id);
        if (skin != null) {
            cir.setReturnValue(skin);
        }
    }
}
