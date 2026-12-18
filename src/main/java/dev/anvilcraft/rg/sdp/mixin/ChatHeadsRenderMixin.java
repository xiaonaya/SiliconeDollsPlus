package dev.anvilcraft.rg.sdp.mixin;

import dev.anvilcraft.rg.sdp.client.ChatHeadsCompat;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 聊天头像渲染时优先用该条消息自己的皮肤快照。
 */
@Mixin(targets = "dzwdz.chat_heads.ChatHeads", remap = false)
public abstract class ChatHeadsRenderMixin {
    @Redirect(
            method = "renderChatHead(Lnet/minecraft/client/gui/GuiGraphics;IILnet/minecraft/client/multiplayer/PlayerInfo;FZ)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/multiplayer/PlayerInfo;getSkin()Lnet/minecraft/client/resources/PlayerSkin;"
            ),
            remap = false
    )
    private static PlayerSkin sdp$renderSkin(PlayerInfo info) {
        PlayerSkin snapshot = ChatHeadsCompat.snapshotFor(info);
        return snapshot != null ? snapshot : info.getSkin();
    }
}
