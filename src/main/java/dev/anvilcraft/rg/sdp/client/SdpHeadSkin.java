package dev.anvilcraft.rg.sdp.client;

import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.PlayerSkin;

/**
 * Chat Heads 每条消息的 HeadData 会一直持有 PlayerInfo，渲染时再取 getSkin。
 * 这里把“消息收到那一刻”的皮肤快照存下来，避免切回本体后历史消息头像跟着变。
 */
public interface SdpHeadSkin {
    PlayerInfo sdp$playerInfo();

    PlayerSkin sdp$skin();
}
