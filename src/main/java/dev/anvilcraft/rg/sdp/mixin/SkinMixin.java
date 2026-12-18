package dev.anvilcraft.rg.sdp.mixin;

import dev.anvilcraft.rg.sdp.client.ClientAppearance;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

@Mixin(value = AbstractClientPlayer.class, priority = 2000)
public abstract class SkinMixin {
    @Inject(method = "getSkin", at = @At("HEAD"), cancellable = true)
    private void siliconeDollsPlus$getSkin(CallbackInfoReturnable<PlayerSkin> cir) {
        if (ClientAppearance.resolvingRaw()) return;
        AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
        PlayerSkin skin = ClientAppearance.appearanceSkin(self.getUUID());
        if (skin != null) {
            cir.setReturnValue(skin);
        }
    }
}
